import CoreImage
import Foundation
import ImageIO
#if SWIFT_PACKAGE
import TDSCarKitCore
#endif
import VideoToolbox

final class MotorcycleOutput {
    private let queue: DispatchQueue
    private var session: Session?

    init(name: String = "cfmoto") {
        queue = DispatchQueue(label: "CarWithin.\(name)", qos: .userInitiated)
    }

    deinit { stop() }

    // Read on the receiver queue. Recovery pauses input between instrument pairs.
    var koveInputEpoch: UInt64? { session?.koveInputEpoch }

    func start(localAddress: String, targetAddress: String, device: UUID?, profile: MotorcycleProfile,
               eryaVideoPort: UInt16 = 11111, eryaControlPort: UInt16 = 11113,
               koveContext: (() -> Kove450RRRecovery.Availability)? = nil,
               kovePolicy: Kove450RRRecovery.Policy = .init(),
               onState: @escaping (String) -> Void, onLog: @escaping (String) -> Void,
               requestKeyframe: @escaping () -> Void) {
        stop(koveReason: "source/output replaced")
        let next = Session(queue: queue, localAddress: localAddress, targetAddress: targetAddress,
                           device: device, profile: profile, eryaVideoPort: eryaVideoPort, eryaControlPort: eryaControlPort,
                           koveContext: koveContext, kovePolicy: kovePolicy, onState: onState, onLog: onLog, requestKeyframe: requestKeyframe)
        session = next
        next.start()
    }

    func append(_ data: Data, codec: VideoCodec, keyframe: Bool) {
        guard codec == .h264 else { session?.rejectKoveCodec(); return }
        session?.append(data, keyframe: keyframe)
    }

    func stop(koveReason: String = "receiver stopped") {
        guard let previous = session else { return }
        session = nil
        previous.cancel(koveReason: koveReason)
        queue.async { previous.close() }
    }

    private final class Session: @unchecked Sendable {
        let queue: DispatchQueue
        let profile: MotorcycleProfile
        let onState: (String) -> Void
        let onLog: (String) -> Void
        let requestKeyframe: () -> Void
        private let lock = NSLock()
        private var cancelled = false
        private var acceptingFrames = true
        private var queued = 0
        private var skipping = false
        private var rejectedSourceCodec = false
        private var decoded: CVPixelBuffer?
        private var decodeError: Error?
        private var encoded: Result<H264EncodedFrame, Error>?

        private var encodeWidth: Int
        private var encodeHeight: Int
        private let erya: EryaConnection?
        private let kove450RR: Kove450RRRecovery?
        // Captured at admission. A queued picture from an earlier instrument pair cannot cross the handshake.
        private var instrumentEpoch: UInt64 = 0
        var koveInputEpoch: UInt64? {
            lock.withLock {
                guard kove450RR != nil, !cancelled, acceptingFrames, pausedParameters == nil else { return nil }
                return instrumentEpoch
            }
        }
        // Protected by lock. While non-nil, input contributes at most one SPS/PPS pair and never queues a picture.
        private var pausedParameters: VideoParameterSets?
        private let eryaVideoPort: UInt16
        private let eryaControlPort: UInt16
        private let yunmo: YunmoConnection?
        private var symConnection: SymYunmoConnection?
        private let symAdaptive: SymYunmoAdaptiveLoad
        private var symStreamingSince: Double = 0
        private let thinker: ThinkerRideConnection?
        private let shouqu: ShouquConnection?
        private let localAddress: String
        private let targetAddress: String
        private let device: UUID?
        private var decoder: TailingH264Decoder?
        private var encoder: H264Encoder?
        private var parameters = VideoParameterSets(codec: .h264)
        private var waitingForIDR = true
        private var latest: CVPixelBuffer?
        private lazy var compositor = CIContext(options: [.useSoftwareRenderer: true, .cacheIntermediates: false])
        private var fittedBufferPool: CVPixelBufferPool?
        private var fittedBufferSize = (0, 0)
        private var lastKeyframe = -Double.infinity
        private var pullWatchdog = PullStallWatchdog()
        private var codecCooldown = CodecCooldownRecovery()
        private var status = ""
        // Protected by lock; only the KOVE path attaches this revision to encoded frames.
        private var pictureRevision: UInt64 = 0
        private var statusRevision: UInt64?

        init(queue: DispatchQueue, localAddress: String, targetAddress: String, device: UUID?,
             profile: MotorcycleProfile, eryaVideoPort: UInt16, eryaControlPort: UInt16,
             koveContext: (() -> Kove450RRRecovery.Availability)?, kovePolicy: Kove450RRRecovery.Policy, onState: @escaping (String) -> Void, onLog: @escaping (String) -> Void,
             requestKeyframe: @escaping () -> Void) {
            self.queue = queue
            self.eryaVideoPort = eryaVideoPort; self.eryaControlPort = eryaControlPort
            self.erya = profile.transport == .erya ? EryaConnection(ityH264: profile == .kove650, log: onLog) : nil
            self.kove450RR = profile.transport == .kove450RRH264 ? Kove450RRRecovery(local: localAddress,
                target: targetAddress, videoPort: eryaVideoPort, controlPort: eryaControlPort,
                policy: kovePolicy, context: koveContext, log: onLog) : nil
            self.profile = profile
            self.encodeWidth = profile.width
            self.encodeHeight = profile.height
            self.localAddress = localAddress; self.targetAddress = targetAddress; self.device = device
            self.yunmo = profile.transport == .yunmo ? YunmoConnection(kove625X: profile == .kove625X,
                allowsUnconfirmedMode: profile.yunmoAllowsUnconfirmedMode, log: onLog) : nil
            self.symConnection = nil
            // 三阳 Yunmo 载荷自适应跨 B1 重连继承档位，档位表按用户帧率上限缩放；档位变化时写诊断日志。
            let symFpsLimit = profile.symYunmoSendFPS ?? 30
            self.symAdaptive = SymYunmoAdaptiveLoad(userFps: symFpsLimit, onLevelChange: { from, to in
                let fromQuality = Int(SymYunmoAdaptiveLoad.qualityFor(from) * 100)
                let toQuality = Int(SymYunmoAdaptiveLoad.qualityFor(to) * 100)
                let action = to > from ? "回升" : "降载"
                onLog("Yunmo 自适应\(action)：q\(fromQuality)@\(SymYunmoAdaptiveLoad.fpsFor(from, userFps: symFpsLimit))fps → q\(toQuality)@\(SymYunmoAdaptiveLoad.fpsFor(to, userFps: symFpsLimit))fps")
            })
            self.thinker = profile.transport == .thinkerRide ? ThinkerRideConnection(profile: profile, log: onLog) : nil
            self.shouqu = profile.transport == .shouqu ? ShouquConnection(local: localAddress, target: targetAddress, videoSize: profile.shouquVideoSize, jpeg5: profile == .shouqu5JPEG, pushVideo: profile == .shouqu62, log: onLog) : nil
            self.onState = onState
            self.onLog = onLog
            self.requestKeyframe = requestKeyframe
        }

        func start() {
            TelemetryReporter.noteProfile(profile.title)
            report("正在连接\(profile.title)仪表…")
            DispatchQueue.global(qos: .userInitiated).async { [self] in
                var symAttempts = 0
                while true {
                    guard active else { break }
                    if isSymYunmo {
                        if symAttempts > 0, !SymYunmoLinkCheck.addressAvailable(localAddress) {
                            onLog("Yunmo Wi-Fi 检查：本机地址 \(localAddress) 不在线，按 \(Int(SymYunmoPolicy.wifiCheckInterval))s 间隔等待 Wi-Fi 恢复")
                        }
                        prepareSymYunmo()
                    }
                    do {
                        try runSession()
                        break
                    } catch {
                        if kove450RR != nil { lock.withLock { acceptingFrames = false } }
                        closeSymYunmo()
                        guard active else { break }
                        let failureMessage = "\(profile.title)输出失败：\(error.localizedDescription)"
                        onLog(failureMessage)
                        TelemetryReporter.report(errType: "instrument_session_end", msg: failureMessage, profile: profile.title)
                        guard isSymYunmo else {
                            if error is Kove450RRRecovery.Exhausted { report(error.localizedDescription) }
                            else { report("\(profile.title)连接失败：\(error.localizedDescription)") }
                            break
                        }
                        // B1：官方 2s 检查重连、最多 3 次；稳定出流 ≥60s 后重置计数。
                        let now = ProcessInfo.processInfo.systemUptime
                        let streamingSince: Double = lock.withLock {
                            let value = symStreamingSince
                            symStreamingSince = 0
                            return value
                        }
                        if streamingSince > 0, now - streamingSince >= SymYunmoPolicy.reconnectStableWindow { symAttempts = 0 }
                        guard symAttempts < SymYunmoPolicy.reconnectMaxAttempts else {
                            let giveUp = CWL("Yunmo 连续重连失败，请检查连接后重新启动投屏")
                            report(giveUp); onLog(giveUp)
                            break
                        }
                        symAttempts += 1
                        let notice = CWL("Yunmo 投屏中断，{1}ms 后第 {2}/{3} 次重连", [
                            String(describing: Int(SymYunmoPolicy.reconnectDelay * 1000)),
                            String(describing: symAttempts),
                            String(describing: SymYunmoPolicy.reconnectMaxAttempts)])
                        report(notice); onLog(notice)
                        let deadline = Date().addingTimeInterval(SymYunmoPolicy.reconnectDelay)
                        while active, Date() < deadline { Thread.sleep(forTimeInterval: 0.05) }
                    }
                }
                erya?.close(); kove450RR?.close(); yunmo?.close(); closeSymYunmo(); thinker?.close(); shouqu?.close()
                queue.async { [self] in close() }
            }
        }

        private var isSymYunmo: Bool { profile.transport == .symYunmo }
        private func currentSymYunmo() -> SymYunmoConnection? { lock.withLock { symConnection } }
        private func prepareSymYunmo() {
            let connection = SymYunmoConnection(log: onLog, adaptive: symAdaptive)
            symAdaptive.startSession()
            lock.withLock {
                symConnection = connection
                symStreamingSince = 0
            }
        }
        private func closeSymYunmo() {
            let connection: SymYunmoConnection? = lock.withLock {
                let current = symConnection
                symConnection = nil
                return current
            }
            connection?.close()
        }

        private func runSession() throws {
            guard active else { return }
            let sym = currentSymYunmo()
            let size: (Int, Int)
            if let erya { size = try erya.start(local: localAddress, target: targetAddress, videoPort: eryaVideoPort, controlPort: eryaControlPort) }
            else if let kove450RR { size = try kove450RR.start() }
            else if let shouqu { size = try shouqu.start() }
            else if let yunmo { size = try yunmo.start(local: localAddress, target: targetAddress) }
            else if let sym { size = try sym.start(local: localAddress, target: targetAddress) }
            else if let thinker, let device { size = try thinker.start(local: localAddress, target: targetAddress, device: device) }
            else { throw ConfigurationError(CWL("请先扫描并选择仪表蓝牙。")) }
            guard active else { return }
            queue.sync { encodeWidth = size.0; encodeHeight = size.1 }
            report("仪表已连接，等待 CarPlay 画面…")
            let ityH264 = profile == .kove650
            let baseSendFPS = ityH264 ? 25 : profile.symYunmoSendFPS ?? profile.fps
            // 温度兜底（无 UI，默认开启）：sym 投屏中设备过热（serious/critical）或自适应连降 2 档 →
            // 恢复默认画质（2.0× / 30fps）写回设置，画布下次投屏生效；每个投屏周期最多触发一次。
            var symRestoreArmed = profile.isSymYunmo
            var symDowngradeStreak = 0
            var first = true
            var nextFrame = ProcessInfo.processInfo.systemUptime
            var lastAdaptiveLevel = 0
            func restoreSymDefaults(_ reason: String) {
                guard symRestoreArmed else { return }
                symRestoreArmed = false
                UserDefaults.standard.set(20, forKey: "symYunmoScale")
                UserDefaults.standard.set(30, forKey: "symYunmoSendFPS")
                symAdaptive.updateUserFps(30)
                report(CWL("温度保护：\(reason)，已恢复默认画质 2.0× / 30fps（画布下次投屏生效）"))
            }
            while active {
                if symRestoreArmed, sym != nil {
                    let thermal = ProcessInfo.processInfo.thermalState
                    if thermal == .serious || thermal == .critical {
                        restoreSymDefaults("设备温度过高")
                    }
                }
                try erya?.checkHealth(); try yunmo?.checkHealth(); try sym?.checkHealth(); try thinker?.checkHealth(); try shouqu?.checkHealth()
                try kove450RR?.checkHealth(suspendInput: { setKoveInputPaused(true) },
                    resumeInput: { setKoveInputPaused(false) }, requestKeyframe: requestKeyframe,
                    state: { report($0) })
                let ready = queue.sync { () -> Bool in
                    refreshStalledInput(at: ProcessInfo.processInfo.systemUptime)
                    return latest != nil
                }
                if !ready {
                    if let kove450RR, !kove450RR.waitingForRecoveryPicture { report(CWL("仪表已连接，等待有效 CarPlay 关键帧…")) }
                    Thread.sleep(forTimeInterval: 0.05); continue
                }
                let sendFPS = sym != nil ? symAdaptive.fps() : baseSendFPS
                if sym != nil {
                    // 自适应连降 2 档视为持续过载，触发温度兜底恢复默认。
                    let levelNow = symAdaptive.level()
                    if levelNow > lastAdaptiveLevel { symDowngradeStreak = 0 }
                    else if levelNow < lastAdaptiveLevel {
                        symDowngradeStreak += 1
                        if symDowngradeStreak >= 2 { restoreSymDefaults("Yunmo 连续降载 2 档") }
                    }
                    lastAdaptiveLevel = levelNow
                }
                let remaining = nextFrame - ProcessInfo.processInfo.systemUptime
                if remaining > 0 { Thread.sleep(forTimeInterval: min(remaining, 0.04)); continue }
                nextFrame = ProcessInfo.processInfo.systemUptime + 1.0 / Double(sendFPS)
                guard active else { break }
                if yunmo != nil || sym != nil || (shouqu != nil && profile.shouquVideoSize == nil) || (erya != nil && !ityH264) {
                    try yunmo?.waitWritable(); try sym?.waitWritable(); try erya?.waitWritable()
                    let jpeg: Data? = try queue.sync {
                        guard active, let image = latest else { return nil }
                        return try autoreleasepool { () -> Data? in
                            let fitted = try fittedImage(image)
                            let qualities: [Double] = sym != nil ? [symAdaptive.quality()] :
                                (shouqu == nil ? [0.6] : [0.65, 0.5, 0.35, 0.2])
                            for quality in qualities {
                                if let data = compositor.jpegRepresentation(of: CIImage(cvPixelBuffer: fitted),
                                    colorSpace: CGColorSpaceCreateDeviceRGB(), options: [kCGImageDestinationLossyCompressionQuality as CIImageRepresentationOption: quality]),
                                   shouqu == nil || data.count <= ShouquProtocol.maximumJPEGBytes { return data }
                            }
                            return nil
                        }
                    }
                    guard let jpeg else { continue }
                    try erya?.send(jpeg); try yunmo?.send(jpeg); try sym?.send(jpeg); try shouqu?.send(jpeg)
                    if sym != nil {
                        let now = ProcessInfo.processInfo.systemUptime
                        lock.withLock { if symStreamingSince == 0 { symStreamingSince = now } }
                    }
                    report("正在投屏 · \(encodeWidth)×\(encodeHeight) · JPEG · \(sendFPS) FPS")
                    continue
                }
                if profile == .shouqu5 { try shouqu?.waitForVideoSlot() }
                var revision: UInt64?
                let result = queue.sync { () -> H264EncodedFrame? in
                    guard active, let image = latest else { return nil }
                    let now = ProcessInfo.processInfo.systemUptime
                    if kove450RR != nil { revision = lock.withLock { pictureRevision } }
                    let frame = autoreleasepool {
                        encode(image, at: now, forceKeyframe: first || kove450RR?.needsOpeningPicture == true)
                    }
                    pullWatchdog.recordEncodeOutcome(succeeded: frame != nil, at: now)
                    return frame
                }
                guard let result else {
                    if let kove450RR {
                        if kove450RR.waitingForRecoveryPicture { continue }
                        let hasPicture = queue.sync { latest != nil }
                        report(hasPicture ? CWL("仪表已连接，等待编码器输出…") : CWL("仪表已连接，等待有效 CarPlay 关键帧…"))
                        continue
                    }
                    // 仪表已经拉帧，这里保留请求，等一帧可编码画面用关键帧补上。
                    var recovered: H264EncodedFrame?
                    for _ in 0..<20 where active && recovered == nil {
                        Thread.sleep(forTimeInterval: 0.05)
                        recovered = queue.sync {
                            guard let image = latest else { return nil }
                            let now = ProcessInfo.processInfo.systemUptime
                            let frame = autoreleasepool { encode(image, at: now, forceKeyframe: true) }
                            pullWatchdog.recordEncodeOutcome(succeeded: frame != nil, at: now)
                            return frame
                        }
                    }
                    guard let recovered else { throw TailingError.timeout("等待 H.264 编码画面") }
                    if let erya { try erya.sendH264(recovered.data) }
                    else { try thinker?.send(recovered.data) }
                    try shouqu?.sendVideo(recovered.data)
                    first = false
                    report("正在投屏 · \(encodeWidth)×\(encodeHeight) · H.264")
                    continue
                }
                if let revision, let kove450RR {
                    let ms = CMTimeConvertScale(result.presentationTime, timescale: 1000, method: .roundTowardZero).value
                    let sent = try kove450RR.send(result.data, milliseconds: UInt32(truncatingIfNeeded: ms)) {
                        lock.withLock { !cancelled && pictureRevision == revision }
                    }
                    guard sent else { continue }
                }
                if let erya { try erya.sendH264(result.data) }
                else { try thinker?.send(result.data) }
                try shouqu?.sendVideo(result.data)
                first = false
                report("正在投屏 · \(encodeWidth)×\(encodeHeight) · H.264", revision: revision)
            }
        }

        private var active: Bool { lock.withLock { !cancelled } }

        func cancel(koveReason: String) { lock.withLock { cancelled = true }; erya?.close(); kove450RR?.close(reason: koveReason); yunmo?.close(); closeSymYunmo(); thinker?.close(); shouqu?.close() }

        private func setKoveInputPaused(_ paused: Bool) {
            queue.sync {
                lock.withLock {
                    if let pausedParameters { parameters = pausedParameters }
                    pausedParameters = paused ? parameters : nil
                    instrumentEpoch &+= 1
                    skipping = false
                }
                decoder?.invalidate(); decoder = nil
                encoder?.invalidate(); encoder = nil
                waitingForIDR = true
                discardKovePicture()
                // Keep only the active source's SPS/PPS. A forceKeyFrame reply can be an IDR
                // without another configuration record. During backoff only sets are consumed.
            }
        }

        func rejectKoveCodec() {
            guard kove450RR != nil else { return }
            let epoch: UInt64? = lock.withLock {
                guard !cancelled, acceptingFrames, !rejectedSourceCodec else { return nil }
                rejectedSourceCodec = true
                if pausedParameters != nil {
                    pausedParameters = VideoParameterSets(codec: .h264)
                    return nil
                }
                return instrumentEpoch
            }
            guard let epoch else { return }
            queue.async { [self] in
                guard lock.withLock({ !cancelled && epoch == instrumentEpoch }) else { return }
                decoder?.invalidate(); decoder = nil
                parameters = VideoParameterSets(codec: .h264); waitingForIDR = true
                discardKovePicture()
                report(CWL("视频源格式已改变，等待 H.264 关键帧。"))
                requestKeyframe()
            }
        }

        // Decode failure or parameter replacement invalidates the cached picture.
        // Inactivity alone does not: static/low-frame-rate pages remain valid.
        private func discardKovePicture() {
            guard kove450RR != nil else { return }
            latest = nil; lastKeyframe = -.infinity
            lock.withLock {
                pictureRevision &+= 1
                decoded = nil; decodeError = nil; encoded = nil
            }
        }

        func append(_ data: Data, keyframe: Bool) {
            let (accepted, paused, needsKeyframe, epoch) = lock.withLock {
                guard !cancelled, acceptingFrames else { return (false, false, false, instrumentEpoch) }
                if pausedParameters != nil {
                    rejectedSourceCodec = false
                    return (false, true, false, instrumentEpoch)
                }
                if queued >= 6 {
                    let request = !skipping
                    skipping = true
                    return (false, false, request, instrumentEpoch)
                }
                guard !skipping || keyframe else { return (false, false, false, instrumentEpoch) }
                skipping = false
                rejectedSourceCodec = false
                queued += 1
                return (true, false, false, instrumentEpoch)
            }
            if paused {
                // A configuration record can arrive only once before the requested source IDR.
                // Inspect it on the serial input thread without retaining compressed pictures for later.
                guard data.count <= 8 * 1024 * 1024, let units = try? AnnexB.units(in: data) else { return }
                lock.withLock {
                    guard !cancelled, epoch == instrumentEpoch else { return }
                    for unit in units where VideoCodec.h264.parameterSet(unit) != nil {
                        guard unit.count <= Int(UInt16.max) else {
                            pausedParameters = VideoParameterSets(codec: .h264)
                            return
                        }
                        pausedParameters?.absorb(unit)
                    }
                }
                return
            }
            if needsKeyframe {
                // Once a reference picture is dropped, the old image is no longer
                // a valid substitute for the incoming sequence. The queue is bounded.
                if kove450RR != nil {
                    queue.async { [self] in
                        guard lock.withLock({ !cancelled && epoch == instrumentEpoch }) else { return }
                        waitingForIDR = true; discardKovePicture()
                    }
                }
                requestKeyframe()
            }
            guard accepted else { return }
            queue.async { [self] in
                defer { lock.withLock { queued -= 1 } }
                guard lock.withLock({ !cancelled && acceptingFrames && epoch == instrumentEpoch }) else { return }
                autoreleasepool { decode(data, keyframe: keyframe) }
            }
        }

        private func decode(_ data: Data, keyframe: Bool) {
            do {
                var picture: [Data] = []
                for unit in try AnnexB.units(in: data) {
                    if VideoCodec.h264.parameterSet(unit) != nil {
                        if parameters.absorb(unit) { waitingForIDR = true; discardKovePicture() }
                    } else { picture.append(unit) }
                }
                if waitingForIDR {
                    guard parameters.isComplete, keyframe, !picture.isEmpty else {
                        if kove450RR != nil { requestKeyframe() }
                        return
                    }
                    let now = ProcessInfo.processInfo.systemUptime
                    guard codecCooldown.canRebuild(at: now) else {
                        requestKeyframeAfterCooldown(at: now)
                        return
                    }
                    decoder?.invalidate()
                    decoder = try TailingH264Decoder(configuration: parameters.decoderConfigurationRecord(),
                        output: { [weak self] image in
                            guard let self else { return }
                            self.lock.withLock { self.decoded = image }
                        }, failure: { [weak self] error in
                            guard let self else { return }
                            self.lock.withLock { self.decodeError = error }
                        })
                    waitingForIDR = false
                    codecCooldown.markRecovered()
                }
                guard let decoder, !picture.isEmpty else { return }
                lock.withLock { decoded = nil; decodeError = nil }
                try decoder.decode(AnnexB.lengthPrefixed(picture),
                    presentationTimeMicroseconds: Int64(ProcessInfo.processInfo.systemUptime * 1_000_000), isKeyframe: keyframe)
                decoder.waitForFrames()
                let (image, error) = lock.withLock {
                    defer { decoded = nil; decodeError = nil }
                    return (decoded, decodeError)
                }
                if let error { throw error }
                if let image {
                    latest = image
                    pullWatchdog.recordDecodedFrame(at: ProcessInfo.processInfo.systemUptime)
                } else if kove450RR != nil, picture.contains(where: { (1...5).contains($0[0] & 31) }) {
                    // The decoder completed a picture AU without producing an image.
                    // Parameter-only or metadata-only units may legitimately do that.
                    throw ConfigurationError(CWL("解码器未输出当前画面"))
                }
            } catch {
                decoder?.invalidate()
                decoder = nil
                lock.withLock { decoded = nil; decodeError = nil }
                waitingForIDR = true
                discardKovePicture()
                logCodecFailure("解码", error)
                requestKeyframeAfterCooldown()
            }
        }

        private var shouquSQBitrate: Int?
        private var shouquSQLargestFrame = 0
        private var shouquSQNextFrameReport: TimeInterval?

        private func encode(_ image: CVPixelBuffer, at now: Double, forceKeyframe: Bool) -> H264EncodedFrame? {
            guard profile.shouquVideoSize != nil else {
                return encodeFrame(image, at: now, forceKeyframe: forceKeyframe)
            }
            var forceIDR = forceKeyframe
            for _ in 0..<4 {
                guard let frame = encodeFrame(image, at: now, forceKeyframe: forceIDR) else { return nil }
                shouquSQLargestFrame = max(shouquSQLargestFrame, frame.data.count)
                if let deadline = shouquSQNextFrameReport {
                    if now >= deadline {
                        onLog("\(profile.title) H.264：最近窗口最大单元 \(shouquSQLargestFrame) 字节，目标码率 \(shouquSQBitrate ?? profile.width * profile.height * 3) bps")
                        shouquSQLargestFrame = 0
                        shouquSQNextFrameReport = now + 5
                    }
                } else {
                    shouquSQNextFrameReport = now + 5
                }
                if frame.data.count <= ShouquProtocol.maximumSQVideoBytes { return frame }

                // A rejected access unit may be a reference. Restart the encoder so
                // the next transmitted picture starts a new, self-contained GOP.
                encoder?.invalidate()
                encoder = nil
                let previous = shouquSQBitrate ?? profile.width * profile.height * 3
                let reduced = max(150_000, previous * 72 / 100)
                onLog("\(profile.title) H.264：单元 \(frame.data.count) 字节超限，目标码率 \(previous) → \(reduced) bps")
                guard reduced < previous else { return nil }
                shouquSQBitrate = reduced
                forceIDR = true
            }
            return nil
        }

        private func encodeFrame(_ image: CVPixelBuffer, at now: Double, forceKeyframe: Bool) -> H264EncodedFrame? {
            do {
                if encoder == nil {
                    guard codecCooldown.canRebuild(at: now) else { return nil }
                    encoder = try H264Encoder(width: encodeWidth, height: encodeHeight,
                                              fps: profile == .kove650 ? 25 : profile.fps,
                                              bitrate: shouquSQBitrate ?? (kove450RR != nil ? Kove450RRProtocol.encoderBitrate : profile.width * profile.height * 3),
                                              profileLevel: kove450RR != nil ? kVTProfileLevel_H264_Main_3_0 : kVTProfileLevel_H264_Baseline_AutoLevel) { [weak self] result in
                        guard let self else { return }
                        self.lock.withLock { self.encoded = result }
                    }
                    lastKeyframe = -.infinity
                }
                guard let encoder else { return nil }
                let stamp = CMTime(seconds: now, preferredTimescale: 1_000_000)
                lock.withLock { encoded = nil }
                try encoder.encode(try fittedImage(image), presentationTime: stamp,
                                   forceKeyframe: forceKeyframe || now - lastKeyframe >= 1)
                encoder.complete()
                let result = lock.withLock {
                    defer { encoded = nil }
                    return encoded
                }
                let frame = try result?.get()
                if frame?.isKeyframe == true { lastKeyframe = now }
                return frame
            } catch H264EncoderError.frameDropped {
                return nil
            } catch {
                encoder?.invalidate()
                encoder = nil
                lastKeyframe = -.infinity
                lock.withLock { encoded = nil }
                logCodecFailure("编码", error)
                if waitingForIDR { requestKeyframeAfterCooldown() }
                return nil
            }
        }

        private func fittedImage(_ image: CVPixelBuffer) throws -> CVPixelBuffer {
            let width = encodeWidth, height = encodeHeight
            if CVPixelBufferGetWidth(image) == width, CVPixelBufferGetHeight(image) == height { return image }
            // 复用池化缓冲：逐帧 CVPixelBufferCreate 的 IOSurface 分配洪流（1600×704@30FPS ≈ 132MB/s）
            // 会推高 jetsam 物理内存占用，触发内存警告直至杀进程。
            if fittedBufferPool == nil || fittedBufferSize != (width, height) {
                var pool: CVPixelBufferPool?
                let attributes: [CFString: Any] = [
                    kCVPixelBufferPixelFormatTypeKey: kCVPixelFormatType_32BGRA,
                    kCVPixelBufferWidthKey: width,
                    kCVPixelBufferHeightKey: height,
                    kCVPixelBufferIOSurfacePropertiesKey: [:] as CFDictionary,
                ]
                let status = CVPixelBufferPoolCreate(kCFAllocatorDefault, nil, attributes as CFDictionary, &pool)
                guard status == kCVReturnSuccess, let pool else {
                    throw ConfigurationError("无法分配\(profile.title)缩放画面（\(status)）")
                }
                fittedBufferPool = pool
                fittedBufferSize = (width, height)
            }
            var buffer: CVPixelBuffer?
            let status = CVPixelBufferPoolCreatePixelBuffer(kCFAllocatorDefault, fittedBufferPool!, &buffer)
            guard status == kCVReturnSuccess, let buffer else {
                throw ConfigurationError("无法分配\(profile.title)缩放画面（\(status)）")
            }
            let source = CIImage(cvPixelBuffer: image)
            let scale = min(CGFloat(width) / source.extent.width, CGFloat(height) / source.extent.height)
            let scaled = source.transformed(by: CGAffineTransform(scaleX: scale, y: scale))
            let positioned = scaled.transformed(by: CGAffineTransform(
                translationX: (CGFloat(width) - scaled.extent.width) / 2,
                y: (CGFloat(height) - scaled.extent.height) / 2))
            let bounds = CGRect(x: 0, y: 0, width: width, height: height)
            compositor.render(positioned.composited(over: CIImage(color: .black)).cropped(to: bounds),
                              to: buffer, bounds: bounds, colorSpace: CGColorSpaceCreateDeviceRGB())
            return buffer
        }

        /// 输入解码帧长时间不更新（锁屏 -12903、CarPlay 停流）时请求刷新视频源；
        /// 与 PR #393 的 KeyframeRequestSchedule/CodecCooldownRecovery 配合，避免只重发旧帧。
        /// 调用方必须位于 Session 的串行 queue 上。
        private func refreshStalledInput(at now: TimeInterval) {
            let evaluation = pullWatchdog.evaluatePull(
                at: now,
                waitingForIDR: waitingForIDR,
                canRebuildCodec: codecCooldown.canRebuild(at: now)
            )
            if evaluation.rebuildEncoder {
                encoder?.invalidate()
                encoder = nil
                lock.withLock { encoded = nil }
                lastKeyframe = -.infinity
                onLog("\(profile.title) 连续未编码出画面，重建编码器")
            }
            guard evaluation.requestKeyframe else { return }
            lastKeyframe = -.infinity
            requestKeyframe()
            onLog("\(profile.title) 输入画面停滞，已请求刷新视频源")
        }

        private func requestKeyframeAfterCooldown(at now: TimeInterval = ProcessInfo.processInfo.systemUptime) {
            handleCooldownKeyframeAction(codecCooldown.keyframeAction(at: now))
        }

        private func handleCooldownKeyframeAction(_ action: CodecCooldownRecovery.KeyframeAction) {
            switch action {
            case .requestNow:
                lastKeyframe = -.infinity
                requestKeyframe()
            case .coalesced:
                break
            case let .scheduleAfter(delay: delay, token: token):
                queue.asyncAfter(deadline: .now() + delay) { [weak self] in
                    guard let self, self.lock.withLock({ !self.cancelled && self.acceptingFrames }) else { return }
                    let now = ProcessInfo.processInfo.systemUptime
                    let stillNeeded = self.waitingForIDR
                    if let next = self.codecCooldown.fireScheduledKeyframe(token: token, at: now, stillNeeded: stillNeeded) {
                        self.handleCooldownKeyframeAction(next)
                    }
                }
            }
        }

        private func logCodecFailure(_ stage: String, _ error: Error) {
            if codecCooldown.recordFailure(at: ProcessInfo.processInfo.systemUptime) {
                onLog("\(profile.title)\(stage)恢复：\(error.localizedDescription)")
            }
        }

        private func report(_ message: String, revision: UInt64? = nil) {
            let changed = lock.withLock {
                guard !cancelled, revision == nil || revision == pictureRevision,
                      message != status || revision != statusRevision else { return false }
                status = message; statusRevision = revision
                return true
            }
            guard changed else { return }
            DispatchQueue.main.async { [weak self] in
                guard let self, self.lock.withLock({
                    !self.cancelled && self.status == message && self.statusRevision == revision &&
                        (revision == nil || revision == self.pictureRevision)
                }) else { return }
                self.onState(message)
            }
        }

        func close() {
            lock.withLock { acceptingFrames = false }
            erya?.close(); kove450RR?.close(); yunmo?.close(); closeSymYunmo(); thinker?.close(); shouqu?.close()
            decoder?.invalidate()
            decoder = nil
            encoder?.invalidate()
            encoder = nil
            fittedBufferPool = nil
            latest = nil
        }
    }
}
