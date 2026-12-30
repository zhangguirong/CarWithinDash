import UIKit

// MARK: - 诊断探测上下文与结果

/// 诊断/启动前校验共用的仪表握手类型。
struct ConnectionDiagnosticsContext {
    enum Instrument {
        /// 三阳 26 款 Yunmo（TCP 8200，B0/A0 握手，读取 0x32/0x33 尺寸帧）。
        case yunmo
        /// 导入的声明式 JPEG 仪表预设（按 protocolRules 逐步握手）。
        case declared(rules: DeclaredJPEGProtocol, target: String, controlPort: UInt16, videoPort: UInt16)
        /// EasyConn 仪表：TCP 探测 10930。
        case easyConn(port: UInt16)
        /// 其余专用协议：诊断页只检测 AP / Wi‑Fi，不重复握手。
        case notApplicable(String)
    }

    let outputTitle: String
    let instrument: Instrument
    let running: Bool
    let displayedVideo: Bool
}

struct ConnectionDiagnosticsCheck {
    enum Level { case idle, running, ok, warn, fail }
    var level: Level
    var summary: String
    var detail: String = ""
}

/// 纯逻辑探测（可单测）：AP / 本机 Wi‑Fi / 仪表真实握手。
enum ConnectionDiagnosticsProbe {
    static func checkWiFi(localIP: String?, preset: WiFiPreset?) -> ConnectionDiagnosticsCheck {
        guard let localIP, !localIP.isEmpty else {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("未连接 Wi-Fi"),
                                              detail: CWL("请先在系统设置中加入车机热点；未连接 Wi-Fi 时无法启动投屏。"))
        }
        let name = preset?.ssid ?? CWL("未选择预设")
        return ConnectionDiagnosticsCheck(level: .ok, summary: CWL("已连接 · {1}", [localIP]),
                                          detail: CWL("热点 {1}", [name]))
    }

    /// 车机 AP 判定：已选 Wi‑Fi 预设（白名单）+ 本机地址可推导网关。
    static func checkAP(localIP: String?, preset: WiFiPreset?) -> ConnectionDiagnosticsCheck {
        guard let localIP, !localIP.isEmpty else {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("未检测到车机 AP"),
                                              detail: CWL("当前未连接 Wi-Fi，请加入车机热点。"))
        }
        guard let preset, !preset.ssid.isEmpty else {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("当前 Wi-Fi 不是车机 AP"),
                                              detail: CWL("未选择车机 Wi-Fi 预设（热点名称白名单），请在「WiFi 设置」中添加并选择车机热点。"))
        }
        guard let gateway = PxcConnection.gateway(for: localIP) else {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("当前 Wi-Fi 不是车机 AP"),
                                              detail: CWL("无法由本机地址 {1} 推导仪表网关，请重新加入车机热点。", [localIP]))
        }
        return ConnectionDiagnosticsCheck(level: .ok, summary: CWL("已匹配车机热点"),
                                          detail: CWL("热点 {1} · 网关 {2}", [preset.ssid, gateway]))
    }

    /// 仪表握手：三阳 Yunmo / 声明式协议 / EasyConn 分别走真实连接探测。
    static func checkInstrument(context: ConnectionDiagnosticsContext, localIP: String?,
                                timeout: TimeInterval = 8) -> ConnectionDiagnosticsCheck {
        if context.running || context.displayedVideo {
            return ConnectionDiagnosticsCheck(level: .warn, summary: CWL("投屏运行中，已跳过"),
                                              detail: CWL("投屏运行中不重复握手，避免打断当前连接。"))
        }
        guard let localIP, !localIP.isEmpty else {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                              detail: CWL("未连接 Wi-Fi，无法访问仪表。"))
        }
        switch context.instrument {
        case .notApplicable(let reason):
            return ConnectionDiagnosticsCheck(level: .ok, summary: CWL("无需握手"), detail: reason)
        case .easyConn(let port):
            let target: String
            if let gateway = PxcConnection.gateway(for: localIP) { target = gateway }
            else {
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                                  detail: CWL("无法推导仪表地址。"))
            }
            do {
                let sock = try TailingSocket.create()
                defer { sock.close() }
                try sock.connect(localIP: localIP, remoteIP: target, port: port, timeout: min(2, timeout))
                return ConnectionDiagnosticsCheck(level: .ok, summary: CWL("EasyConn 可达"),
                                                  detail: "TCP \(target):\(port)")
            } catch {
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                                  detail: CWL("TCP {1}:{2} 不可达：{3}", [target, String(port), String(describing: error.localizedDescription)]))
            }
        case .yunmo:
            guard let target = PxcConnection.gateway(for: localIP) else {
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                                  detail: CWL("无法推导仪表网关。"))
            }
            return probeSymYunmo(localIP: localIP, target: target, timeout: timeout)
        case .declared(let rules, let explicitTarget, let controlPort, let videoPort):
            let target = explicitTarget.isEmpty ? (PxcConnection.gateway(for: localIP) ?? "") : explicitTarget
            guard !target.isEmpty else {
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                                  detail: CWL("预设缺少仪表地址。"))
            }
            let deadline = Date().addingTimeInterval(timeout)
            do {
                let connection = try DeclaredJPEGConnection(local: localIP, target: target,
                                                            controlPort: controlPort, videoPort: videoPort, rules: rules)
                defer { connection.finish() }
                let display = try connection.start { Date() < deadline }
                return ConnectionDiagnosticsCheck(level: .ok, summary: CWL("握手成功"),
                                                  detail: "\(display.width)×\(display.height) · JPEG · \(display.fps) FPS · \(target):\(controlPort)")
            } catch {
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                                  detail: String(describing: error.localizedDescription))
            }
        }
    }

    /// 三阳 Yunmo：TCP 8200 → B0{1,0,1} + A0{6} → 等 0x32/0x33 尺寸帧；退出时发 A0{2}/A0{5}。
    private static func probeSymYunmo(localIP: String, target: String, timeout: TimeInterval) -> ConnectionDiagnosticsCheck {
        let port = UInt16(SymYunmoPolicy.port)
        let sock: TailingSocket
        do { sock = try TailingSocket.create() } catch {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                              detail: String(describing: error.localizedDescription))
        }
        var connected = false
        defer {
            if connected {
                try? sock.write(SymYunmoProtocol.simple(0xa0, Data([2])), timeout: 0.15)
                try? sock.write(SymYunmoProtocol.simple(0xa0, Data([5])), timeout: 0.15)
            }
            sock.close()
        }
        do {
            try sock.connect(localIP: localIP, remoteIP: target, port: port, timeout: min(2, timeout))
            connected = true
            try sock.write(SymYunmoProtocol.simple(0xb0, Data([1, 0, 1])), timeout: 1.0)
            try sock.write(SymYunmoProtocol.simple(0xa0, Data([6])), timeout: 1.0)
        } catch {
            return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                              detail: CWL("TCP {1}:{2} 连接失败：{3}", [target, String(port), String(describing: error.localizedDescription)]))
        }
        let deadline = Date().addingTimeInterval(timeout)
        var confirmed = false
        while Date() < deadline {
            let remaining = deadline.timeIntervalSinceNow
            guard remaining > 0.05 else { break }
            let frame: SymYunmoProtocol.Frame
            do {
                frame = try SymYunmoProtocol.read { try sock.readExactly($0, timeout: min(remaining, 1.0)) }
            } catch {
                if remaining < 0.05 { break }
                // 读取超时/单帧异常时继续等待剩余时间内的后续帧。
                if let tailing = error as? TailingError, case .timeout = tailing { continue }
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                                  detail: CWL("握手失败：{1}", [String(describing: error.localizedDescription)]))
            }
            if frame.command == 0xa0, frame.payload.first == 6 { confirmed = true }
            if frame.command == 0x32 || frame.command == 0x33, let dims = SymYunmoProtocol.dimensions(frame.payload) {
                let detail = "\(dims.0)×\(dims.1) · JPEG · \(target):\(port)" + (confirmed ? "" : CWL(" · 未收到显示模式确认"))
                return ConnectionDiagnosticsCheck(level: .ok, summary: CWL("握手成功"), detail: detail)
            }
            if frame.command == 0x34 {
                return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表拒绝显示请求"),
                                                  detail: CWL("仪表返回 0x34，请确认仪表已进入互联页面。"))
            }
        }
        return ConnectionDiagnosticsCheck(level: .fail, summary: CWL("仪表未连接"),
                                          detail: CWL("TCP {1}:{2} 已连接，但在 {3} 秒内未收到仪表尺寸帧，请确认仪表处于互联页面。",
                                                      [target, String(port), String(Int(timeout))]))
    }
}

// MARK: - 诊断页

/// 独立诊断页：圆形大按钮 + AP / Wi‑Fi / 仪表三行检测结果；真实握手、可取消、投屏中跳过握手。
final class ConnectionDiagnosticsViewController: UIViewController {
    private let context: ConnectionDiagnosticsContext
    private let gradient = CAGradientLayer()
    private let hintLabel = UILabel()
    private let bigButton = UIControl()
    private weak var bigInner: UIView?
    private let bigGradient = CAGradientLayer()
    private let bigIcon = UIImageView()
    private let bigTitle = UILabel()
    private let bigSub = UILabel()
    private let apRow: DiagnosticsRowView
    private let wifiRow: DiagnosticsRowView
    private let instrumentRow: DiagnosticsRowView
    private let copyButton = UIControl()
    private let closeButton = UIControl()
    private weak var footerBar: UIView?

    private let stateLock = NSLock()
    private var runID = UUID()
    private var running = false

    init(context: ConnectionDiagnosticsContext) {
        self.context = context
        self.apRow = DiagnosticsRowView(title: CWL("车机 AP"))
        self.wifiRow = DiagnosticsRowView(title: CWL("本机 Wi-Fi"))
        self.instrumentRow = DiagnosticsRowView(title: CWL("仪表握手"))
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = DashboardPalette.backgroundBottom
        gradient.startPoint = CGPoint(x: 0.5, y: 0)
        gradient.endPoint = CGPoint(x: 0.5, y: 1)
        view.layer.insertSublayer(gradient, at: 0)
        buildNav()
        buildBody()
        applyTraitColors()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        applyTraitColors()
    }

    private func applyTraitColors() {
        let trait = traitCollection
        let dark = trait.userInterfaceStyle == .dark
        gradient.colors = [DashboardPalette.backgroundTop.resolvedColor(with: trait).cgColor,
                           DashboardPalette.backgroundBottom.resolvedColor(with: trait).cgColor]
        // 顶栏/底栏透明，透出页面渐变，避免浅色模式出现白色横条（与 Android 自绘顶栏一致）
        navBar?.backgroundColor = .clear
        footerBar?.backgroundColor = .clear
        bigInner?.backgroundColor = dark
            ? UIColor(red: 28 / 255, green: 35 / 255, blue: 48 / 255, alpha: 1)
            : UIColor(white: 1, alpha: 0.92)
        bigGradient.colors = dark
            ? [UIColor(red: 43 / 255, green: 52 / 255, blue: 70 / 255, alpha: 1).cgColor,
               UIColor(red: 28 / 255, green: 35 / 255, blue: 48 / 255, alpha: 1).cgColor,
               UIColor(red: 17 / 255, green: 23 / 255, blue: 37 / 255, alpha: 1).cgColor]
            : [UIColor(white: 1, alpha: 1).cgColor,
               UIColor(red: 227 / 255, green: 231 / 255, blue: 238 / 255, alpha: 1).cgColor]
        bigTitle.textColor = dark ? UIColor(white: 0.96, alpha: 1) : UIColor(red: 29 / 255, green: 31 / 255, blue: 34 / 255, alpha: 1)
        bigSub.textColor = dark ? UIColor(white: 0.68, alpha: 1) : UIColor(red: 107 / 255, green: 114 / 255, blue: 128 / 255, alpha: 1)
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        gradient.frame = view.bounds
        bigGradient.frame = bigButton.bounds
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        traitCollection.userInterfaceStyle == .dark ? .lightContent : .default
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        navigationController?.setNavigationBarHidden(true, animated: false)
        setNeedsStatusBarAppearanceUpdate()
        startCheck()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        setRunID(UUID())
    }

    // MARK: UI

    private func buildNav() {
        let nav = UIView()
        nav.translatesAutoresizingMaskIntoConstraints = false
        nav.backgroundColor = .clear
        view.addSubview(nav)

        let back = UIButton(type: .system)
        back.translatesAutoresizingMaskIntoConstraints = false
        back.setImage(safeSymbol("chevron.left", fallback: "arrow.left",
                                 configuration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold)), for: .normal)
        back.tintColor = DashboardPalette.primaryText
        back.accessibilityLabel = CWL("返回")
        back.addAction(UIAction { [weak self] _ in self?.goBack() }, for: .touchUpInside)
        nav.addSubview(back)

        let title = UILabel()
        title.translatesAutoresizingMaskIntoConstraints = false
        title.text = CWL("连接诊断")
        title.font = .systemFont(ofSize: 17, weight: .bold)
        title.textColor = DashboardPalette.primaryText
        title.textAlignment = .center
        nav.addSubview(title)

        let retry = UIButton(type: .system)
        retry.translatesAutoresizingMaskIntoConstraints = false
        retry.setTitle(CWL("重新检测"), for: .normal)
        retry.setTitleColor(DashboardPalette.accent, for: .normal)
        retry.titleLabel?.font = .systemFont(ofSize: 12.5, weight: .semibold)
        retry.accessibilityLabel = CWL("重新检测")
        retry.addAction(UIAction { [weak self] _ in self?.startCheck() }, for: .touchUpInside)
        nav.addSubview(retry)

        let line = UIView()
        line.translatesAutoresizingMaskIntoConstraints = false
        line.backgroundColor = DashboardPalette.cardBorder
        nav.addSubview(line)

        NSLayoutConstraint.activate([
            nav.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            nav.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            nav.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            nav.heightAnchor.constraint(equalToConstant: 48),
            back.leadingAnchor.constraint(equalTo: nav.leadingAnchor, constant: 10),
            back.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            back.widthAnchor.constraint(equalToConstant: 44),
            back.heightAnchor.constraint(equalToConstant: 44),
            title.centerXAnchor.constraint(equalTo: nav.centerXAnchor),
            title.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            retry.trailingAnchor.constraint(equalTo: nav.trailingAnchor, constant: -14),
            retry.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            line.leadingAnchor.constraint(equalTo: nav.leadingAnchor),
            line.trailingAnchor.constraint(equalTo: nav.trailingAnchor),
            line.bottomAnchor.constraint(equalTo: nav.bottomAnchor),
            line.heightAnchor.constraint(equalToConstant: 0.5)
        ])
        self.navBar = nav
    }

    private weak var navBar: UIView?

    private func buildBody() {
        let footer = UIView()
        footer.translatesAutoresizingMaskIntoConstraints = false
        footer.backgroundColor = .clear
        view.addSubview(footer)
        footerBar = footer
        let footLine = UIView()
        footLine.translatesAutoresizingMaskIntoConstraints = false
        footLine.backgroundColor = DashboardPalette.cardBorder
        footer.addSubview(footLine)

        configureFooterButton(copyButton, title: CWL("复制诊断信息"), background: DashboardPalette.pillBackground,
                              titleColor: DashboardPalette.primaryText)
        copyButton.addAction(UIAction { [weak self] _ in self?.copyReport() }, for: .touchUpInside)
        configureFooterButton(closeButton, title: CWL("返回首页"), background: UIColor(red: 38 / 255, green: 82 / 255, blue: 224 / 255, alpha: 1),
                              titleColor: .white)
        closeButton.addAction(UIAction { [weak self] _ in self?.goBack() }, for: .touchUpInside)
        let footStack = UIStackView(arrangedSubviews: [copyButton, closeButton])
        footStack.translatesAutoresizingMaskIntoConstraints = false
        footStack.axis = .horizontal
        footStack.distribution = .fillEqually
        footStack.spacing = 10
        footer.addSubview(footStack)
        NSLayoutConstraint.activate([
            footer.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            footer.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            footer.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            footLine.leadingAnchor.constraint(equalTo: footer.leadingAnchor),
            footLine.trailingAnchor.constraint(equalTo: footer.trailingAnchor),
            footLine.topAnchor.constraint(equalTo: footer.topAnchor),
            footLine.heightAnchor.constraint(equalToConstant: 0.5),
            footStack.topAnchor.constraint(equalTo: footer.topAnchor, constant: 14),
            footStack.leadingAnchor.constraint(equalTo: footer.leadingAnchor, constant: 18),
            footStack.trailingAnchor.constraint(equalTo: footer.trailingAnchor, constant: -18),
            footStack.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -10),
            copyButton.heightAnchor.constraint(equalToConstant: 46)
        ])

        let content = UIStackView()
        content.translatesAutoresizingMaskIntoConstraints = false
        content.axis = .vertical
        content.alignment = .fill
        content.spacing = 9
        view.addSubview(content)

        hintLabel.font = .systemFont(ofSize: 11.5, weight: .medium)
        hintLabel.textColor = DashboardPalette.secondaryText
        hintLabel.textAlignment = .center
        hintLabel.numberOfLines = 0
        hintLabel.text = CWL("依次检测车机热点（AP）、本机 Wi‑Fi 与仪表握手；投屏运行中跳过仪表握手。")
        content.addArrangedSubview(hintLabel)

        buildBigButton()
        let buttonWrap = UIView()
        buttonWrap.translatesAutoresizingMaskIntoConstraints = false
        buttonWrap.addSubview(bigButton)
        NSLayoutConstraint.activate([
            bigButton.centerXAnchor.constraint(equalTo: buttonWrap.centerXAnchor),
            bigButton.topAnchor.constraint(equalTo: buttonWrap.topAnchor, constant: 2),
            bigButton.bottomAnchor.constraint(equalTo: buttonWrap.bottomAnchor, constant: -2),
            bigButton.widthAnchor.constraint(equalToConstant: 180),
            bigButton.heightAnchor.constraint(equalToConstant: 180)
        ])
        content.addArrangedSubview(buttonWrap)

        content.addArrangedSubview(apRow)
        content.addArrangedSubview(wifiRow)
        content.addArrangedSubview(instrumentRow)
        content.setCustomSpacing(8, after: buttonWrap)

        NSLayoutConstraint.activate([
            content.topAnchor.constraint(equalTo: navBar!.bottomAnchor, constant: 12),
            content.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 18),
            content.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -18),
            content.bottomAnchor.constraint(lessThanOrEqualTo: footer.topAnchor, constant: -8)
        ])
        resetRows()
    }

    private func configureFooterButton(_ button: UIControl, title: String, background: UIColor, titleColor: UIColor) {
        button.translatesAutoresizingMaskIntoConstraints = false
        button.backgroundColor = background
        button.layer.cornerRadius = 14
        button.layer.cornerCurve = .continuous
        let label = UILabel()
        label.translatesAutoresizingMaskIntoConstraints = false
        label.text = title
        label.font = .systemFont(ofSize: 13.5, weight: .bold)
        label.textColor = titleColor
        label.textAlignment = .center
        label.isUserInteractionEnabled = false
        button.addSubview(label)
        NSLayoutConstraint.activate([
            label.centerXAnchor.constraint(equalTo: button.centerXAnchor),
            label.centerYAnchor.constraint(equalTo: button.centerYAnchor),
            label.leadingAnchor.constraint(greaterThanOrEqualTo: button.leadingAnchor, constant: 8)
        ])
        button.isAccessibilityElement = true
        button.accessibilityLabel = title
        button.accessibilityTraits = .button
    }

    private func buildBigButton() {
        bigButton.translatesAutoresizingMaskIntoConstraints = false
        bigButton.layer.cornerRadius = 90
        bigButton.layer.cornerCurve = .continuous
        bigButton.layer.borderWidth = 3
        bigButton.layer.borderColor = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1).cgColor
        bigButton.layer.shadowColor = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1).cgColor
        bigButton.layer.shadowOpacity = 0.18
        bigButton.layer.shadowRadius = 12
        bigButton.layer.shadowOffset = CGSize(width: 0, height: 8)
        bigButton.clipsToBounds = false
        bigButton.isAccessibilityElement = true
        bigButton.accessibilityLabel = CWL("重新检测连接")
        bigButton.accessibilityTraits = .button
        bigButton.addAction(UIAction { [weak self] _ in
            guard let self, !self.running else { return }
            self.startCheck()
        }, for: .touchUpInside)

        let inner = UIView()
        inner.translatesAutoresizingMaskIntoConstraints = false
        inner.backgroundColor = UIColor(white: 1, alpha: 0.92)
        inner.layer.cornerRadius = 81
        inner.layer.cornerCurve = .continuous
        inner.isUserInteractionEnabled = false
        inner.clipsToBounds = true
        bigButton.addSubview(inner)
        bigInner = inner
        NSLayoutConstraint.activate([
            inner.leadingAnchor.constraint(equalTo: bigButton.leadingAnchor),
            inner.trailingAnchor.constraint(equalTo: bigButton.trailingAnchor),
            inner.topAnchor.constraint(equalTo: bigButton.topAnchor),
            inner.bottomAnchor.constraint(equalTo: bigButton.bottomAnchor)
        ])
        bigGradient.type = .radial
        bigGradient.colors = [UIColor(white: 1, alpha: 1).cgColor,
                              UIColor(red: 227 / 255, green: 231 / 255, blue: 238 / 255, alpha: 1).cgColor]
        bigGradient.startPoint = CGPoint(x: 0.5, y: 0.38)
        bigGradient.endPoint = CGPoint(x: 1.05, y: 1.05)
        inner.layer.insertSublayer(bigGradient, at: 0)

        bigIcon.translatesAutoresizingMaskIntoConstraints = false
        bigIcon.image = safeSymbol("arrow.clockwise", fallback: "arrow.triangle.2.circlepath",
                                   configuration: UIImage.SymbolConfiguration(pointSize: 42, weight: .semibold))
        bigIcon.tintColor = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1)
        bigIcon.contentMode = .scaleAspectFit
        bigIcon.isUserInteractionEnabled = false
        inner.addSubview(bigIcon)

        bigTitle.translatesAutoresizingMaskIntoConstraints = false
        bigTitle.text = CWL("重新检测")
        bigTitle.font = .systemFont(ofSize: 16, weight: .heavy)
        bigTitle.textColor = UIColor(red: 29 / 255, green: 31 / 255, blue: 34 / 255, alpha: 1)
        bigTitle.textAlignment = .center
        bigTitle.isUserInteractionEnabled = false
        inner.addSubview(bigTitle)

        bigSub.translatesAutoresizingMaskIntoConstraints = false
        bigSub.text = CWL("点击开始检测")
        bigSub.font = .systemFont(ofSize: 10.5, weight: .semibold)
        bigSub.textColor = UIColor(red: 107 / 255, green: 114 / 255, blue: 128 / 255, alpha: 1)
        bigSub.textAlignment = .center
        bigSub.isUserInteractionEnabled = false
        inner.addSubview(bigSub)

        NSLayoutConstraint.activate([
            inner.centerXAnchor.constraint(equalTo: bigButton.centerXAnchor),
            inner.centerYAnchor.constraint(equalTo: bigButton.centerYAnchor),
            bigIcon.centerXAnchor.constraint(equalTo: inner.centerXAnchor),
            bigIcon.centerYAnchor.constraint(equalTo: inner.centerYAnchor, constant: -18),
            bigIcon.widthAnchor.constraint(equalToConstant: 46),
            bigIcon.heightAnchor.constraint(equalToConstant: 46),
            bigTitle.topAnchor.constraint(equalTo: bigIcon.bottomAnchor, constant: 8),
            bigTitle.leadingAnchor.constraint(equalTo: inner.leadingAnchor, constant: 10),
            bigTitle.trailingAnchor.constraint(equalTo: inner.trailingAnchor, constant: -10),
            bigSub.topAnchor.constraint(equalTo: bigTitle.bottomAnchor, constant: 3),
            bigSub.leadingAnchor.constraint(equalTo: inner.leadingAnchor, constant: 8),
            bigSub.trailingAnchor.constraint(equalTo: inner.trailingAnchor, constant: -8)
        ])
    }

    private func resetRows() {
        let idle = ConnectionDiagnosticsCheck(level: .idle, summary: "—")
        apRow.apply(idle)
        wifiRow.apply(idle)
        instrumentRow.apply(idle)
    }

    private func setLoading(_ value: Bool) {
        running = value
        bigButton.isUserInteractionEnabled = !value
        let green = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1)
        let blue = UIColor(red: 56 / 255, green: 102 / 255, blue: 242 / 255, alpha: 1)
        bigButton.layer.borderColor = (value ? blue : green).cgColor
        bigButton.layer.shadowColor = (value ? blue : green).cgColor
        bigIcon.tintColor = value ? blue : green
        bigTitle.text = value ? CWL("检测中…") : CWL("重新检测")
        bigSub.text = value ? CWL("正在进行真实握手") : CWL("点击开始检测")
        if value {
            let spin = CABasicAnimation(keyPath: "transform.rotation.z")
            spin.fromValue = 0
            spin.toValue = CGFloat.pi * 2
            spin.duration = 1.1
            spin.repeatCount = .infinity
            spin.isRemovedOnCompletion = false
            bigIcon.layer.add(spin, forKey: "diag.spin")
        } else {
            bigIcon.layer.removeAnimation(forKey: "diag.spin")
        }
        bigButton.accessibilityLabel = bigTitle.text
    }

    // MARK: 检测流程

    private func startCheck() {
        guard !running else { return }
        let id = UUID()
        setRunID(id)
        setLoading(true)
        hintLabel.text = CWL("正在检测车机 AP…")
        let runningCheck = ConnectionDiagnosticsCheck(level: .running, summary: CWL("检测中…"))
        apRow.apply(runningCheck)
        wifiRow.apply(.init(level: .idle, summary: "—"))
        instrumentRow.apply(.init(level: .idle, summary: "—"))

        let context = self.context
        let localIP = ReceiverConfiguration.wifiIPv4Address()
        let preset = WiFiPresetStore.selected()

        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            func isActive() -> Bool { self?.isCurrent(id) ?? false }

            let ap = ConnectionDiagnosticsProbe.checkAP(localIP: localIP, preset: preset)
            DispatchQueue.main.async { if isActive() { self?.apRow.apply(ap) } }
            guard isActive() else { return }

            DispatchQueue.main.async { if isActive() {
                self?.hintLabel.text = CWL("正在检测本机 Wi-Fi…")
                self?.wifiRow.apply(runningCheck)
            } }
            let wifi = ConnectionDiagnosticsProbe.checkWiFi(localIP: localIP, preset: preset)
            DispatchQueue.main.async { if isActive() { self?.wifiRow.apply(wifi) } }
            guard isActive() else { return }

            DispatchQueue.main.async { if isActive() {
                self?.hintLabel.text = CWL("正在与仪表握手（最长 8 秒）…")
                self?.instrumentRow.apply(runningCheck)
            } }
            let instrument = ConnectionDiagnosticsProbe.checkInstrument(context: context, localIP: localIP, timeout: 8)
            DispatchQueue.main.async {
                guard let self, self.isCurrent(id) else { return }
                self.instrumentRow.apply(instrument)
                self.finish(ap: ap, wifi: wifi, instrument: instrument)
            }
        }
    }

    private func setRunID(_ id: UUID) {
        stateLock.lock()
        runID = id
        stateLock.unlock()
    }

    private func isCurrent(_ id: UUID) -> Bool {
        stateLock.lock()
        defer { stateLock.unlock() }
        return runID == id
    }

    private func finish(ap: ConnectionDiagnosticsCheck, wifi: ConnectionDiagnosticsCheck,
                        instrument: ConnectionDiagnosticsCheck) {
        setLoading(false)
        let allOK = ap.level == .ok && wifi.level == .ok && (instrument.level == .ok || instrument.level == .warn)
        hintLabel.text = allOK
            ? CWL("检测完成：可以点击首页「启动 CarPlay」。")
            : CWL("检测完成：请按上方提示处理后再启动投屏。")
    }

    // MARK: 动作

    private func copyReport() {
        let lines = [
            CWL("连接诊断") + " · \(context.outputTitle)",
            "\(CWL("车机 AP"))：\(apRow.stateText)",
            "\(CWL("本机 Wi-Fi"))：\(wifiRow.stateText)",
            "\(CWL("仪表握手"))：\(instrumentRow.stateText)",
            CWL("本机地址：{1}", [ReceiverConfiguration.wifiIPv4Address() ?? CWL("无")])
        ]
        UIPasteboard.general.string = lines.joined(separator: "\n")
        hintLabel.text = CWL("诊断信息已复制到剪贴板")
    }

    private func goBack() {
        setRunID(UUID())
        if let navigationController, navigationController.viewControllers.first !== self {
            navigationController.popViewController(animated: true)
        } else if navigationController != nil {
            navigationController?.setNavigationBarHidden(true, animated: false)
            navigationController?.popToRootViewController(animated: true)
        } else {
            dismiss(animated: true)
        }
    }
}

// MARK: - 行视图

private final class DiagnosticsRowView: UIView {
    private let dot = UIView()
    private let titleLabel = UILabel()
    private let resultLabel = UILabel()
    private let detailLabel = UILabel()
    private var detailText = ""

    init(title: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = DashboardPalette.cardTop
        layer.cornerRadius = 14
        layer.cornerCurve = .continuous
        layer.borderWidth = 1
        layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor

        dot.translatesAutoresizingMaskIntoConstraints = false
        dot.layer.cornerRadius = 5
        dot.backgroundColor = DashboardPalette.tertiaryText
        dot.widthAnchor.constraint(equalToConstant: 10).isActive = true
        dot.heightAnchor.constraint(equalToConstant: 10).isActive = true

        titleLabel.font = .systemFont(ofSize: 13, weight: .bold)
        titleLabel.textColor = DashboardPalette.primaryText
        titleLabel.text = title
        titleLabel.numberOfLines = 1
        titleLabel.setContentCompressionResistancePriority(.defaultHigh, for: .horizontal)

        resultLabel.font = .systemFont(ofSize: 11, weight: .heavy)
        resultLabel.textAlignment = .right
        resultLabel.textColor = DashboardPalette.tertiaryText
        resultLabel.numberOfLines = 1
        resultLabel.setContentCompressionResistancePriority(.required, for: .horizontal)
        resultLabel.setContentHuggingPriority(.required, for: .horizontal)

        let topRow = UIStackView(arrangedSubviews: [dot, titleLabel, resultLabel])
        topRow.translatesAutoresizingMaskIntoConstraints = false
        topRow.axis = .horizontal
        topRow.alignment = .center
        topRow.spacing = 8

        detailLabel.font = .systemFont(ofSize: 10.5, weight: .medium)
        detailLabel.numberOfLines = 0
        detailLabel.textColor = DashboardPalette.secondaryText
        detailLabel.isHidden = true

        let stack = UIStackView(arrangedSubviews: [topRow, detailLabel])
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.axis = .vertical
        stack.alignment = .fill
        stack.spacing = 5
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 11),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -11),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: 9),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -8),
            topRow.heightAnchor.constraint(greaterThanOrEqualToConstant: 16)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        backgroundColor = DashboardPalette.cardTop.resolvedColor(with: traitCollection)
        layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor
        titleLabel.textColor = DashboardPalette.primaryText.resolvedColor(with: traitCollection)
    }

    var stateText: String {
        let result = resultLabel.text ?? ""
        return detailText.isEmpty ? result : result + " · " + detailText
    }

    func apply(_ check: ConnectionDiagnosticsCheck) {
        detailText = check.detail
        resultLabel.text = check.summary
        switch check.level {
        case .idle:
            dot.backgroundColor = DashboardPalette.tertiaryText.resolvedColor(with: traitCollection)
            resultLabel.textColor = DashboardPalette.tertiaryText.resolvedColor(with: traitCollection)
        case .running:
            dot.backgroundColor = UIColor(red: 56 / 255, green: 102 / 255, blue: 242 / 255, alpha: 1)
            resultLabel.textColor = UIColor(red: 56 / 255, green: 102 / 255, blue: 242 / 255, alpha: 1)
        case .ok:
            dot.backgroundColor = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1)
            resultLabel.textColor = UIColor(red: 19 / 255, green: 138 / 255, blue: 82 / 255, alpha: 1)
        case .warn:
            dot.backgroundColor = UIColor(red: 229 / 255, green: 160 / 255, blue: 36 / 255, alpha: 1)
            resultLabel.textColor = UIColor(red: 183 / 255, green: 121 / 255, blue: 31 / 255, alpha: 1)
        case .fail:
            dot.backgroundColor = UIColor(red: 229 / 255, green: 72 / 255, blue: 77 / 255, alpha: 1)
            resultLabel.textColor = UIColor(red: 213 / 255, green: 59 / 255, blue: 59 / 255, alpha: 1)
        }
        switch check.level {
        case .fail:
            detailLabel.textColor = UIColor(red: 185 / 255, green: 43 / 255, blue: 43 / 255, alpha: 1)
        case .warn:
            detailLabel.textColor = UIColor(red: 156 / 255, green: 105 / 255, blue: 19 / 255, alpha: 1)
        default:
            detailLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: traitCollection)
        }
        detailLabel.text = detailText
        detailLabel.isHidden = detailText.isEmpty
    }
}
