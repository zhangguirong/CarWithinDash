import UIKit
import Photos

// MARK: - Theme model

/// 首页主题：`classic` 为现有首页（默认，零改动）；`poster` 为参考图「车辆海报」主题。
enum HomeTheme: String, CaseIterable {
    case classic
    case poster

    var title: String {
        switch self {
        case .classic: return CWL("经典卡片")
        case .poster: return CWL("车辆海报")
        }
    }

    var summary: String {
        switch self {
        case .classic: return CWL("经典卡片首页") + "\n" + CWL("跟随系统深浅色")
        case .poster: return CWL("全幅车辆海报") + "\n" + CWL("多项状态 · 胶囊底栏")
        }
    }
}

enum HomeThemeStore {
    static let key = "home_theme"

    static var current: HomeTheme {
        guard let raw = UserDefaults.standard.string(forKey: key), let theme = HomeTheme(rawValue: raw) else {
            return .classic
        }
        return theme
    }

    static func save(_ theme: HomeTheme) {
        UserDefaults.standard.set(theme.rawValue, forKey: key)
    }
}

/// 海报主题固定配色（参考图灰阶 + 灰/绿角标两色）。
enum PosterPalette {
    static let topBar = UIColor(red: 244 / 255, green: 245 / 255, blue: 247 / 255, alpha: 1)
    static let heroTop = UIColor(red: 245 / 255, green: 246 / 255, blue: 248 / 255, alpha: 1)
    static let heroBottom = UIColor(red: 228 / 255, green: 231 / 255, blue: 236 / 255, alpha: 1)
    static let ink = UIColor(red: 29 / 255, green: 31 / 255, blue: 34 / 255, alpha: 1)
    static let offDot = UIColor(red: 154 / 255, green: 161 / 255, blue: 172 / 255, alpha: 1)
    static let onDot = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1)
    static let captionBackground = UIColor(red: 43 / 255, green: 44 / 255, blue: 47 / 255, alpha: 1)
    static let captionSecondary = UIColor(red: 210 / 255, green: 211 / 255, blue: 214 / 255, alpha: 1)
    static let captionLink = UIColor(red: 168 / 255, green: 185 / 255, blue: 220 / 255, alpha: 1)
    static let captionTag = UIColor(red: 75 / 255, green: 77 / 255, blue: 82 / 255, alpha: 1)
    static let actionBackground = UIColor(red: 229 / 255, green: 230 / 255, blue: 232 / 255, alpha: 1)
    static let actionIcon = UIColor(red: 35 / 255, green: 155 / 255, blue: 86 / 255, alpha: 1)
    static let railInk = UIColor(red: 59 / 255, green: 62 / 255, blue: 69 / 255, alpha: 1)
    static let railCircle = UIColor(red: 230 / 255, green: 232 / 255, blue: 236 / 255, alpha: 1)
    static let railDarkCircle = UIColor(red: 48 / 255, green: 52 / 255, blue: 60 / 255, alpha: 0.44)
    static let warnBorder = UIColor(red: 232 / 255, green: 72 / 255, blue: 72 / 255, alpha: 1)
    static let warnCircle = UIColor(red: 240 / 255, green: 62 / 255, blue: 62 / 255, alpha: 1)
}

/// 安全取 SF Symbol；旧系统缺少某名字时使用已确认存在于 iOS 16 的兜底符号。
func safeSymbol(_ name: String, fallback: String, configuration: UIImage.SymbolConfiguration) -> UIImage? {
    UIImage(systemName: name, withConfiguration: configuration)
        ?? UIImage(systemName: fallback, withConfiguration: configuration)
}

// MARK: - Reference-style error capsule (D23)

/// 参考图同款错误胶囊：深色半透明底 + 2pt 红描边 + 左侧红底白感叹号圆点，约 2.6s 自动消失、不阻塞操作。
final class RefToastView: UIView {
    private let warnView = UIView()
    private let warnLabel = UILabel()
    private let messageLabel = UILabel()

    init(message: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = UIColor(red: 32 / 255, green: 33 / 255, blue: 36 / 255, alpha: 0.94)
        layer.cornerRadius = 27
        layer.cornerCurve = .continuous
        layer.borderWidth = 2
        layer.borderColor = PosterPalette.warnBorder.cgColor
        layer.shadowColor = UIColor.black.cgColor
        layer.shadowOpacity = 0.28
        layer.shadowRadius = 12
        layer.shadowOffset = CGSize(width: 0, height: 10)
        isUserInteractionEnabled = false

        warnView.translatesAutoresizingMaskIntoConstraints = false
        warnView.backgroundColor = PosterPalette.warnCircle
        warnView.layer.cornerRadius = 11
        warnView.isUserInteractionEnabled = false
        warnLabel.translatesAutoresizingMaskIntoConstraints = false
        warnLabel.text = "!"
        warnLabel.textColor = .white
        warnLabel.font = .systemFont(ofSize: 14, weight: .heavy)
        warnLabel.textAlignment = .center
        warnView.addSubview(warnLabel)
        addSubview(warnView)

        messageLabel.translatesAutoresizingMaskIntoConstraints = false
        messageLabel.text = message
        messageLabel.textColor = .white
        messageLabel.font = .systemFont(ofSize: 12.5, weight: .bold)
        messageLabel.numberOfLines = 1
        messageLabel.lineBreakMode = .byTruncatingTail
        messageLabel.adjustsFontSizeToFitWidth = true
        messageLabel.minimumScaleFactor = 0.62
        addSubview(messageLabel)

        NSLayoutConstraint.activate([
            warnView.widthAnchor.constraint(equalToConstant: 22),
            warnView.heightAnchor.constraint(equalToConstant: 22),
            warnLabel.centerXAnchor.constraint(equalTo: warnView.centerXAnchor),
            warnLabel.centerYAnchor.constraint(equalTo: warnView.centerYAnchor),
            warnView.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 14),
            warnView.centerYAnchor.constraint(equalTo: centerYAnchor),
            messageLabel.leadingAnchor.constraint(equalTo: warnView.trailingAnchor, constant: 8),
            messageLabel.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -18),
            messageLabel.centerYAnchor.constraint(equalTo: centerYAnchor),
            messageLabel.topAnchor.constraint(greaterThanOrEqualTo: topAnchor, constant: 9),
            messageLabel.bottomAnchor.constraint(lessThanOrEqualTo: bottomAnchor, constant: -9),
            heightAnchor.constraint(greaterThanOrEqualToConstant: 54)
        ])
        isAccessibilityElement = true
        accessibilityLabel = message
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    /// 在宿主视图底部（悬浮 3 Tab 上方）展示，2.6s 后自动淡出。
    @discardableResult
    static func show(message: String, in host: UIView, bottomInset: CGFloat = 84) -> RefToastView {
        let toast = RefToastView(message: message)
        host.addSubview(toast)
        NSLayoutConstraint.activate([
            toast.centerXAnchor.constraint(equalTo: host.centerXAnchor),
            toast.bottomAnchor.constraint(equalTo: host.safeAreaLayoutGuide.bottomAnchor, constant: -bottomInset),
            toast.leadingAnchor.constraint(greaterThanOrEqualTo: host.leadingAnchor, constant: 16),
            toast.trailingAnchor.constraint(lessThanOrEqualTo: host.trailingAnchor, constant: -16),
            toast.widthAnchor.constraint(lessThanOrEqualTo: host.widthAnchor, constant: -32)
        ])
        toast.alpha = 0
        UIView.animate(withDuration: 0.18, delay: 0, options: [.allowUserInteraction]) {
            toast.alpha = 1
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.6) { [weak toast] in
            guard let toast, toast.superview != nil else { return }
            UIView.animate(withDuration: 0.25, animations: {
                toast.alpha = 0
            }, completion: { _ in toast.removeFromSuperview() })
        }
        return toast
    }
}

// MARK: - Poster components

/// 顶栏：菜单 / 车型名 / 铃铛，白底 52pt。
final class PosterTopBarView: UIView {
    let menuButton = UIButton(type: .system)
    let titleLabel = UILabel()
    let bellButton = UIButton(type: .system)

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = PosterPalette.topBar
        let config = UIImage.SymbolConfiguration(pointSize: 20, weight: .medium)
        menuButton.setImage(safeSymbol("line.3.horizontal", fallback: "line.horizontal.3",
                                       configuration: config), for: .normal)
        menuButton.tintColor = PosterPalette.ink
        menuButton.accessibilityLabel = CWL("菜单")
        bellButton.setImage(safeSymbol("bell", fallback: "bell.fill", configuration: config), for: .normal)
        bellButton.tintColor = PosterPalette.ink
        bellButton.isUserInteractionEnabled = false
        bellButton.accessibilityElementsHidden = true
        titleLabel.textColor = PosterPalette.ink
        titleLabel.font = .systemFont(ofSize: 18, weight: .bold)
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        titleLabel.adjustsFontSizeToFitWidth = true
        titleLabel.minimumScaleFactor = 0.7
        addSubview(menuButton)
        addSubview(titleLabel)
        addSubview(bellButton)
        let hairline = UIView()
        hairline.translatesAutoresizingMaskIntoConstraints = false
        hairline.backgroundColor = UIColor(red: 226 / 255, green: 229 / 255, blue: 234 / 255, alpha: 1)
        addSubview(hairline)
        NSLayoutConstraint.activate([
            hairline.leadingAnchor.constraint(equalTo: leadingAnchor),
            hairline.trailingAnchor.constraint(equalTo: trailingAnchor),
            hairline.bottomAnchor.constraint(equalTo: bottomAnchor),
            hairline.heightAnchor.constraint(equalToConstant: 0.5)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        let h = bounds.height
        menuButton.frame = CGRect(x: 8, y: (h - 44) / 2, width: 44, height: 44)
        bellButton.frame = CGRect(x: bounds.width - 8 - 44, y: (h - 44) / 2, width: 44, height: 44)
        let left = menuButton.frame.maxX + 6
        let right = bellButton.frame.minX - 6
        titleLabel.frame = CGRect(x: left, y: 0, width: max(0, right - left), height: h)
    }
}

/// 已投屏页复用的海报顶栏宿主（放进 homeStack，随 UIStackView 折叠）。
final class PosterLiveHeaderHost: UIView {
    let topBar = PosterTopBarView()

    override init(frame: CGRect) {
        super.init(frame: frame)
        topBar.translatesAutoresizingMaskIntoConstraints = false
        addSubview(topBar)
        NSLayoutConstraint.activate([
            topBar.leadingAnchor.constraint(equalTo: leadingAnchor),
            topBar.trailingAnchor.constraint(equalTo: trailingAnchor),
            topBar.topAnchor.constraint(equalTo: topAnchor),
            topBar.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])
        topBar.menuButton.accessibilityLabel = CWL("返回海报首页")
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override var intrinsicContentSize: CGSize {
        CGSize(width: UIView.noIntrinsicMetric, height: 52)
    }
}

enum PosterTileKind { case wifi, instrument }

/// 左上 46×46 状态角标：Wi-Fi / 仪表（带仪表盘 icon 与小字），仅灰/绿两色。
final class PosterTileView: UIView {
    let kind: PosterTileKind
    private let iconView = UIImageView()
    private let label = UILabel()
    private let dot = UIView()
    private let dotsStack = UIStackView()
    private var on = false
    private var connecting = false

    init(kind: PosterTileKind) {
        self.kind = kind
        super.init(frame: .zero)
        backgroundColor = UIColor(white: 1, alpha: 0.68)
        layer.cornerRadius = 12
        layer.cornerCurve = .continuous
        layer.borderWidth = 1
        layer.borderColor = UIColor(white: 1, alpha: 0.9).cgColor
        layer.shadowColor = UIColor.black.cgColor
        layer.shadowOpacity = 0.08
        layer.shadowRadius = 4.5
        layer.shadowOffset = CGSize(width: 0, height: 3)

        iconView.contentMode = .scaleAspectFit
        iconView.tintColor = UIColor(red: 35 / 255, green: 37 / 255, blue: 42 / 255, alpha: 1)
        let config = UIImage.SymbolConfiguration(pointSize: 15, weight: .semibold)
        if kind == .wifi {
            iconView.image = safeSymbol("wifi", fallback: "antenna.radiowaves.left.and.right", configuration: config)
        } else {
            iconView.image = safeSymbol("gauge", fallback: "speedometer", configuration: config)
        }
        addSubview(iconView)

        dot.layer.cornerRadius = 4
        dot.layer.borderWidth = 1.5
        dot.layer.borderColor = UIColor.white.cgColor
        addSubview(dot)

        if kind == .instrument {
            label.text = CWL("仪表")
            label.font = .systemFont(ofSize: 8.5, weight: .heavy)
            label.textColor = UIColor(red: 35 / 255, green: 37 / 255, blue: 42 / 255, alpha: 1)
            label.textAlignment = .center
            addSubview(label)
        } else {
            dotsStack.axis = .horizontal
            dotsStack.spacing = 2
            dotsStack.alignment = .center
            for _ in 0..<3 {
                let d = UIView()
                d.backgroundColor = UIColor(red: 162 / 255, green: 167 / 255, blue: 176 / 255, alpha: 1)
                d.layer.cornerRadius = 1.25
                d.translatesAutoresizingMaskIntoConstraints = false
                d.widthAnchor.constraint(equalToConstant: 2.5).isActive = true
                d.heightAnchor.constraint(equalToConstant: 2.5).isActive = true
                dotsStack.addArrangedSubview(d)
            }
            addSubview(dotsStack)
        }
        isAccessibilityElement = true
        apply()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func setState(on: Bool, connecting: Bool) {
        guard self.on != on || self.connecting != connecting else { return }
        self.on = on
        self.connecting = connecting
        apply()
    }

    private func apply() {
        let color = on ? PosterPalette.onDot : PosterPalette.offDot
        dot.backgroundColor = color
        // 连接中按已开启绿色脉冲（不引入第三色）。
        dot.layer.removeAnimation(forKey: "pulse")
        if on && connecting {
            let pulse = CABasicAnimation(keyPath: "opacity")
            pulse.fromValue = 1
            pulse.toValue = 0.35
            pulse.duration = 1.1
            pulse.autoreverses = true
            pulse.repeatCount = .infinity
            dot.layer.add(pulse, forKey: "pulse")
        }
        accessibilityLabel = kind == .wifi
            ? CWL("Wi-Fi") + "，" + (on ? CWL("已连接") : CWL("未连接"))
            : CWL("仪表") + "，" + (on ? (connecting ? CWL("连接中") : CWL("已连接")) : CWL("未连接"))
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width
        if kind == .wifi {
            iconView.frame = CGRect(x: (w - 15) / 2, y: 10, width: 15, height: 15)
            dotsStack.frame = CGRect(x: (w - 11.5) / 2, y: bounds.height - 12, width: 11.5, height: 2.5)
            dot.frame = CGRect(x: w - 12, y: 4, width: 8, height: 8)
        } else {
            iconView.frame = CGRect(x: (w - 15) / 2, y: 7, width: 15, height: 15)
            label.frame = CGRect(x: 2, y: bounds.height - 16, width: w - 4, height: 11)
            dot.frame = CGRect(x: w - 12, y: 4, width: 8, height: 8)
        }
    }
}

/// 右上投屏状态块：未投屏灰 + alpha .52 不可点；投屏后绿且可点（进入已投屏页）。
final class PosterDisplayStatusView: UIControl {
    private let iconView = UIImageView()
    private let dot = UIView()
    var onTap: (() -> Void)?

    override init(frame: CGRect) {
        super.init(frame: frame)
        layer.cornerRadius = 12
        layer.cornerCurve = .continuous
        layer.borderWidth = 1
        iconView.image = safeSymbol("airplayvideo", fallback: "tv",
                                    configuration: UIImage.SymbolConfiguration(pointSize: 19, weight: .semibold))
        iconView.tintColor = .white
        iconView.contentMode = .scaleAspectFit
        iconView.isUserInteractionEnabled = false
        addSubview(iconView)
        dot.layer.cornerRadius = 4
        dot.layer.borderWidth = 1.5
        dot.layer.borderColor = UIColor.white.cgColor
        dot.isUserInteractionEnabled = false
        addSubview(dot)
        addAction(UIAction { [weak self] _ in self?.onTap?() }, for: .touchUpInside)
        isAccessibilityElement = true
        accessibilityTraits = .button
        setOn(false)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func setOn(_ displayedVideo: Bool) {
        if displayedVideo {
            backgroundColor = PosterPalette.onDot
            layer.borderColor = UIColor(white: 1, alpha: 0.5).cgColor
            layer.shadowColor = PosterPalette.onDot.cgColor
            layer.shadowOpacity = 0.4
            layer.shadowRadius = 7
            layer.shadowOffset = CGSize(width: 0, height: 4)
            dot.backgroundColor = PosterPalette.onDot
            alpha = 1
            isUserInteractionEnabled = true
            accessibilityLabel = CWL("正在投屏，点击查看投屏页面")
            accessibilityTraits = .button
        } else {
            backgroundColor = UIColor(red: 92 / 255, green: 96 / 255, blue: 104 / 255, alpha: 0.72)
            layer.borderColor = UIColor(white: 1, alpha: 0.22).cgColor
            layer.shadowOpacity = 0
            dot.backgroundColor = PosterPalette.offDot
            alpha = 0.52
            isUserInteractionEnabled = false
            accessibilityLabel = CWL("投屏未启动")
            accessibilityTraits = [.button, .notEnabled]
        }
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width, h = bounds.height
        iconView.frame = CGRect(x: (w - 21) / 2, y: (h - 21) / 2, width: 21, height: 21)
        dot.frame = CGRect(x: w - 12, y: 4, width: 8, height: 8)
    }
}

/// 右侧竖栏圆形按钮：换车型（三 + 角标）/ 诊断 / 分享。
final class PosterRailButton: UIControl {
    enum Kind { case vehicle, diagnostics, share }
    let kind: Kind
    private let circle = UIView()
    private let iconView = UIImageView()
    private let plusBadge = UIView()
    private let plusLabel = UILabel()
    private let titleLabel = UILabel()

    init(kind: Kind) {
        self.kind = kind
        super.init(frame: .zero)
        circle.isUserInteractionEnabled = false
        circle.layer.cornerRadius = 20
        circle.layer.shadowColor = UIColor.black.cgColor
        circle.layer.shadowOpacity = 0.13
        circle.layer.shadowRadius = 4.5
        circle.layer.shadowOffset = CGSize(width: 0, height: 3)
        addSubview(circle)

        switch kind {
        case .vehicle:
            circle.backgroundColor = PosterPalette.railCircle
            iconView.image = safeSymbol("car.2", fallback: "car",
                                        configuration: UIImage.SymbolConfiguration(pointSize: 15, weight: .semibold))
            iconView.tintColor = UIColor(red: 36 / 255, green: 38 / 255, blue: 43 / 255, alpha: 1)
            iconView.contentMode = .scaleAspectFit
            circle.addSubview(iconView)
            plusBadge.backgroundColor = PosterPalette.warnCircle
            plusBadge.layer.cornerRadius = 8.5
            plusBadge.layer.borderWidth = 2
            plusBadge.layer.borderColor = UIColor(red: 233 / 255, green: 236 / 255, blue: 241 / 255, alpha: 1).cgColor
            plusLabel.text = "+"
            plusLabel.font = .systemFont(ofSize: 12, weight: .bold)
            plusLabel.textColor = .white
            plusLabel.textAlignment = .center
            plusBadge.addSubview(plusLabel)
            addSubview(plusBadge)
            titleLabel.text = CWL("换车型")
        case .diagnostics:
            circle.backgroundColor = PosterPalette.railDarkCircle
            iconView.image = safeSymbol("waveform.path.ecg", fallback: "heart.text.square",
                                        configuration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold))
            iconView.tintColor = .white
            iconView.contentMode = .scaleAspectFit
            circle.addSubview(iconView)
            titleLabel.text = CWL("诊断")
        case .share:
            circle.backgroundColor = PosterPalette.railDarkCircle
            iconView.image = safeSymbol("square.and.arrow.up", fallback: "arrow.up.doc",
                                        configuration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold))
            iconView.tintColor = .white
            iconView.contentMode = .scaleAspectFit
            circle.addSubview(iconView)
            titleLabel.text = CWL("分享")
        }
        titleLabel.font = .systemFont(ofSize: 10, weight: .bold)
        titleLabel.textColor = PosterPalette.railInk
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 1
        addSubview(titleLabel)
        isAccessibilityElement = true
        accessibilityLabel = titleLabel.text
        accessibilityTraits = .button
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.65 : 1 }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width
        circle.frame = CGRect(x: (w - 40) / 2, y: 0, width: 40, height: 40)
        iconView.frame = circle.bounds.insetBy(dx: 10, dy: 10)
        if kind == .vehicle {
            plusBadge.frame = CGRect(x: circle.frame.maxX - 14, y: circle.frame.maxY - 14, width: 17, height: 17)
            plusLabel.frame = plusBadge.bounds
        }
        titleLabel.frame = CGRect(x: (w - 56) / 2, y: 43, width: 56, height: 12)
    }
}

/// 海报区底部通栏浅灰启动卡（68pt），已移除「车辆与连接」。
final class PosterLaunchButton: UIControl {
    private let iconView = UIImageView()
    private let titleLabel = UILabel()
    private let spinner = UIActivityIndicatorView(style: .medium)
    private let stack = UIStackView()
    private var busy = false
    private var normalTitle = CWL("启动 CarPlay")

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = PosterPalette.actionBackground
        layer.cornerRadius = 18
        layer.cornerCurve = .continuous

        iconView.image = safeSymbol("airplayvideo", fallback: "tv",
                                    configuration: UIImage.SymbolConfiguration(pointSize: 20, weight: .bold))
        iconView.tintColor = PosterPalette.actionIcon
        iconView.contentMode = .scaleAspectFit
        iconView.translatesAutoresizingMaskIntoConstraints = false
        iconView.widthAnchor.constraint(equalToConstant: 24).isActive = true
        iconView.heightAnchor.constraint(equalToConstant: 24).isActive = true

        titleLabel.text = CWL("启动 CarPlay")
        titleLabel.font = .systemFont(ofSize: 15, weight: .bold)
        titleLabel.textColor = PosterPalette.ink
        titleLabel.numberOfLines = 1
        titleLabel.adjustsFontSizeToFitWidth = true
        titleLabel.minimumScaleFactor = 0.7

        spinner.color = PosterPalette.actionIcon
        spinner.hidesWhenStopped = true
        spinner.isHidden = true

        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 9
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.addArrangedSubview(spinner)
        stack.addArrangedSubview(iconView)
        stack.addArrangedSubview(titleLabel)
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.centerXAnchor.constraint(equalTo: centerXAnchor),
            stack.centerYAnchor.constraint(equalTo: centerYAnchor),
            stack.leadingAnchor.constraint(greaterThanOrEqualTo: leadingAnchor, constant: 12),
            stack.trailingAnchor.constraint(lessThanOrEqualTo: trailingAnchor, constant: -12)
        ])
        isAccessibilityElement = true
        accessibilityLabel = titleLabel.text
        accessibilityTraits = .button
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override var isHighlighted: Bool {
        didSet { guard !busy else { return }; alpha = isHighlighted ? 0.78 : 1 }
    }

    override var isEnabled: Bool {
        didSet { alpha = isEnabled ? 1 : 0.6 }
    }

    func setTitle(_ title: String) {
        normalTitle = title
        guard !busy else { return }
        titleLabel.text = title
        accessibilityLabel = title
    }

    func setBusy(_ value: Bool) {
        guard busy != value else { return }
        busy = value
        isEnabled = !value
        if value {
            iconView.isHidden = true
            spinner.isHidden = false
            spinner.startAnimating()
            titleLabel.text = CWL("正在校验…")
            accessibilityLabel = CWL("正在校验 Wi-Fi 与仪表连接")
        } else {
            spinner.stopAnimating()
            spinner.isHidden = true
            iconView.isHidden = false
            titleLabel.text = normalTitle
            accessibilityLabel = normalTitle
        }
    }
}

/// 深色信息条：当前车辆 / 品牌标签 / 显示与启动设置 + 状态文案 + 进度条。
final class PosterCaptionView: UIView {
    let moreButton = UIButton(type: .system)
    private let captionTitle = UILabel()
    private let tagContainer = UIView()
    private let tagLabel = UILabel()
    private let bodyLabel = UILabel()
    private let progressTrack = UIView()
    private let progressFill = UIView()
    private var progress: CGFloat = 0

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = PosterPalette.captionBackground

        captionTitle.text = CWL("当前车辆")
        captionTitle.font = .systemFont(ofSize: 14, weight: .bold)
        captionTitle.textColor = .white
        addSubview(captionTitle)

        tagContainer.backgroundColor = PosterPalette.captionTag
        tagContainer.layer.cornerRadius = 4
        tagContainer.isUserInteractionEnabled = false
        tagLabel.font = .systemFont(ofSize: 10.5, weight: .semibold)
        tagLabel.textColor = UIColor(red: 230 / 255, green: 230 / 255, blue: 230 / 255, alpha: 1)
        tagLabel.lineBreakMode = .byTruncatingTail
        tagLabel.translatesAutoresizingMaskIntoConstraints = false
        tagContainer.addSubview(tagLabel)
        addSubview(tagContainer)

        moreButton.setTitle(CWL("显示与启动设置 ›"), for: .normal)
        moreButton.setTitleColor(PosterPalette.captionLink, for: .normal)
        moreButton.titleLabel?.font = .systemFont(ofSize: 11, weight: .semibold)
        moreButton.accessibilityLabel = CWL("显示与启动设置")
        addSubview(moreButton)

        bodyLabel.font = .systemFont(ofSize: 11.5, weight: .medium)
        bodyLabel.textColor = PosterPalette.captionSecondary
        bodyLabel.numberOfLines = 2
        bodyLabel.lineBreakMode = .byTruncatingTail
        addSubview(bodyLabel)

        progressTrack.backgroundColor = UIColor(white: 1, alpha: 0.2)
        progressTrack.layer.cornerRadius = 1.5
        progressTrack.isUserInteractionEnabled = false
        addSubview(progressTrack)
        progressFill.backgroundColor = UIColor(red: 242 / 255, green: 242 / 255, blue: 242 / 255, alpha: 1)
        progressFill.layer.cornerRadius = 1.5
        progressTrack.addSubview(progressFill)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func update(tag: String, primary: String, secondary: String, progress: CGFloat) {
        tagLabel.text = tag
        tagContainer.isHidden = tag.isEmpty
        let paragraph = NSMutableParagraphStyle()
        paragraph.lineSpacing = 2
        paragraph.lineBreakMode = .byTruncatingTail
        bodyLabel.attributedText = NSAttributedString(
            string: primary + "\n" + secondary,
            attributes: [
                .font: UIFont.systemFont(ofSize: 11.5, weight: .medium),
                .foregroundColor: PosterPalette.captionSecondary,
                .paragraphStyle: paragraph
            ]
        )
        self.progress = max(0, min(1, progress))
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width
        captionTitle.sizeToFit()
        captionTitle.frame = CGRect(x: 18, y: 11, width: captionTitle.bounds.width, height: 18)
        if tagContainer.isHidden {
            tagContainer.frame = .zero
        } else {
            let tagSize = ((tagLabel.text ?? "") as NSString).size(withAttributes: [.font: tagLabel.font as Any])
            let tagWidth = min(120, ceil(tagSize.width) + 14)
            tagContainer.frame = CGRect(x: captionTitle.frame.maxX + 8, y: 12, width: tagWidth, height: 17)
            tagLabel.frame = CGRect(x: 7, y: 1, width: tagWidth - 14, height: 15)
        }
        moreButton.sizeToFit()
        let moreWidth = min(moreButton.bounds.width, w * 0.42)
        moreButton.frame = CGRect(x: w - 18 - moreWidth, y: 10, width: moreWidth, height: 20)
        bodyLabel.frame = CGRect(x: 18, y: 35, width: w - 36, height: 42)
        progressTrack.frame = CGRect(x: 18, y: 88, width: w - 36, height: 3)
        progressFill.frame = CGRect(x: 0, y: 0, width: (w - 36) * progress, height: 3)
    }
}

/// 车辆海报区：灰阶渐变 + 红蓝光带扫动 + 地面速度线 + 车辆 ±3pt 浮动；默认 SYM logo 静态居中。
final class PosterHeroView: UIView {
    var onDisplayedTap: (() -> Void)?
    var onChangeVehicle: (() -> Void)?
    var onDiagnostics: (() -> Void)?
    var onShare: (() -> Void)?
    var onLaunch: (() -> Void)?

    private let baseGradient = CAGradientLayer()
    private let redGlow = CAGradientLayer()
    private let blueGlow = CAGradientLayer()
    private let groundContainer = UIView()
    private let groundMask = CAGradientLayer()
    private let groundStripes = CAShapeLayer()
    private let speedContainer = UIView()
    private let speedLine = CAGradientLayer()
    private let bikeImageView = UIImageView()
    private let wifiTile = PosterTileView(kind: .wifi)
    private let instrumentTile = PosterTileView(kind: .instrument)
    private let displayStatusView = PosterDisplayStatusView()
    private let railButtons: [PosterRailButton] = [PosterRailButton(kind: .vehicle),
                                                   PosterRailButton(kind: .diagnostics),
                                                   PosterRailButton(kind: .share)]
    private let launchButton = PosterLaunchButton()

    private var realHero: UIImage?
    private var stillHero: UIImage?
    private var displayedVideo = false
    private var logoMode = true
    private var motionEnabled = false
    private var logoImage: UIImage? = UIImage(named: "brand_sym.png")

    override init(frame: CGRect) {
        super.init(frame: frame)
        clipsToBounds = true
        backgroundColor = PosterPalette.heroTop

        baseGradient.colors = [PosterPalette.heroTop.cgColor, PosterPalette.heroBottom.cgColor]
        baseGradient.startPoint = CGPoint(x: 0.5, y: 0)
        baseGradient.endPoint = CGPoint(x: 0.5, y: 1)
        layer.addSublayer(baseGradient)

        redGlow.type = .radial
        redGlow.colors = [UIColor(red: 222 / 255, green: 62 / 255, blue: 82 / 255, alpha: 0.30).cgColor,
                          UIColor.clear.cgColor]
        redGlow.locations = [0, 0.9]
        redGlow.startPoint = CGPoint(x: 0.5, y: 0.5)
        redGlow.endPoint = CGPoint(x: 1.0, y: 0.5)
        layer.addSublayer(redGlow)

        blueGlow.type = .radial
        blueGlow.colors = [UIColor(red: 42 / 255, green: 116 / 255, blue: 236 / 255, alpha: 0.26).cgColor,
                           UIColor.clear.cgColor]
        blueGlow.locations = [0, 0.9]
        blueGlow.startPoint = CGPoint(x: 0.5, y: 0.5)
        blueGlow.endPoint = CGPoint(x: 1.0, y: 0.5)
        layer.addSublayer(blueGlow)

        groundContainer.isUserInteractionEnabled = false
        groundMask.colors = [UIColor.clear.cgColor, UIColor.black.cgColor]
        groundMask.startPoint = CGPoint(x: 0.5, y: 0)
        groundMask.endPoint = CGPoint(x: 0.5, y: 1)
        groundContainer.layer.mask = groundMask
        groundStripes.strokeColor = UIColor(red: 120 / 255, green: 130 / 255, blue: 148 / 255, alpha: 0.16).cgColor
        groundStripes.lineWidth = 2
        groundStripes.fillColor = nil
        groundContainer.layer.addSublayer(groundStripes)
        addSubview(groundContainer)

        speedContainer.isUserInteractionEnabled = false
        speedLine.colors = [UIColor.clear.cgColor,
                            UIColor(red: 230 / 255, green: 60 / 255, blue: 80 / 255, alpha: 0.7).cgColor,
                            UIColor(white: 1, alpha: 0.95).cgColor,
                            UIColor(red: 45 / 255, green: 125 / 255, blue: 235 / 255, alpha: 0.7).cgColor,
                            UIColor.clear.cgColor]
        speedLine.locations = [0, 0.22, 0.5, 0.78, 1]
        speedLine.startPoint = CGPoint(x: 0, y: 0.5)
        speedLine.endPoint = CGPoint(x: 1, y: 0.5)
        speedContainer.layer.addSublayer(speedLine)
        speedContainer.transform = CGAffineTransform(rotationAngle: -2 * .pi / 180)
        addSubview(speedContainer)

        bikeImageView.contentMode = .scaleAspectFit
        bikeImageView.isUserInteractionEnabled = false
        bikeImageView.layer.shadowColor = UIColor(red: 20 / 255, green: 28 / 255, blue: 45 / 255, alpha: 1).cgColor
        bikeImageView.layer.shadowOpacity = 0.16
        bikeImageView.layer.shadowRadius = 18
        bikeImageView.layer.shadowOffset = CGSize(width: 0, height: 18)
        addSubview(bikeImageView)

        wifiTile.isUserInteractionEnabled = false
        instrumentTile.isUserInteractionEnabled = false
        addSubview(wifiTile)
        addSubview(instrumentTile)

        displayStatusView.onTap = { [weak self] in self?.onDisplayedTap?() }
        addSubview(displayStatusView)

        for button in railButtons {
            switch button.kind {
            case .vehicle: button.addAction(UIAction { [weak self] _ in self?.onChangeVehicle?() }, for: .touchUpInside)
            case .diagnostics: button.addAction(UIAction { [weak self] _ in self?.onDiagnostics?() }, for: .touchUpInside)
            case .share: button.addAction(UIAction { [weak self] _ in self?.onShare?() }, for: .touchUpInside)
            }
            addSubview(button)
        }

        launchButton.addAction(UIAction { [weak self] _ in self?.onLaunch?() }, for: .touchUpInside)
        addSubview(launchButton)

        NotificationCenter.default.addObserver(self, selector: #selector(accessibilitySettingsChanged),
                                               name: UIAccessibility.reduceMotionStatusDidChangeNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(accessibilitySettingsChanged),
                                               name: .NSProcessInfoPowerStateDidChange, object: nil)
        applyImage()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    deinit {
        NotificationCenter.default.removeObserver(self)
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        updateMotion()
    }

    @objc private func accessibilitySettingsChanged() {
        updateMotion()
    }

    func apply(realHero: UIImage?, stillHero: UIImage?, displayedVideo: Bool) {
        let imageChanged = self.realHero !== realHero || self.stillHero !== stillHero
        self.realHero = realHero
        self.stillHero = stillHero
        self.displayedVideo = displayedVideo
        if imageChanged { applyImage() }
        applyTileState()
        displayStatusView.setOn(displayedVideo)
        updateMotion()
    }

    func setLaunchTitle(_ title: String) {
        launchButton.setTitle(title)
    }

    func setTileState(wifiOn: Bool, wifiConnecting: Bool, instrumentOn: Bool, instrumentConnecting: Bool) {
        wifiTile.setState(on: wifiOn, connecting: wifiConnecting)
        instrumentTile.setState(on: instrumentOn, connecting: instrumentConnecting)
        tileState = (wifiOn, wifiConnecting, instrumentOn, instrumentConnecting)
    }

    private var tileState: (wifiOn: Bool, wifiConnecting: Bool, instrumentOn: Bool, instrumentConnecting: Bool) = (false, false, false, false)

    private func applyTileState() {
        wifiTile.setState(on: tileState.wifiOn, connecting: tileState.wifiConnecting)
        instrumentTile.setState(on: tileState.instrumentOn, connecting: tileState.instrumentConnecting)
    }

    func setLaunchBusy(_ busy: Bool) {
        launchButton.setBusy(busy)
    }

    private func applyImage() {
        if let real = realHero {
            bikeImageView.image = real
            logoMode = false
        } else if let still = stillHero {
            bikeImageView.image = still
            logoMode = false
        } else {
            bikeImageView.image = logoImage
            logoMode = true
        }
        bikeImageView.layer.shadowOpacity = logoMode ? 0.14 : 0.16
        setNeedsLayout()
    }

    private var hasRealHero: Bool { realHero != nil }

    /// 仅真实车型图（官方车型库且加载成功）开启动效；默认 logo / 相册图 / Reduce Motion / 低电量 / 投屏中均静态。
    private func updateMotion() {
        let shouldAnimate = hasRealHero && !displayedVideo
            && !UIAccessibility.isReduceMotionEnabled
            && !ProcessInfo.processInfo.isLowPowerModeEnabled
            && window != nil
        guard shouldAnimate != motionEnabled else { return }
        motionEnabled = shouldAnimate
        if shouldAnimate { startMotion() } else { stopMotion() }
    }

    private func startMotion() {
        let sweep = CABasicAnimation(keyPath: "transform.translation.x")
        sweep.fromValue = -22
        sweep.toValue = 22
        sweep.duration = 2.6
        sweep.autoreverses = true
        sweep.repeatCount = .infinity
        sweep.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
        speedLine.add(sweep, forKey: "poster.sweep")

        let flow = CABasicAnimation(keyPath: "transform.translation.x")
        flow.fromValue = 0
        flow.toValue = 64
        flow.duration = 1.1
        flow.repeatCount = .infinity
        flow.timingFunction = CAMediaTimingFunction(name: .linear)
        groundStripes.add(flow, forKey: "poster.flow")

        let float = CABasicAnimation(keyPath: "transform.translation.y")
        float.fromValue = 0
        float.toValue = -3
        float.duration = 1.7
        float.autoreverses = true
        float.repeatCount = .infinity
        float.timingFunction = CAMediaTimingFunction(name: .easeInEaseOut)
        bikeImageView.layer.add(float, forKey: "poster.float")
    }

    private func stopMotion() {
        speedLine.removeAnimation(forKey: "poster.sweep")
        groundStripes.removeAnimation(forKey: "poster.flow")
        bikeImageView.layer.removeAnimation(forKey: "poster.float")
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width, h = bounds.height
        guard w > 0, h > 0 else { return }
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        baseGradient.frame = bounds
        redGlow.frame = CGRect(x: w * 0.5 - w * 0.72, y: h * 0.78 - h * 0.30,
                               width: w * 1.44, height: h * 0.60)
        blueGlow.frame = CGRect(x: w * 0.80 - w * 0.62, y: h * 0.74 - h * 0.28,
                                width: w * 1.24, height: h * 0.56)

        groundContainer.frame = CGRect(x: -30, y: h - h * 0.405, width: w + 60, height: h * 0.105)
        groundMask.frame = groundContainer.bounds
        groundStripes.frame = CGRect(x: -64, y: 0, width: groundContainer.bounds.width + 128,
                                     height: groundContainer.bounds.height)
        if groundStripes.path == nil || groundStripes.bounds.size != groundStripes.frame.size {
            let path = UIBezierPath()
            var x: CGFloat = 0
            while x <= groundStripes.bounds.width { path.move(to: CGPoint(x: x, y: 0)); path.addLine(to: CGPoint(x: x, y: groundStripes.bounds.height)); x += 64 }
            groundStripes.path = path.cgPath
        }

        speedContainer.frame = CGRect(x: -40, y: h - h * 0.329 - 2, width: w + 80, height: 4)
        speedLine.frame = speedContainer.bounds

        if let image = bikeImageView.image {
            if logoMode {
                let maxW: CGFloat = 138
                let ratio = image.size.width > 0 ? image.size.height / image.size.width : 0.352
                let lw = min(maxW, w - 40)
                let lh = min(lw * ratio, h * 0.5)
                bikeImageView.frame = CGRect(x: (w - lw) / 2, y: (h - lh) / 2, width: lw, height: lh)
            } else {
                let ratio = image.size.width > 0 ? image.size.height / image.size.width : 0.61
                var fw = min(w * 1.27, 540)
                var fh = fw * ratio
                let maxH = h * 0.80
                if fh > maxH { fh = maxH; fw = fh / max(0.01, ratio) }
                let bottom = h * 0.246
                bikeImageView.frame = CGRect(x: (w - fw) / 2, y: max(4, h - bottom - fh), width: fw, height: fh)
            }
        } else {
            bikeImageView.frame = .zero
        }

        wifiTile.frame = CGRect(x: 14, y: 10, width: 46, height: 46)
        instrumentTile.frame = CGRect(x: 14, y: 64, width: 46, height: 46)
        displayStatusView.frame = CGRect(x: w - 14 - 46, y: 10, width: 46, height: 46)

        let railW: CGFloat = 56, railH: CGFloat = 57, railGap: CGFloat = 14
        var y = h - max(120, h * 0.255) - railH
        for button in railButtons.reversed() {
            button.frame = CGRect(x: w - 10 - railW, y: y, width: railW, height: railH)
            y -= railH + railGap
        }

        launchButton.frame = CGRect(x: 18, y: h - 14 - 68, width: max(0, w - 36), height: 68)
        CATransaction.commit()
    }
}

/// 车辆海报首页（顶栏 52 + 海报区 + 深色信息条 109；底部悬浮 3 Tab 由宿主提供）。
final class PosterHomeView: UIView {
    struct State {
        var title: String = ""
        var wifiOn = false
        var wifiConnecting = false
        var instrumentOn = false
        var instrumentConnecting = false
        var displayedVideo = false
        var realHero: UIImage?
        var stillHero: UIImage?
        var brandTag: String = ""
        var captionPrimary: String = ""
        var captionSecondary: String = ""
        var progress: CGFloat = 0
        var launchBusy = false
        var launchTitle: String = ""
    }

    var onMenu: (() -> Void)?
    var onDisplayedTap: (() -> Void)?
    var onChangeVehicle: (() -> Void)?
    var onDiagnostics: (() -> Void)?
    var onShare: (() -> Void)?
    var onLaunch: (() -> Void)?
    var onDisplaySettings: (() -> Void)?

    private let topBar = PosterTopBarView()
    private let heroView = PosterHeroView()
    private let captionView = PosterCaptionView()
    private let bottomSpaceView = UIView()

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = PosterPalette.heroBottom
        addSubview(topBar)
        addSubview(heroView)
        addSubview(captionView)
        bottomSpaceView.backgroundColor = UIColor(red: 27 / 255, green: 28 / 255, blue: 31 / 255, alpha: 1)
        addSubview(bottomSpaceView)
        topBar.menuButton.addAction(UIAction { [weak self] _ in self?.onMenu?() }, for: .touchUpInside)
        topBar.menuButton.accessibilityLabel = CWL("打开设置")
        heroView.onDisplayedTap = { [weak self] in self?.onDisplayedTap?() }
        heroView.onChangeVehicle = { [weak self] in self?.onChangeVehicle?() }
        heroView.onDiagnostics = { [weak self] in self?.onDiagnostics?() }
        heroView.onShare = { [weak self] in self?.onShare?() }
        heroView.onLaunch = { [weak self] in self?.onLaunch?() }
        captionView.moreButton.addAction(UIAction { [weak self] _ in self?.onDisplaySettings?() }, for: .touchUpInside)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func update(_ state: State) {
        topBar.titleLabel.text = state.title
        heroView.setTileState(wifiOn: state.wifiOn, wifiConnecting: state.wifiConnecting,
                              instrumentOn: state.instrumentOn, instrumentConnecting: state.instrumentConnecting)
        heroView.apply(realHero: state.realHero, stillHero: state.stillHero, displayedVideo: state.displayedVideo)
        heroView.setLaunchBusy(state.launchBusy)
        if !state.launchTitle.isEmpty { heroView.setLaunchTitle(state.launchTitle) }
        captionView.update(tag: state.brandTag, primary: state.captionPrimary,
                           secondary: state.captionSecondary, progress: state.progress)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width, h = bounds.height
        guard w > 0, h > 0 else { return }
        let topBarHeight: CGFloat = 52
        let captionHeight: CGFloat = 109
        // 参考图底部为悬浮 3 Tab 预留的深色区域（含底部安全区）。
        let tabSpace = safeAreaInsets.bottom + 64
        topBar.frame = CGRect(x: 0, y: 0, width: w, height: topBarHeight)
        let captionBottom = max(topBarHeight + captionHeight, h - tabSpace)
        captionView.frame = CGRect(x: 0, y: captionBottom - captionHeight, width: w, height: captionHeight)
        bottomSpaceView.frame = CGRect(x: 0, y: captionBottom, width: w, height: max(0, h - captionBottom))
        heroView.frame = CGRect(x: 0, y: topBarHeight, width: w, height: max(0, captionView.frame.minY - topBarHeight))
    }
}

// MARK: - Theme preview (real state, lightweight shared skin)

struct HomeThemePreviewData {
    let greeting: String
    let vehicleEyebrow: String
    let vehicleBrand: String
    let vehicleModel: String
    let wifiText: String
    let instrumentText: String
    let playbackText: String
    let fpsText: String
    let heroImage: UIImage?
    let brandTag: String
    let title: String
    let captionPrimary: String
    let captionSecondary: String
    let wifiOn: Bool
    let instrumentOn: Bool
    let displayedVideo: Bool
    /// 真实页面实例缩放预览所需数据（与 Android 主题弹窗口径一致）
    let posterState: PosterHomeViewV2.State
    let classicSnapshot: UIImage?
}

/// 两套主题的轻量实时缩略预览（与真实首页共用同一批状态数据，非静态假图）。
final class ThemeMiniPreviewView: UIView {
    let theme: HomeTheme
    var data: HomeThemePreviewData {
        didSet { setNeedsDisplay() }
    }

    init(theme: HomeTheme, data: HomeThemePreviewData) {
        self.theme = theme
        self.data = data
        super.init(frame: .zero)
        backgroundColor = .clear
        isOpaque = true
        contentMode = .redraw
        layer.cornerRadius = 10
        layer.cornerCurve = .continuous
        layer.masksToBounds = true
        isUserInteractionEnabled = false
        isAccessibilityElement = false
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func draw(_ rect: CGRect) {
        guard let ctx = UIGraphicsGetCurrentContext(), bounds.width > 1 else { return }
        ctx.saveGState()
        ctx.clip(to: bounds)
        let scale = bounds.width / 393
        ctx.scaleBy(x: scale, y: scale)
        switch theme {
        case .classic: drawClassic(ctx, height: bounds.height / scale)
        case .poster: drawPoster(ctx, height: bounds.height / scale)
        }
        ctx.restoreGState()
    }

    private func fillGradient(_ ctx: CGContext, rect: CGRect, colors: [UIColor], start: CGPoint, end: CGPoint) {
        guard let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                        colors: colors.map(\.cgColor) as CFArray, locations: nil) else { return }
        ctx.saveGState()
        ctx.clip(to: rect)
        ctx.drawLinearGradient(gradient, start: start, end: end, options: [])
        ctx.restoreGState()
    }

    private func drawText(_ text: String, in rect: CGRect, size: CGFloat, weight: UIFont.Weight,
                          color: UIColor, alignment: NSTextAlignment = .left, lines: Int = 1) {
        let style = NSMutableParagraphStyle()
        style.alignment = alignment
        style.lineBreakMode = lines > 1 ? .byTruncatingTail : .byTruncatingTail
        let attrs: [NSAttributedString.Key: Any] = [
            .font: UIFont.systemFont(ofSize: size, weight: weight),
            .foregroundColor: color,
            .paragraphStyle: style
        ]
        (text as NSString).draw(in: rect, withAttributes: attrs)
    }

    private func drawImage(_ image: UIImage?, in rect: CGRect) {
        guard let image else { return }
        let ratio = image.size.width > 0 ? image.size.height / image.size.width : 1
        var size = CGSize(width: rect.width, height: rect.width * ratio)
        if size.height > rect.height {
            size.height = rect.height
            size.width = rect.height / max(0.01, ratio)
        }
        let target = CGRect(x: rect.midX - size.width / 2, y: rect.maxY - size.height,
                            width: size.width, height: size.height)
        image.draw(in: target)
    }

    private func drawClassic(_ ctx: CGContext, height: CGFloat) {
        let ink = UIColor(red: 250 / 255, green: 250 / 255, blue: 250 / 255, alpha: 1)
        let muted = UIColor(red: 189 / 255, green: 189 / 255, blue: 189 / 255, alpha: 1)
        fillGradient(ctx, rect: CGRect(x: 0, y: 0, width: 393, height: height),
                     colors: [UIColor(red: 14 / 255, green: 19 / 255, blue: 32 / 255, alpha: 1),
                              UIColor(red: 5 / 255, green: 6 / 255, blue: 11 / 255, alpha: 1)],
                     start: .zero, end: CGPoint(x: 0, y: height))

        drawText("CarWithin.", in: CGRect(x: 14, y: 22, width: 200, height: 26), size: 20, weight: .heavy, color: ink)
        drawText(data.greeting, in: CGRect(x: 14, y: 54, width: 365, height: 34), size: 27, weight: .heavy,
                 color: UIColor(red: 212 / 255, green: 227 / 255, blue: 255 / 255, alpha: 1))

        let card = UIBezierPath(roundedRect: CGRect(x: 14, y: 100, width: 365, height: 252), cornerRadius: 22)
        UIColor(red: 37 / 255, green: 42 / 255, blue: 52 / 255, alpha: 0.95).setFill()
        card.fill()
        UIColor(red: 148 / 255, green: 179 / 255, blue: 255 / 255, alpha: 0.22).setStroke()
        card.lineWidth = 1
        card.stroke()

        drawText(data.vehicleEyebrow, in: CGRect(x: 28, y: 114, width: 240, height: 14), size: 9.5, weight: .medium, color: muted)
        drawText(data.fpsText, in: CGRect(x: 300, y: 112, width: 64, height: 16), size: 9.5, weight: .bold,
                 color: ink, alignment: .right)
        let model = [data.vehicleBrand, data.vehicleModel].filter { !$0.isEmpty }.joined(separator: " ")
        drawText(model, in: CGRect(x: 28, y: 132, width: 230, height: 28), size: 21, weight: .heavy, color: ink)
        drawText(data.wifiText, in: CGRect(x: 28, y: 176, width: 200, height: 15), size: 10.5, weight: .semibold, color: muted)
        drawText(data.instrumentText, in: CGRect(x: 28, y: 198, width: 200, height: 15), size: 10.5, weight: .semibold, color: muted)
        drawText(data.playbackText, in: CGRect(x: 28, y: 220, width: 200, height: 15), size: 10.5, weight: .semibold, color: muted)
        drawText(CWL("显示设置 · 启动与后台"), in: CGRect(x: 28, y: 254, width: 240, height: 16), size: 10.5, weight: .semibold, color: muted)
        drawImage(data.heroImage, in: CGRect(x: 236, y: 164, width: 132, height: 104))

        let button = UIBezierPath(roundedRect: CGRect(x: 14, y: 366, width: 365, height: 54), cornerRadius: 27)
        UIColor(red: 158 / 255, green: 192 / 255, blue: 255 / 255, alpha: 1).setFill()
        button.fill()
        drawText("▶  " + CWL("启动 CarPlay"), in: CGRect(x: 14, y: 382, width: 365, height: 22), size: 15, weight: .heavy,
                 color: UIColor(red: 14 / 255, green: 28 / 255, blue: 63 / 255, alpha: 1), alignment: .center)

        let lower = UIBezierPath(roundedRect: CGRect(x: 14, y: 434, width: 365, height: 66), cornerRadius: 18)
        UIColor(red: 37 / 255, green: 42 / 255, blue: 52 / 255, alpha: 0.92).setFill()
        lower.fill()
        drawText(CWL("显示设置 · 启动与后台"), in: CGRect(x: 28, y: 456, width: 300, height: 18), size: 12, weight: .bold, color: muted)
        drawTabBar(ctx, y: height - 72)
    }

    private func drawPoster(_ ctx: CGContext, height: CGFloat) {
        fillGradient(ctx, rect: CGRect(x: 0, y: 0, width: 393, height: height),
                     colors: [UIColor(red: 245 / 255, green: 246 / 255, blue: 248 / 255, alpha: 1),
                              UIColor(red: 228 / 255, green: 231 / 255, blue: 236 / 255, alpha: 1)],
                     start: .zero, end: CGPoint(x: 0, y: height))

        // 顶栏
        PosterPalette.topBar.setFill()
        UIBezierPath(rect: CGRect(x: 0, y: 0, width: 393, height: 44)).fill()
        drawText(data.title, in: CGRect(x: 54, y: 13, width: 285, height: 20), size: 13, weight: .bold,
                 color: PosterPalette.ink, alignment: .center)

        // 海报光晕
        let heroRect = CGRect(x: 0, y: 44, width: 393, height: 482)
        ctx.saveGState()
        ctx.clip(to: heroRect)
        for (center, radius, color) in [
            (CGPoint(x: 196, y: 430), CGFloat(240), UIColor(red: 222 / 255, green: 62 / 255, blue: 82 / 255, alpha: 0.26)),
            (CGPoint(x: 310, y: 406), CGFloat(180), UIColor(red: 42 / 255, green: 116 / 255, blue: 236 / 255, alpha: 0.22))
        ] {
            if let gradient = CGGradient(colorsSpace: CGColorSpaceCreateDeviceRGB(),
                                         colors: [color.cgColor, color.withAlphaComponent(0).cgColor] as CFArray,
                                         locations: [0, 1]) {
                ctx.drawRadialGradient(gradient, startCenter: center, startRadius: 0, endCenter: center,
                                       endRadius: radius, options: [])
            }
        }
        ctx.restoreGState()

        drawImage(data.heroImage, in: CGRect(x: 46, y: 276, width: 300, height: 168))

        // 左上两块角标 + 右上投屏块
        func tile(x: CGFloat, y: CGFloat, on: Bool) {
            let rect = CGRect(x: x, y: y, width: 34, height: 34)
            let path = UIBezierPath(roundedRect: rect, cornerRadius: 9)
            UIColor(white: 1, alpha: 0.72).setFill(); path.fill()
            UIColor(white: 1, alpha: 0.9).setStroke(); path.lineWidth = 1; path.stroke()
            let dot = UIBezierPath(ovalIn: CGRect(x: x + 24, y: y + 3, width: 7, height: 7))
            (on ? PosterPalette.onDot : PosterPalette.offDot).setFill(); dot.fill()
        }
        tile(x: 12, y: 54, on: data.wifiOn)
        tile(x: 12, y: 94, on: data.instrumentOn)
        let btRect = CGRect(x: 393 - 12 - 34, y: 54, width: 34, height: 34)
        let bt = UIBezierPath(roundedRect: btRect, cornerRadius: 9)
        (data.displayedVideo ? PosterPalette.onDot : UIColor(red: 92 / 255, green: 96 / 255, blue: 104 / 255, alpha: 0.72)).setFill()
        bt.fill()

        // 启动卡
        let action = UIBezierPath(roundedRect: CGRect(x: 14, y: 462, width: 365, height: 50), cornerRadius: 14)
        PosterPalette.actionBackground.setFill(); action.fill()
        drawText(CWL("启动 CarPlay"), in: CGRect(x: 14, y: 478, width: 365, height: 20), size: 13, weight: .bold,
                 color: PosterPalette.ink, alignment: .center)

        // 深色信息条
        PosterPalette.captionBackground.setFill()
        UIBezierPath(rect: CGRect(x: 0, y: 522, width: 393, height: 96)).fill()
        drawText(CWL("当前车辆"), in: CGRect(x: 15, y: 534, width: 70, height: 16), size: 11, weight: .bold, color: .white)
        if !data.brandTag.isEmpty {
            let tagWidth = min(70, data.brandTag.size(withAttributes: [.font: UIFont.systemFont(ofSize: 8.5, weight: .semibold)]).width + 10)
            PosterPalette.captionTag.setFill()
            UIBezierPath(roundedRect: CGRect(x: 80, y: 534, width: tagWidth, height: 14), cornerRadius: 3).fill()
            drawText(data.brandTag, in: CGRect(x: 85, y: 535, width: tagWidth - 10, height: 12), size: 8.5, weight: .semibold, color: .white)
        }
        drawText(CWL("显示与启动设置 ›"), in: CGRect(x: 270, y: 535, width: 108, height: 14), size: 8.5, weight: .semibold,
                 color: PosterPalette.captionLink, alignment: .right)
        drawText(data.captionPrimary + "\n" + data.captionSecondary,
                 in: CGRect(x: 15, y: 554, width: 363, height: 42), size: 9, weight: .medium,
                 color: PosterPalette.captionSecondary, lines: 2)
        drawTabBar(ctx, y: height - 72)
    }

    private func drawTabBar(_ ctx: CGContext, y: CGFloat) {
        let rect = CGRect(x: 18, y: y, width: 357, height: 56)
        let path = UIBezierPath(roundedRect: rect, cornerRadius: 28)
        ctx.saveGState()
        ctx.addPath(path.cgPath)
        ctx.clip()
        fillGradient(ctx, rect: rect,
                     colors: [UIColor(red: 82 / 255, green: 107 / 255, blue: 184 / 255, alpha: 0.72),
                              UIColor(red: 60 / 255, green: 80 / 255, blue: 145 / 255, alpha: 0.78)],
                     start: CGPoint(x: 0, y: rect.minY), end: CGPoint(x: 0, y: rect.maxY))
        ctx.restoreGState()
        UIColor(red: 148 / 255, green: 179 / 255, blue: 255 / 255, alpha: 0.45).setStroke()
        path.lineWidth = 1
        path.stroke()
        let titles = [CWL("显示设置"), CWL("WiFi 设置"), CWL("设置")]
        for (index, title) in titles.enumerated() {
            let cx = rect.minX + rect.width * (CGFloat(index) * 2 + 1) / 6
            let color = index == 0 ? UIColor.white : UIColor(white: 1, alpha: 0.68)
            drawText(title, in: CGRect(x: cx - 42, y: y + 32, width: 84, height: 14), size: 9.5,
                     weight: index == 0 ? .heavy : .semibold, color: color, alignment: .center)
            let dot = UIBezierPath(ovalIn: CGRect(x: cx - 5, y: y + 13, width: 10, height: 10))
            color.setFill(); dot.fill()
        }
    }
}

/// 主题选择页动态色板：浅/深色跟随系统 userInterfaceStyle（与 Android PosterColors 一致）。
private enum ThemePickerPalette {
    static func dynamic(light: UInt32, dark: UInt32) -> UIColor {
        UIColor { trait in
            let v = trait.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat((v >> 16) & 0xFF) / 255,
                           green: CGFloat((v >> 8) & 0xFF) / 255,
                           blue: CGFloat(v & 0xFF) / 255,
                           alpha: CGFloat((v >> 24) & 0xFF) / 255)
        }
    }
    static let pageBg = dynamic(light: 0xFFF2F4F8, dark: 0xFF0E1320)
    static let navBg = dynamic(light: 0xFFF4F5F7, dark: 0xFF141A28)
    static let footerBg = dynamic(light: 0xFFFFFFFF, dark: 0xFF141A28)
    static let cardBg = dynamic(light: 0xFFFFFFFF, dark: 0xFF1C2330)
    static let cardBgSelected = dynamic(light: 0xFFEAF0FF, dark: 0xFF1E2B45)
    static let ink = dynamic(light: 0xFF1C1F24, dark: 0xFFF2F5FA)
    static let secondary = dynamic(light: 0xFF6B768E, dark: 0xFFAAB6CB)
    static let intro = dynamic(light: 0xFF667799, dark: 0xFFB2BDD2)
    static let desc = dynamic(light: 0xFF7A869C, dark: 0xFFAAB6CB)
    static let line = dynamic(light: 0xFFE2E5EA, dark: 0x26FFFFFF)
    static let border = dynamic(light: 0xFFE1E6F0, dark: 0x26FFFFFF)
    static let linkBlue = dynamic(light: 0xFF2652E0, dark: 0xFF6C9BFF)
    static let disabledBg = dynamic(light: 0xFFD8DEE9, dark: 0xFF2C3445)
    static let disabledText = dynamic(light: 0xFF8C96A7, dark: 0xFF8C96A7)
    static let checkBadgeBorder = dynamic(light: 0xFFF2F4F8, dark: 0xFF141A28)
}

/// 主题预览卡片：实时缩略预览 + 名称 + 说明 + 选中描边/对勾。
final class HomeThemePreviewCard: UIControl {
    let theme: HomeTheme
    private let preview: HomeThemeRealPreviewView
    private let nameLabel = UILabel()
    private let descLabel = UILabel()
    private let checkBadge = UIView()
    private let checkLabel = UILabel()

    init(theme: HomeTheme, data: HomeThemePreviewData, selected: Bool) {
        self.theme = theme
        self.preview = HomeThemeRealPreviewView(theme: theme, posterState: data.posterState, classicSnapshot: data.classicSnapshot)
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = ThemePickerPalette.cardBg
        layer.cornerRadius = 16
        layer.cornerCurve = .continuous
        layer.borderWidth = 1
        layer.borderColor = ThemePickerPalette.border.cgColor

        preview.translatesAutoresizingMaskIntoConstraints = false
        preview.layer.cornerRadius = 10
        addSubview(preview)
        nameLabel.translatesAutoresizingMaskIntoConstraints = false
        nameLabel.text = theme.title
        nameLabel.font = .systemFont(ofSize: 13, weight: .heavy)
        nameLabel.textColor = ThemePickerPalette.ink
        nameLabel.textAlignment = .center
        addSubview(nameLabel)
        descLabel.translatesAutoresizingMaskIntoConstraints = false
        descLabel.text = theme.summary
        descLabel.font = .systemFont(ofSize: 10, weight: .medium)
        descLabel.textColor = ThemePickerPalette.desc
        descLabel.textAlignment = .center
        descLabel.numberOfLines = 2
        addSubview(descLabel)

        checkBadge.translatesAutoresizingMaskIntoConstraints = false
        checkBadge.backgroundColor = ThemePickerPalette.linkBlue
        checkBadge.layer.cornerRadius = 12
        checkBadge.layer.borderWidth = 2
        checkBadge.layer.borderColor = ThemePickerPalette.checkBadgeBorder.cgColor
        checkBadge.isUserInteractionEnabled = false
        checkLabel.translatesAutoresizingMaskIntoConstraints = false
        checkLabel.text = "✓"
        checkLabel.textColor = .white
        checkLabel.font = .systemFont(ofSize: 12, weight: .heavy)
        checkLabel.textAlignment = .center
        checkBadge.addSubview(checkLabel)
        addSubview(checkBadge)

        NSLayoutConstraint.activate([
            preview.topAnchor.constraint(equalTo: topAnchor, constant: 9),
            preview.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 9),
            preview.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -9),
            preview.heightAnchor.constraint(equalTo: preview.widthAnchor, multiplier: 640.0 / 360.0),
            nameLabel.topAnchor.constraint(equalTo: preview.bottomAnchor, constant: 9),
            nameLabel.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 4),
            nameLabel.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -4),
            descLabel.topAnchor.constraint(equalTo: nameLabel.bottomAnchor, constant: 3),
            descLabel.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 4),
            descLabel.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -4),
            descLabel.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -10),
            checkBadge.widthAnchor.constraint(equalToConstant: 24),
            checkBadge.heightAnchor.constraint(equalToConstant: 24),
            checkBadge.topAnchor.constraint(equalTo: topAnchor, constant: -10),
            checkBadge.trailingAnchor.constraint(equalTo: trailingAnchor, constant: 8),
            checkLabel.centerXAnchor.constraint(equalTo: checkBadge.centerXAnchor),
            checkLabel.centerYAnchor.constraint(equalTo: checkBadge.centerYAnchor)
        ])
        isAccessibilityElement = true
        accessibilityLabel = "\(theme.title)，\(theme.summary.replacingOccurrences(of: "\n", with: "，"))"
        accessibilityTraits = .button
        self.isSelected = selected
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override var isSelected: Bool {
        didSet { updateSelection() }
    }

    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.82 : 1 }
    }

    private func updateSelection() {
        let trait = traitCollection
        backgroundColor = (isSelected ? ThemePickerPalette.cardBgSelected : ThemePickerPalette.cardBg).resolvedColor(with: trait)
        if isSelected {
            layer.borderWidth = 2.5
            layer.borderColor = ThemePickerPalette.linkBlue.resolvedColor(with: trait).cgColor
            layer.shadowColor = ThemePickerPalette.linkBlue.resolvedColor(with: trait).cgColor
            layer.shadowOpacity = 0.18
            layer.shadowRadius = 11
            layer.shadowOffset = CGSize(width: 0, height: 8)
            checkBadge.isHidden = false
            accessibilityTraits.insert(.selected)
            preview.layoutSubviews()
        } else {
            layer.borderWidth = 1
            layer.borderColor = ThemePickerPalette.border.resolvedColor(with: trait).cgColor
            layer.shadowOpacity = 0
            checkBadge.isHidden = true
            accessibilityTraits.remove(.selected)
        }
        setNeedsLayout()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateSelection()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        layer.cornerRadius = 16
    }
}

/// 首页主题预览确认页（独立页面）。
final class HomeThemePickerViewController: UIViewController {
    private let currentTheme = HomeThemeStore.current
    private let previewData: HomeThemePreviewData
    private var selectedTheme: HomeTheme
    private let onConfirm: (HomeTheme, CGPoint) -> Void

    private let backButton = UIButton(type: .system)
    private let navTitle = UILabel()
    private var cards: [HomeThemePreviewCard] = []
    private let noteLabel = UILabel()
    private let confirmButton = UIControl()
    private let confirmLabel = UILabel()
    private let confirmGradient = CAGradientLayer()

    init(previewData: HomeThemePreviewData, onConfirm: @escaping (HomeTheme, CGPoint) -> Void) {
        self.previewData = previewData
        self.selectedTheme = HomeThemeStore.current
        self.onConfirm = onConfirm
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = ThemePickerPalette.pageBg
        buildNav()
        buildBody()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateSelection()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        navigationController?.setNavigationBarHidden(true, animated: false)
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        navigationController?.setNavigationBarHidden(false, animated: false)
    }

    private func buildNav() {
        let nav = UIView()
        nav.translatesAutoresizingMaskIntoConstraints = false
        nav.backgroundColor = ThemePickerPalette.navBg
        view.addSubview(nav)
        backButton.translatesAutoresizingMaskIntoConstraints = false
        backButton.setImage(safeSymbol("chevron.left", fallback: "arrow.left",
                                       configuration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold)),
                            for: .normal)
        backButton.tintColor = ThemePickerPalette.ink
        backButton.accessibilityLabel = CWL("返回")
        backButton.addTarget(self, action: #selector(goBack), for: .touchUpInside)
        nav.addSubview(backButton)
        navTitle.translatesAutoresizingMaskIntoConstraints = false
        navTitle.text = CWL("首页主题")
        navTitle.font = .systemFont(ofSize: 17, weight: .bold)
        navTitle.textColor = ThemePickerPalette.ink
        navTitle.textAlignment = .center
        nav.addSubview(navTitle)
        let line = UIView()
        line.translatesAutoresizingMaskIntoConstraints = false
        line.backgroundColor = ThemePickerPalette.line
        nav.addSubview(line)
        NSLayoutConstraint.activate([
            nav.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            nav.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            nav.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            nav.heightAnchor.constraint(equalToConstant: 48),
            backButton.leadingAnchor.constraint(equalTo: nav.leadingAnchor, constant: 6),
            backButton.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            backButton.widthAnchor.constraint(equalToConstant: 44),
            backButton.heightAnchor.constraint(equalToConstant: 44),
            navTitle.centerXAnchor.constraint(equalTo: nav.centerXAnchor),
            navTitle.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            navTitle.leadingAnchor.constraint(greaterThanOrEqualTo: backButton.trailingAnchor, constant: 8),
            line.leadingAnchor.constraint(equalTo: nav.leadingAnchor),
            line.trailingAnchor.constraint(equalTo: nav.trailingAnchor),
            line.bottomAnchor.constraint(equalTo: nav.bottomAnchor),
            line.heightAnchor.constraint(equalToConstant: 0.5)
        ])
        self.navBar = nav
    }

    private var navBar: UIView?

    private func buildBody() {
        let footer = UIView()
        footer.translatesAutoresizingMaskIntoConstraints = false
        footer.backgroundColor = ThemePickerPalette.footerBg
        view.addSubview(footer)

        noteLabel.translatesAutoresizingMaskIntoConstraints = false
        noteLabel.font = .systemFont(ofSize: 10.5, weight: .semibold)
        noteLabel.textColor = ThemePickerPalette.secondary
        noteLabel.textAlignment = .center
        noteLabel.numberOfLines = 2
        footer.addSubview(noteLabel)

        confirmButton.translatesAutoresizingMaskIntoConstraints = false
        confirmButton.layer.cornerRadius = 24
        confirmButton.layer.cornerCurve = .continuous
        confirmButton.layer.masksToBounds = true
        confirmGradient.startPoint = CGPoint(x: 0, y: 0.5)
        confirmGradient.endPoint = CGPoint(x: 1, y: 0.5)
        confirmGradient.colors = [UIColor(red: 75 / 255, green: 123 / 255, blue: 245 / 255, alpha: 1).cgColor,
                                  UIColor(red: 38 / 255, green: 82 / 255, blue: 224 / 255, alpha: 1).cgColor]
        confirmButton.layer.addSublayer(confirmGradient)
        confirmLabel.translatesAutoresizingMaskIntoConstraints = false
        confirmLabel.font = .systemFont(ofSize: 15, weight: .heavy)
        confirmLabel.textColor = .white
        confirmLabel.textAlignment = .center
        confirmLabel.isUserInteractionEnabled = false
        confirmButton.addSubview(confirmLabel)
        confirmButton.addAction(UIAction { [weak self] _ in self?.confirmTapped() }, for: .touchUpInside)
        footer.addSubview(confirmButton)
        NSLayoutConstraint.activate([
            footer.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            footer.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            footer.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            noteLabel.topAnchor.constraint(equalTo: footer.topAnchor, constant: 12),
            noteLabel.leadingAnchor.constraint(equalTo: footer.leadingAnchor, constant: 18),
            noteLabel.trailingAnchor.constraint(equalTo: footer.trailingAnchor, constant: -18),
            confirmButton.topAnchor.constraint(equalTo: noteLabel.bottomAnchor, constant: 8),
            confirmButton.leadingAnchor.constraint(equalTo: footer.leadingAnchor, constant: 18),
            confirmButton.trailingAnchor.constraint(equalTo: footer.trailingAnchor, constant: -18),
            confirmButton.heightAnchor.constraint(equalToConstant: 48),
            // 悬浮底栏中央启动键向上凸出约 36pt，确认按钮需抬到其上方避免被遮挡
            confirmButton.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -46),
            // 确认文案必须钉在按钮内居中；此前漏写约束，标签按 (0,0) 落在按钮外左上角
            confirmLabel.centerXAnchor.constraint(equalTo: confirmButton.centerXAnchor),
            confirmLabel.centerYAnchor.constraint(equalTo: confirmButton.centerYAnchor),
            confirmLabel.leadingAnchor.constraint(greaterThanOrEqualTo: confirmButton.leadingAnchor, constant: 12),
            confirmLabel.trailingAnchor.constraint(lessThanOrEqualTo: confirmButton.trailingAnchor, constant: -12)
        ])
        footerLayer = footer

        let scroll = UIScrollView()
        scroll.translatesAutoresizingMaskIntoConstraints = false
        scroll.showsVerticalScrollIndicator = false
        scroll.alwaysBounceVertical = false
        view.addSubview(scroll)
        let intro = UILabel()
        intro.translatesAutoresizingMaskIntoConstraints = false
        intro.text = CWL("选择首页外观 · 预览效果 · 确认后立即切换")
        intro.font = .systemFont(ofSize: 11.5, weight: .medium)
        intro.textColor = ThemePickerPalette.intro
        intro.textAlignment = .center
        intro.numberOfLines = 0
        scroll.addSubview(intro)

        let cardStack = UIStackView()
        cardStack.translatesAutoresizingMaskIntoConstraints = false
        cardStack.axis = .horizontal
        cardStack.alignment = .top
        cardStack.distribution = .fillEqually
        cardStack.spacing = 12
        for theme in HomeTheme.allCases {
            let card = HomeThemePreviewCard(theme: theme, data: previewData, selected: theme == selectedTheme)
            card.addAction(UIAction { [weak self] _ in self?.selectTheme(theme) }, for: .touchUpInside)
            cards.append(card)
            cardStack.addArrangedSubview(card)
        }
        scroll.addSubview(cardStack)

        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: navBar!.bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            scroll.bottomAnchor.constraint(equalTo: footer.topAnchor),
            intro.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 14),
            intro.leadingAnchor.constraint(equalTo: scroll.frameLayoutGuide.leadingAnchor, constant: 18),
            intro.trailingAnchor.constraint(equalTo: scroll.frameLayoutGuide.trailingAnchor, constant: -18),
            cardStack.topAnchor.constraint(equalTo: intro.bottomAnchor, constant: 14),
            cardStack.leadingAnchor.constraint(equalTo: scroll.frameLayoutGuide.leadingAnchor, constant: 16),
            cardStack.trailingAnchor.constraint(equalTo: scroll.frameLayoutGuide.trailingAnchor, constant: -16),
            cardStack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -18)
        ])
        updateSelection()
    }

    private var footerLayer: UIView?

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        confirmGradient.frame = confirmButton.bounds
    }

    private func selectTheme(_ theme: HomeTheme) {
        guard selectedTheme != theme else { return }
        selectedTheme = theme
        updateSelection()
    }

    private func updateSelection() {
        for card in cards { card.isSelected = card.theme == selectedTheme }
        let unchanged = selectedTheme == currentTheme
        if unchanged {
            noteLabel.text = CWL("当前已使用「{1}」", [currentTheme.title])
            confirmLabel.text = selectedTheme == .poster ? CWL("确认使用当前主题") : CWL("确认使用当前主题")
        } else {
            noteLabel.text = CWL("已选择「{1}」· 确认后返回首页加载", [selectedTheme.title])
            confirmLabel.text = CWL("确认使用{1}", [selectedTheme.title])
        }
        confirmButton.isEnabled = !unchanged
        confirmButton.alpha = unchanged ? 0.55 : 1
        let trait = traitCollection
        let disabled = ThemePickerPalette.disabledBg.resolvedColor(with: trait).cgColor
        confirmGradient.colors = unchanged
            ? [disabled, disabled]
            : [UIColor(red: 75 / 255, green: 123 / 255, blue: 245 / 255, alpha: 1).cgColor,
               UIColor(red: 38 / 255, green: 82 / 255, blue: 224 / 255, alpha: 1).cgColor]
        confirmLabel.textColor = unchanged ? ThemePickerPalette.disabledText : .white
        confirmButton.accessibilityLabel = confirmLabel.text
        confirmButton.accessibilityTraits = unchanged ? [.button, .notEnabled] : .button
    }

    private func confirmTapped() {
        guard selectedTheme != currentTheme else { return }
        let theme = selectedTheme
        HomeThemeStore.save(theme)
        let center = confirmButton.convert(CGPoint(x: confirmButton.bounds.midX, y: confirmButton.bounds.midY), to: nil)
        let callback = onConfirm
        navigationController?.popViewController(animated: true)
        DispatchQueue.main.async { callback(theme, center) }
    }

    @objc private func goBack() {
        navigationController?.popViewController(animated: true)
    }
}

// MARK: - Share preview (D21)

/// 分享：当前页面截图预览 + 保存到相册 / 取消（不拉起系统分享面板）。
final class HomeSharePreviewViewController: UIViewController {
    private let image: UIImage
    private let sheet = UIView()
    private let subtitleLabel = UILabel()
    private let saveButton = UIControl()
    private let saveLabel = UILabel()
    private let cancelButton = UIControl()
    private var saving = false

    init(image: UIImage) {
        self.image = image
        super.init(nibName: nil, bundle: nil)
        modalPresentationStyle = .overFullScreen
        modalTransitionStyle = .crossDissolve
        modalPresentationCapturesStatusBarAppearance = true
    }

    override var preferredStatusBarStyle: UIStatusBarStyle { .lightContent }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 20 / 255, green: 23 / 255, blue: 31 / 255, alpha: 1)

        let shotContainer = UIView()
        shotContainer.translatesAutoresizingMaskIntoConstraints = false
        shotContainer.backgroundColor = PosterPalette.captionBackground
        shotContainer.layer.cornerRadius = 18
        shotContainer.layer.cornerCurve = .continuous
        shotContainer.layer.borderWidth = 1
        shotContainer.layer.borderColor = UIColor(white: 1, alpha: 0.18).cgColor
        shotContainer.layer.masksToBounds = true
        shotContainer.layer.shadowColor = UIColor.black.cgColor
        shotContainer.layer.shadowOpacity = 0.42
        shotContainer.layer.shadowRadius = 17
        shotContainer.layer.shadowOffset = CGSize(width: 0, height: 14)
        view.addSubview(shotContainer)
        let imageView = UIImageView(image: image)
        imageView.translatesAutoresizingMaskIntoConstraints = false
        imageView.contentMode = .scaleAspectFit
        shotContainer.addSubview(imageView)

        sheet.translatesAutoresizingMaskIntoConstraints = false
        sheet.backgroundColor = UIColor(red: 30 / 255, green: 34 / 255, blue: 43 / 255, alpha: 1)
        sheet.layer.cornerRadius = 24
        sheet.layer.cornerCurve = .continuous
        sheet.layer.maskedCorners = [.layerMinXMinYCorner, .layerMaxXMinYCorner]
        view.addSubview(sheet)

        let titleLabel = UILabel()
        titleLabel.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.text = CWL("分享当前页面")
        titleLabel.font = .systemFont(ofSize: 15, weight: .heavy)
        titleLabel.textColor = .white
        sheet.addSubview(titleLabel)

        subtitleLabel.translatesAutoresizingMaskIntoConstraints = false
        subtitleLabel.text = CWL("已生成当前首页截图，可保存到相册")
        subtitleLabel.font = .systemFont(ofSize: 11.5, weight: .medium)
        subtitleLabel.textColor = UIColor(red: 169 / 255, green: 180 / 255, blue: 199 / 255, alpha: 1)
        subtitleLabel.numberOfLines = 2
        sheet.addSubview(subtitleLabel)

        saveButton.translatesAutoresizingMaskIntoConstraints = false
        saveButton.backgroundColor = UIColor(red: 22 / 255, green: 119 / 255, blue: 255 / 255, alpha: 1)
        saveButton.layer.cornerRadius = 25
        saveButton.layer.cornerCurve = .continuous
        let saveIcon = UIImageView(image: safeSymbol("arrow.down.to.line", fallback: "arrow.down",
                                                     configuration: UIImage.SymbolConfiguration(pointSize: 14, weight: .bold)))
        saveIcon.translatesAutoresizingMaskIntoConstraints = false
        saveIcon.tintColor = .white
        saveIcon.isUserInteractionEnabled = false
        saveLabel.translatesAutoresizingMaskIntoConstraints = false
        saveLabel.text = CWL("保存")
        saveLabel.font = .systemFont(ofSize: 15, weight: .heavy)
        saveLabel.textColor = .white
        saveLabel.isUserInteractionEnabled = false
        let saveStack = UIStackView(arrangedSubviews: [saveIcon, saveLabel])
        saveStack.axis = .horizontal
        saveStack.alignment = .center
        saveStack.spacing = 7
        saveStack.isUserInteractionEnabled = false
        saveStack.translatesAutoresizingMaskIntoConstraints = false
        saveButton.addSubview(saveStack)
        saveButton.addAction(UIAction { [weak self] _ in self?.saveTapped() }, for: .touchUpInside)
        sheet.addSubview(saveButton)

        cancelButton.translatesAutoresizingMaskIntoConstraints = false
        cancelButton.backgroundColor = UIColor(white: 1, alpha: 0.08)
        cancelButton.layer.cornerRadius = 21
        cancelButton.layer.cornerCurve = .continuous
        let cancelLabel = UILabel()
        cancelLabel.translatesAutoresizingMaskIntoConstraints = false
        cancelLabel.text = CWL("取消")
        cancelLabel.font = .systemFont(ofSize: 13, weight: .bold)
        cancelLabel.textColor = UIColor(red: 219 / 255, green: 227 / 255, blue: 242 / 255, alpha: 1)
        cancelLabel.isUserInteractionEnabled = false
        cancelButton.addSubview(cancelLabel)
        cancelButton.addAction(UIAction { [weak self] _ in self?.cancelTapped() }, for: .touchUpInside)
        sheet.addSubview(cancelButton)

        NSLayoutConstraint.activate([
            sheet.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            sheet.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            sheet.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            titleLabel.topAnchor.constraint(equalTo: sheet.topAnchor, constant: 18),
            titleLabel.leadingAnchor.constraint(equalTo: sheet.leadingAnchor, constant: 22),
            subtitleLabel.topAnchor.constraint(equalTo: titleLabel.bottomAnchor, constant: 5),
            subtitleLabel.leadingAnchor.constraint(equalTo: sheet.leadingAnchor, constant: 22),
            subtitleLabel.trailingAnchor.constraint(equalTo: sheet.trailingAnchor, constant: -22),
            saveButton.topAnchor.constraint(equalTo: subtitleLabel.bottomAnchor, constant: 14),
            saveButton.leadingAnchor.constraint(equalTo: sheet.leadingAnchor, constant: 22),
            saveButton.trailingAnchor.constraint(equalTo: sheet.trailingAnchor, constant: -22),
            saveButton.heightAnchor.constraint(equalToConstant: 50),
            saveStack.centerXAnchor.constraint(equalTo: saveButton.centerXAnchor),
            saveStack.centerYAnchor.constraint(equalTo: saveButton.centerYAnchor),
            saveStack.leadingAnchor.constraint(greaterThanOrEqualTo: saveButton.leadingAnchor, constant: 16),
            saveStack.trailingAnchor.constraint(lessThanOrEqualTo: saveButton.trailingAnchor, constant: -16),
            cancelButton.topAnchor.constraint(equalTo: saveButton.bottomAnchor, constant: 8),
            cancelButton.leadingAnchor.constraint(equalTo: sheet.leadingAnchor, constant: 22),
            cancelButton.trailingAnchor.constraint(equalTo: sheet.trailingAnchor, constant: -22),
            cancelButton.heightAnchor.constraint(equalToConstant: 42),
            cancelButton.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -10),
            cancelLabel.centerXAnchor.constraint(equalTo: cancelButton.centerXAnchor),
            cancelLabel.centerYAnchor.constraint(equalTo: cancelButton.centerYAnchor),
            shotContainer.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 34),
            shotContainer.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 24),
            shotContainer.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -24),
            shotContainer.bottomAnchor.constraint(equalTo: sheet.topAnchor, constant: -24),
            imageView.leadingAnchor.constraint(equalTo: shotContainer.leadingAnchor),
            imageView.trailingAnchor.constraint(equalTo: shotContainer.trailingAnchor),
            imageView.topAnchor.constraint(equalTo: shotContainer.topAnchor),
            imageView.bottomAnchor.constraint(equalTo: shotContainer.bottomAnchor)
        ])
        saveButton.accessibilityLabel = CWL("保存到相册")
        cancelButton.accessibilityLabel = CWL("取消")
        saveButton.isAccessibilityElement = true
        cancelButton.isAccessibilityElement = true
    }

    private func setSaving(_ value: Bool) {
        saving = value
        saveButton.isUserInteractionEnabled = !value
        saveButton.alpha = value ? 0.6 : 1
        saveLabel.text = value ? CWL("正在保存…") : CWL("保存")
    }

    private func saveTapped() {
        guard !saving else { return }
        setSaving(true)
        let finish: (Bool, String?) -> Void = { [weak self] success, message in
            DispatchQueue.main.async {
                guard let self else { return }
                self.setSaving(false)
                if success {
                    self.subtitleLabel.text = CWL("已保存到相册")
                    self.subtitleLabel.textColor = UIColor(red: 110 / 255, green: 231 / 255, blue: 168 / 255, alpha: 1)
                    self.saveLabel.text = CWL("已保存")
                    self.saveButton.backgroundColor = UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1)
                    self.saveButton.isUserInteractionEnabled = false
                } else {
                    self.subtitleLabel.text = message ?? CWL("保存失败，请稍后重试")
                    self.subtitleLabel.textColor = UIColor(red: 255 / 255, green: 138 / 255, blue: 138 / 255, alpha: 1)
                }
            }
        }
        PHPhotoLibrary.requestAuthorization(for: .addOnly) { status in
            switch status {
            case .authorized, .limited:
                PHPhotoLibrary.shared().performChanges({
                    PHAssetChangeRequest.creationRequestForAsset(from: self.image)
                }, completionHandler: { success, error in
                    if success { finish(true, nil) }
                    else { finish(false, CWL("保存失败：{1}", [error?.localizedDescription ?? CWL("未知错误")])) }
                })
            case .denied, .restricted:
                finish(false, CWL("无法保存：没有相册写入权限，请在系统设置中允许 CarWithin 添加照片。"))
            default:
                finish(false, CWL("无法保存：相册权限未授予。"))
            }
        }
    }

    private func cancelTapped() {
        dismiss(animated: true)
    }
}
