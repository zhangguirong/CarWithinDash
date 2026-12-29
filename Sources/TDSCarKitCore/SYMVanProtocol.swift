import Foundation

/// 三阳 HUSKY ADV 300 本地 BLE VAN 协议核心（只读车况）。
/// 帧：`24 | cmd | len | payload | xor | 0A`，`len = payload.count + 4`，`xor = XOR(24..payload)`。
/// 与 Android `SymVanBleProtocol.kt` 同逻辑、同测试向量；无 CoreBluetooth 依赖。
public enum SYMVanCommand {
    public static let handshake: UInt8 = 0x30
    public static let support: UInt8 = 0x31
    public static let realtime: UInt8 = 0x32
    public static let nonRealtime: UInt8 = 0x33
    public static let oilHistory: UInt8 = 0x35
}

public struct SYMVanReading: Equatable {
    public var oilPercent: Int?
    public var coolantC: Int?
    public var gear: Int?
    public var oilTempC: Int?
    public var tirePressureKpa: (Int, Int)?
    public var tireTempC: (Int, Int)?
    public var rangeKm: Int?
    public var tripKm: Int?
    public var odometerKm: Int?
    public var avgFuelL100: Float?
    public var voltageV: Float?
    public var maxSpeedKph: Float?
    public var maintenanceRemainKm: Int?
    public var fault: Int?
    public var speedKph: Int?
    public var rpm: Int?

    public init() {}

    public static func == (lhs: SYMVanReading, rhs: SYMVanReading) -> Bool {
        lhs.oilPercent == rhs.oilPercent && lhs.coolantC == rhs.coolantC && lhs.gear == rhs.gear &&
            lhs.oilTempC == rhs.oilTempC &&
            lhs.tirePressureKpa?.0 == rhs.tirePressureKpa?.0 && lhs.tirePressureKpa?.1 == rhs.tirePressureKpa?.1 &&
            lhs.tireTempC?.0 == rhs.tireTempC?.0 && lhs.tireTempC?.1 == rhs.tireTempC?.1 &&
            lhs.rangeKm == rhs.rangeKm && lhs.tripKm == rhs.tripKm && lhs.odometerKm == rhs.odometerKm &&
            lhs.avgFuelL100 == rhs.avgFuelL100 && lhs.voltageV == rhs.voltageV &&
            lhs.maxSpeedKph == rhs.maxSpeedKph && lhs.maintenanceRemainKm == rhs.maintenanceRemainKm &&
            lhs.fault == rhs.fault && lhs.speedKph == rhs.speedKph && lhs.rpm == rhs.rpm
    }

    /// 新值覆盖旧值，缺失字段保留旧值。
    public func merge(_ other: SYMVanReading) -> SYMVanReading {
        var out = self
        if let v = other.oilPercent { out.oilPercent = v }
        if let v = other.coolantC { out.coolantC = v }
        if let v = other.gear { out.gear = v }
        if let v = other.oilTempC { out.oilTempC = v }
        if let v = other.tirePressureKpa { out.tirePressureKpa = v }
        if let v = other.tireTempC { out.tireTempC = v }
        if let v = other.rangeKm { out.rangeKm = v }
        if let v = other.tripKm { out.tripKm = v }
        if let v = other.odometerKm { out.odometerKm = v }
        if let v = other.avgFuelL100 { out.avgFuelL100 = v }
        if let v = other.voltageV { out.voltageV = v }
        if let v = other.maxSpeedKph { out.maxSpeedKph = v }
        if let v = other.maintenanceRemainKm { out.maintenanceRemainKm = v }
        if let v = other.fault { out.fault = v }
        if let v = other.speedKph { out.speedKph = v }
        if let v = other.rpm { out.rpm = v }
        return out
    }

    public var hasAny: Bool {
        oilPercent != nil || coolantC != nil || rangeKm != nil || voltageV != nil ||
            maintenanceRemainKm != nil || fault != nil || odometerKm != nil || avgFuelL100 != nil ||
            tripKm != nil || tirePressureKpa != nil || tireTempC != nil
    }
}

public enum SYMVanProtocol {
    public struct Frame: Equatable {
        public let cmd: UInt8
        public let payload: [UInt8]
        public let wire: [UInt8]
    }

    public struct ParseResult: Equatable {
        public let reading: SYMVanReading
        public let unknownKey: UInt8?
        public let truncated: Bool

        public init(reading: SYMVanReading, unknownKey: UInt8? = nil, truncated: Bool = false) {
            self.reading = reading
            self.unknownKey = unknownKey
            self.truncated = truncated
        }

        public static func == (lhs: ParseResult, rhs: ParseResult) -> Bool {
            lhs.reading == rhs.reading && lhs.unknownKey == rhs.unknownKey && lhs.truncated == rhs.truncated
        }
    }

    public static let serviceUUID = "0000b360-d6d8-c7ec-bdf0-eab1bfc6bcbc"
    public static let notifyUUIDs = ["0000b362-d6d8-c7ec-bdf0-eab1bfc6bcbc", "0000b363-d6d8-c7ec-bdf0-eab1bfc6bcbc"]
    public static let writeUUID = "0000b364-d6d8-c7ec-bdf0-eab1bfc6bcbc"

    /// F1：旧版 8 键列表。
    public static let supportKeysF1: [UInt8] = [0x05, 0x06, 0x07, 0x09, 0x0A, 0x0B, 0x0C, 0x11]
    /// F2：F1 + 0x0E（总里程）。
    public static let supportKeysF2: [UInt8] = [0x05, 0x06, 0x07, 0x09, 0x0A, 0x0B, 0x0C, 0x11, 0x0E]
    /// F5：全字段列表。
    public static let supportKeysF5: [UInt8] = [0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x11, 0x1C, 0x1E, 0x1F]

    public static func frame(cmd: UInt8, payload: [UInt8]) -> [UInt8] {
        let len = UInt8(payload.count + 4)
        var out: [UInt8] = [0x24, cmd, len]
        out.append(contentsOf: payload)
        var x: UInt8 = 0
        for b in out { x ^= b }
        out.append(x)
        out.append(0x0A)
        return out
    }

    public static func supportFrame(_ keys: [UInt8]) -> [UInt8] {
        frame(cmd: SYMVanCommand.support, payload: keys)
    }

    private static func length(of key: UInt8) -> Int? {
        switch key {
        case 0x01, 0x02, 0x03, 0x04, 0x0C, 0x0D, 0x0F, 0x10, 0x11, 0x1C, 0x1E, 0x20: return 2
        case 0x05, 0x0A, 0x0B, 0x0E: return 4
        case 0x06, 0x07, 0x08, 0x09, 0x12, 0x13, 0x14, 0x15, 0x16, 0x17, 0x18, 0x19,
             0x1A, 0x1B, 0x1D, 0x1F: return 1
        default: return nil
        }
    }

    private static func u8(_ b: [UInt8], _ p: Int) -> Int { Int(b[p]) }
    private static func u16(_ b: [UInt8], _ p: Int) -> Int { Int(b[p]) | (Int(b[p + 1]) << 8) }
    private static func u32(_ b: [UInt8], _ p: Int) -> Int {
        Int(b[p]) | (Int(b[p + 1]) << 8) | (Int(b[p + 2]) << 16) | (Int(b[p + 3]) << 24)
    }

    /// 解析 0x32 / 0x33 共用的 TLV payload；未知 key 停止解析并返回。
    public static func parseTLV(_ payload: [UInt8]) -> ParseResult {
        var r = SYMVanReading()
        var i = 0
        while i < payload.count {
            let key = payload[i]
            guard let len = length(of: key) else { return ParseResult(reading: r, unknownKey: key) }
            let start = i + 1
            if start + len > payload.count { return ParseResult(reading: r, truncated: true) }
            switch key {
            case 0x01: r.speedKph = u16(payload, start)
            case 0x02: r.rpm = u16(payload, start)
            case 0x06: r.oilPercent = u8(payload, start)
            case 0x07: r.coolantC = u8(payload, start)
            case 0x08: r.gear = u8(payload, start)
            case 0x09: r.oilTempC = u8(payload, start) - 40
            case 0x0A:
                let v = u32(payload, start)
                r.tirePressureKpa = ((v >> 24) & 0xFF, (v >> 8) & 0xFF)
            case 0x0B:
                let v = u32(payload, start)
                r.tireTempC = (((v >> 24) & 0xFF) - 40, ((v >> 8) & 0xFF) - 40)
            case 0x0C: r.rangeKm = u16(payload, start)
            case 0x0D: r.tripKm = u16(payload, start)
            case 0x0E: r.odometerKm = u32(payload, start)
            case 0x0F: r.avgFuelL100 = Float(u16(payload, start)) / 10
            case 0x11: r.voltageV = Float(u16(payload, start)) / 10
            case 0x1C: r.maxSpeedKph = Float(u16(payload, start)) / 10
            case 0x1E: r.maintenanceRemainKm = u16(payload, start)
            case 0x1F: r.fault = u8(payload, start)
            default: break
            }
            i = start + len
        }
        return ParseResult(reading: r)
    }

    /// 流式拼帧：通知可能按 20 字节分片；XOR 校验失败或不以 0x0A 结尾则丢 1 字节重同步。
    public final class StreamAssembler {
        private var buffer: [UInt8] = []

        public init() {}

        public func reset() { buffer.removeAll(keepingCapacity: true) }

        public func feed(_ bytes: [UInt8]) -> [Frame] {
            guard !bytes.isEmpty else { return [] }
            buffer.append(contentsOf: bytes)
            var out: [Frame] = []
            while !buffer.isEmpty {
                guard let start = buffer.firstIndex(of: 0x24) else {
                    buffer.removeAll(keepingCapacity: true)
                    break
                }
                if start > 0 { buffer.removeFirst(start) }
                if buffer.count < 3 { break }
                let len = Int(buffer[2])
                if len < 4 {
                    buffer.removeFirst()
                    continue
                }
                let total = len + 1
                if buffer.count < total { break }
                var x: UInt8 = 0
                for i in 0..<(total - 2) { x ^= buffer[i] }
                let xorOk = x == buffer[total - 2]
                let tailOk = buffer[total - 1] == 0x0A
                if !xorOk || !tailOk {
                    buffer.removeFirst()
                    continue
                }
                let cmd = buffer[1]
                let payload = Array(buffer[3..<(3 + len - 4)])
                out.append(Frame(cmd: cmd, payload: payload, wire: Array(buffer[0..<total])))
                buffer.removeFirst(total)
            }
            return out
        }
    }
}
