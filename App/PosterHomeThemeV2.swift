import UIKit

// MARK: - Poster theme surface (跟随系统深色模式)

/// 海报主题色板：全部使用动态 UIColor，浅色/暗黑由系统 userInterfaceStyle 驱动（不引入 Android 独立暗黑主题）。
private enum PosterThemeColor {
    static func dynamic(light: UInt32, dark: UInt32) -> UIColor {
        UIColor { trait in
            rgba(trait.userInterfaceStyle == .dark ? dark : light)
        }
    }
    static func rgba(_ value: UInt32) -> UIColor {
        UIColor(red: CGFloat((value >> 16) & 0xFF) / 255,
                green: CGFloat((value >> 8) & 0xFF) / 255,
                blue: CGFloat(value & 0xFF) / 255,
                alpha: CGFloat((value >> 24) & 0xFF) / 255)
    }
    static func fixed(_ value: UInt32) -> UIColor { rgba(value) }

    static let bgTop = dynamic(light: 0xFFF7F9FC, dark: 0xFF0E1320)
    static let bg1 = dynamic(light: 0xFFEEF2F7, dark: 0xFF0B0F1A)
    static let bg2 = dynamic(light: 0xFFE3E9F1, dark: 0xFF080B13)
    static let bgBottom = dynamic(light: 0xFFD8DEE8, dark: 0xFF05060B)
    static let glowRed = dynamic(light: 0x33DE3E52, dark: 0x52DE3E52)
    static let glowBlue = dynamic(light: 0x332A74EC, dark: 0x522A74EC)
    static let beamRed = dynamic(light: 0x29E84848, dark: 0x3DE84848)
    static let beamCenter = dynamic(light: 0xB8FFFFFF, dark: 0x1FFFFFFF)
    static let beamBlue = dynamic(light: 0x292D7DEB, dark: 0x3D2D7DEB)
    static let ink = dynamic(light: 0xFF1D1F22, dark: 0xFFF2F5FA)
    static let subtitle = dynamic(light: 0xFF687181, dark: 0xFF9AA6BC)
    static let metricLabel = dynamic(light: 0xFF667080, dark: 0xFFA8B3C7)
    static let runningGreen = dynamic(light: 0xFF15824E, dark: 0xFF4ADE80)
    static let specPrimary = dynamic(light: 0xFF4E5666, dark: 0xFFC9D3E3)
    static let specRest = dynamic(light: 0xFF7A8392, dark: 0xFF8B97AD)
    static let track = dynamic(light: 0x1C283C64, dark: 0x29FFFFFF)
    static let glassTop = dynamic(light: 0xE6FFFFFF, dark: 0xE61C2330)
    static let glassBottom = dynamic(light: 0x99FFFFFF, dark: 0x99141825)
    static let glassBorder = dynamic(light: 0xF5FFFFFF, dark: 0x24FFFFFF)
    static let chipBg = dynamic(light: 0xFFECF1F7, dark: 0xFF1A2232)
    static let chipBorder = dynamic(light: 0xE6FFFFFF, dark: 0x1AFFFFFF)
    static let pillOnText = dynamic(light: 0xFF15824E, dark: 0xFF6EE3A6)
    static let pillOffText = dynamic(light: 0xFF525B6B, dark: 0xFFA9B4C8)
    static let dotOn = dynamic(light: 0xFF1AAD66, dark: 0xFF33D17A)
    static let dotOff = dynamic(light: 0xFF9AA1AC, dark: 0xFF6F7B8F)
    static let dotConnecting = fixed(0xFFE5A024)
    static let caret = dynamic(light: 0xFF7B8596, dark: 0xFF8B97AD)
    static let railBgTop = dynamic(light: 0xD6FFFFFF, dark: 0xE61C2330)
    static let railBgBottom = dynamic(light: 0x8CFFFFFF, dark: 0x99111520)
    static let railBorder = dynamic(light: 0xF5FFFFFF, dark: 0x24FFFFFF)
    static let railText = dynamic(light: 0xFF4E5666, dark: 0xFFC9D3E3)
    static let railChevron = dynamic(light: 0xFF8B93A2, dark: 0xFF8C98AE)
    static let railDot = dynamic(light: 0xFF4B7BF5, dark: 0xFF6C9BFF)
    static let shareIcon = dynamic(light: 0xFF252932, dark: 0xFFE2E9F6)
    static let shareLabel = dynamic(light: 0xFF4A5262, dark: 0xFFB3BED2)
    static let shareLabelBg = dynamic(light: 0x99FFFFFF, dark: 0x990D121B)
    static let statusIconIdle = dynamic(light: 0xFF3C7AE8, dark: 0xFF7EA6FF)
    static let shadow = dynamic(light: 0x17203C64, dark: 0x66000000)
}

// MARK: - B 版深色胶囊底栏（首页 / WiFi 设置 ｜ 启动 ｜ 诊断 / 设置）

/// 与 Android PosterDockBar 1:1：64pt 高 / 32pt 圆角 + 中央 66pt 凸起启动键；
/// 选中态复用经典主题 DashboardPalette.tabSelectedBackground 的蓝紫胶囊样式。
final class PosterDockBar: UIView {
    /// 0 首页 / 1 WiFi 设置 / 2 诊断 / 3 设置
    var selected: Int = 0 { didSet { updateSelection() } }
    var stopping: Bool = false { didSet { updateCenter() } }
    var launchBusy: Bool = false { didSet { updateCenter() } }
    var launchTitle: String = CWL("启动投屏") { didSet { centerButton.accessibilityLabel = launchTitle; updateCenter() } }
    var onHome: (() -> Void)?
    var onWifi: (() -> Void)?
    var onDiagnostics: (() -> Void)?
    var onSettings: (() -> Void)?
    var onLaunch: (() -> Void)?

    private let shell = UIView()
    private let itemStack = UIStackView()
    private var slots: [PosterDockSlot] = []
    private var spacerWidthConstraint: NSLayoutConstraint?
    private let centerButton = UIControl()
    private let centerGradient = CAGradientLayer()
    private let centerIcon = UIImageView()
    private let centerStop = UIView()
    private let centerSpinner = UIActivityIndicatorView(style: .medium)

    override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = .clear

        shell.layer.cornerRadius = 32
        shell.layer.cornerCurve = .continuous
        shell.layer.borderWidth = 1
        shell.layer.shadowColor = UIColor(red: 6 / 255, green: 14 / 255, blue: 30 / 255, alpha: 0.4).cgColor
        shell.layer.shadowOpacity = 1
        shell.layer.shadowRadius = 16
        shell.layer.shadowOffset = CGSize(width: 0, height: 8)
        shell.isUserInteractionEnabled = true
        addSubview(shell)

        itemStack.axis = .horizontal
        itemStack.alignment = .fill
        itemStack.distribution = .fill
        itemStack.spacing = 5
        shell.addSubview(itemStack)

        let titles = [CWL("首页"), CWL("WiFi 设置"), CWL("诊断"), CWL("设置")]
        let symbols = ["house.fill", "wifi", "waveform.path.ecg", "gearshape.fill"]
        for (index, pair) in zip(titles, symbols).enumerated() {
            let slot = PosterDockSlot(title: pair.0, symbol: pair.1)
            slot.tag = index
            slots.append(slot)
            if index == 2 {
                let spacer = UIView()
                spacer.translatesAutoresizingMaskIntoConstraints = false
                let width = spacer.widthAnchor.constraint(equalToConstant: 66)
                width.isActive = true
                spacerWidthConstraint = width
                itemStack.addArrangedSubview(spacer)
            }
            itemStack.addArrangedSubview(slot)
        }
        // 与 Android `Modifier.weight(1f)` 对齐：四个槽位等宽，否则无固有尺寸的 UIControl 在 .fill 下发散
        // （实测只有一个槽位被拉宽、其余宽度塌成 0：设置进不去、图标错位叠在胶囊外）
        if let first = slots.first {
            for slot in slots.dropFirst() {
                slot.widthAnchor.constraint(equalTo: first.widthAnchor).isActive = true
            }
        }

        centerButton.layer.cornerRadius = 33
        centerButton.layer.cornerCurve = .continuous
        centerButton.layer.borderWidth = 3
        centerButton.layer.borderColor = UIColor(red: 14 / 255, green: 20 / 255, blue: 32 / 255, alpha: 1).cgColor
        centerButton.clipsToBounds = false
        centerButton.layer.shadowOpacity = 0
        centerGradient.cornerRadius = 30
        centerGradient.cornerCurve = .continuous
        centerButton.layer.insertSublayer(centerGradient, at: 0)
        centerIcon.image = safeSymbol("bolt.fill", fallback: "bolt",
                                      configuration: UIImage.SymbolConfiguration(pointSize: 26, weight: .heavy))
        centerIcon.tintColor = .white
        centerIcon.contentMode = .scaleAspectFit
        centerIcon.isUserInteractionEnabled = false
        centerButton.addSubview(centerIcon)
        centerStop.backgroundColor = .white
        centerStop.layer.cornerRadius = 5
        centerStop.layer.cornerCurve = .continuous
        centerStop.isHidden = true
        centerStop.isUserInteractionEnabled = false
        centerButton.addSubview(centerStop)
        centerSpinner.color = .white
        centerSpinner.hidesWhenStopped = true
        centerSpinner.isUserInteractionEnabled = false
        centerButton.addSubview(centerSpinner)
        centerButton.addAction(UIAction { [weak self] _ in self?.onLaunch?() }, for: .touchUpInside)
        addSubview(centerButton)

        updateSelection()
        updateCenter()
        applyTraitColors()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        applyTraitColors()
        updateSelection()
    }

    private func applyTraitColors() {
        let trait = traitCollection
        shell.backgroundColor = trait.userInterfaceStyle == .dark
            ? UIColor(red: 20 / 255, green: 27 / 255, blue: 40 / 255, alpha: 0.96)
            : UIColor(red: 26 / 255, green: 34 / 255, blue: 50 / 255, alpha: 0.95)
        shell.layer.borderColor = (trait.userInterfaceStyle == .dark
            ? UIColor(white: 1, alpha: 0.12)
            : UIColor(white: 1, alpha: 0.14)).cgColor
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width
        guard w > 1 else { return }
        let s = w / 324 // 360 - 左右各 18pt
        shell.frame = bounds
        shell.layer.cornerRadius = 32 * s
        spacerWidthConstraint?.constant = 66 * s
        itemStack.spacing = 5 * s
        itemStack.frame = bounds.insetBy(dx: 8 * s, dy: 7 * s)
        for slot in slots {
            slot.layer.cornerRadius = 17 * s
            slot.applyScale(s)
        }
        let diameter = 66 * s
        centerButton.frame = CGRect(x: (w - diameter) / 2, y: -32 * s, width: diameter, height: diameter)
        centerButton.layer.cornerRadius = diameter / 2
        centerGradient.frame = centerButton.bounds
        centerGradient.cornerRadius = diameter / 2
        centerIcon.frame = CGRect(x: (diameter - 28 * s) / 2, y: (diameter - 28 * s) / 2,
                                  width: 28 * s, height: 28 * s)
        let stopSide = 21 * s
        centerStop.frame = CGRect(x: (diameter - stopSide) / 2, y: (diameter - stopSide) / 2,
                                  width: stopSide, height: stopSide)
        centerSpinner.frame = CGRect(x: (diameter - 22 * s) / 2, y: (diameter - 22 * s) / 2,
                                     width: 22 * s, height: 22 * s)
        updateCenter()
    }

    private func updateSelection() {
        for (index, slot) in slots.enumerated() {
            slot.isSelected = index == selected
            let action: () -> Void
            switch index {
            case 0: action = { [weak self] in self?.onHome?() }
            case 1: action = { [weak self] in self?.onWifi?() }
            case 2: action = { [weak self] in self?.onDiagnostics?() }
            default: action = { [weak self] in self?.onSettings?() }
            }
            slot.onTap = action
        }
    }

    private func updateCenter() {
        let canceling = launchTitle.hasPrefix(CWL("取消"))
        let active = launchBusy || canceling
        centerGradient.colors = stopping
            ? [UIColor(red: 242 / 255, green: 108 / 255, blue: 108 / 255, alpha: 1).cgColor,
               UIColor(red: 214 / 255, green: 56 / 255, blue: 56 / 255, alpha: 1).cgColor]
            : [UIColor(red: 84 / 255, green: 140 / 255, blue: 255 / 255, alpha: 1).cgColor,
               UIColor(red: 30 / 255, green: 91 / 255, blue: 232 / 255, alpha: 1).cgColor]
        centerIcon.isHidden = active || stopping
        centerStop.isHidden = !stopping || active
        if active { centerSpinner.startAnimating() } else { centerSpinner.stopAnimating() }
        centerButton.isEnabled = !launchBusy
        centerButton.alpha = launchBusy ? 0.85 : 1
    }
}

private final class PosterDockSlot: UIControl {
    let title: String
    let symbol: String
    private let pill = UIView()
    private let iconView = UIImageView()
    private let titleLabel = UILabel()
    var onTap: (() -> Void)?
    private var scale: CGFloat = 1

    init(title: String, symbol: String) {
        self.title = title
        self.symbol = symbol
        super.init(frame: .zero)
        pill.isUserInteractionEnabled = false
        pill.layer.cornerCurve = .continuous
        pill.layer.borderWidth = 1
        addSubview(pill)

        iconView.contentMode = .scaleAspectFit
        iconView.isUserInteractionEnabled = false
        addSubview(iconView)
        titleLabel.text = title
        titleLabel.font = .systemFont(ofSize: 10.5, weight: .semibold)
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        titleLabel.adjustsFontSizeToFitWidth = true
        titleLabel.minimumScaleFactor = 0.7
        titleLabel.isUserInteractionEnabled = false
        addSubview(titleLabel)
        addAction(UIAction { [weak self] _ in self?.onTap?() }, for: .touchUpInside)
        isAccessibilityElement = true
        accessibilityLabel = title
        accessibilityTraits = .button
        updateAppearance()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func applyScale(_ s: CGFloat) {
        scale = s
        pill.layer.cornerRadius = 17 * s
        iconView.image = safeSymbol(symbol, fallback: isSelected ? "circle.fill" : "circle",
                                    configuration: UIImage.SymbolConfiguration(pointSize: 21 * s, weight: .semibold))
        titleLabel.font = .systemFont(ofSize: 10.5 * s, weight: isSelected ? .bold : .semibold)
        layoutContent()
    }

    /// 图标与文案始终按当前 bounds 重排：PosterDockBar.layoutSubviews 会在 Auto Layout
    /// 算出槽位宽度之前调用 applyScale，此时 bounds 仍为 .zero；若用 scale 早退，
    /// 槽位最终 layoutSubviews 就不会再重算，图标会浮在胶囊外且文案宽度变成 0。
    private func layoutContent() {
        let s = scale
        let iconSide = 21 * s
        let labelH = 14 * s
        let gap = 3 * s
        let total = iconSide + gap + labelH
        iconView.frame = CGRect(x: (bounds.width - iconSide) / 2,
                                y: (bounds.height - total) / 2, width: iconSide, height: iconSide)
        titleLabel.frame = CGRect(x: 2, y: iconView.frame.maxY + gap,
                                  width: max(0, bounds.width - 4), height: labelH)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        pill.frame = bounds
        layoutContent()
    }

    override var isSelected: Bool {
        didSet { updateAppearance(); applyScale(scale) }
    }
    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.75 : 1 }
    }
    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateAppearance()
    }

    private func updateAppearance() {
        let trait = traitCollection
        if isSelected {
            pill.backgroundColor = DashboardPalette.tabSelectedBackground.resolvedColor(with: trait)
            pill.layer.borderColor = DashboardPalette.tabSelectedBorder.resolvedColor(with: trait).cgColor
            iconView.image = safeSymbol(symbol, fallback: "circle.fill",
                                        configuration: UIImage.SymbolConfiguration(pointSize: 21 * scale, weight: .semibold))
            iconView.tintColor = UIColor(red: 158 / 255, green: 191 / 255, blue: 255 / 255, alpha: 1)
            titleLabel.textColor = .white
            accessibilityTraits.insert(.selected)
        } else {
            pill.backgroundColor = .clear
            pill.layer.borderColor = UIColor.clear.cgColor
            iconView.image = safeSymbol(symbol, fallback: "circle",
                                        configuration: UIImage.SymbolConfiguration(pointSize: 21 * scale, weight: .semibold))
            iconView.tintColor = UIColor(red: 158 / 255, green: 171 / 255, blue: 192 / 255, alpha: 1)
            titleLabel.textColor = UIColor(red: 158 / 255, green: 171 / 255, blue: 192 / 255, alpha: 1)
            accessibilityTraits.remove(.selected)
        }
    }
}

// MARK: - 多项状态胶囊（汇总 + 明细）

private struct PosterStatusItem {
    let label: String
    let state: Int // 0 灰 / 1 琥珀（连接中）/ 2 绿
    let onTap: (() -> Void)?
}

private final class PosterStatusChipView: UIControl {
    private let dot = UIView()
    private let label = UILabel()
    private let countLabel = UILabel()
    private let caret = UIImageView()
    private let stack = UIStackView()
    private var s: CGFloat = 1
    private var chipState: Int = 0
    var expanded = false { didSet { updateCaret() } }

    init(label text: String, count: String?, state: Int, expanded: Bool = false) {
        self.chipState = state
        self.expanded = expanded
        super.init(frame: .zero)
        layer.cornerRadius = 10
        layer.cornerCurve = .continuous
        layer.borderWidth = 1
        layer.shadowColor = UIColor.black.cgColor
        layer.shadowOpacity = 0.08
        layer.shadowRadius = 4
        layer.shadowOffset = CGSize(width: 0, height: 2)

        dot.layer.cornerRadius = 3.5
        label.font = .systemFont(ofSize: 11.5, weight: .semibold)
        label.text = text
        label.numberOfLines = 1
        countLabel.font = .systemFont(ofSize: 10.5, weight: .heavy)
        countLabel.text = count
        countLabel.isHidden = count == nil
        caret.image = safeSymbol("chevron.down", fallback: "chevron.down",
                                 configuration: UIImage.SymbolConfiguration(pointSize: 9, weight: .bold))
        caret.contentMode = .scaleAspectFit
        caret.isHidden = count == nil
        caret.tintColor = PosterThemeColor.caret

        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 6
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.addArrangedSubview(dot)
        stack.addArrangedSubview(label)
        stack.addArrangedSubview(countLabel)
        stack.addArrangedSubview(caret)
        addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 10),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -10),
            stack.centerYAnchor.constraint(equalTo: centerYAnchor),
            heightAnchor.constraint(equalToConstant: 30)
        ])
        isAccessibilityElement = true
        accessibilityLabel = count == nil ? text : "\(text) \(count ?? "")"
        accessibilityTraits = .button
        applyState()
        updateCaret()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func setState(_ state: Int) {
        guard self.chipState != state else { return }
        self.chipState = state
        applyState()
    }

    func setSummary(text: String, count: String, state: Int, expanded: Bool) {
        label.text = text
        countLabel.text = count
        countLabel.isHidden = false
        caret.isHidden = false
        self.chipState = state
        self.expanded = expanded
        accessibilityLabel = "\(text) \(count)"
        applyState()
        updateCaret()
        invalidateIntrinsicContentSize()
        setNeedsLayout()
    }

    override var intrinsicContentSize: CGSize {
        let dotSide: CGFloat = 7
        let labelW = ((label.text ?? "") as NSString).size(withAttributes: [.font: label.font as Any]).width
        let countW = countLabel.isHidden ? 0 : ((countLabel.text ?? "") as NSString).size(withAttributes: [.font: countLabel.font as Any]).width
        let caretW: CGFloat = caret.isHidden ? 0 : 10
        let spacing: CGFloat = 6 * CGFloat(max(0, stack.arrangedSubviews.count - 1))
        return CGSize(width: ceil(dotSide + labelW + countW + caretW + spacing + 20), height: 30)
    }

    func applyScale(_ s: CGFloat) {
        guard abs(self.s - s) > 0.001 else { return }
        self.s = s
        transform = CGAffineTransform(scaleX: s, y: s)
    }

    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.75 : 1 }
    }

    private func applyState() {
        let trait = traitCollection
        let dark = trait.userInterfaceStyle == .dark
        backgroundColor = dark ? UIColor(red: 26 / 255, green: 34 / 255, blue: 50 / 255, alpha: 1)
                               : UIColor(red: 236 / 255, green: 241 / 255, blue: 247 / 255, alpha: 1)
        layer.borderColor = (dark ? UIColor(white: 1, alpha: 0.10) : UIColor(white: 1, alpha: 0.90)).cgColor
        let dotColor: UIColor
        switch chipState {
        case 2: dotColor = PosterThemeColor.dotOn.resolvedColor(with: trait)
        case 1: dotColor = PosterThemeColor.dotConnecting
        default: dotColor = PosterThemeColor.dotOff.resolvedColor(with: trait)
        }
        dot.backgroundColor = dotColor
        dot.layer.removeAnimation(forKey: "chipPulse")
        if chipState == 1 {
            let pulse = CABasicAnimation(keyPath: "opacity")
            pulse.fromValue = 1; pulse.toValue = 0.35
            pulse.duration = 0.9; pulse.autoreverses = true; pulse.repeatCount = .infinity
            dot.layer.add(pulse, forKey: "chipPulse")
        }
        let textColor = chipState == 2
            ? PosterThemeColor.pillOnText.resolvedColor(with: trait)
            : PosterThemeColor.pillOffText.resolvedColor(with: trait)
        label.textColor = textColor
        countLabel.textColor = textColor
    }

    private func updateCaret() {
        UIView.animate(withDuration: 0.18) {
            self.caret.transform = self.expanded ? CGAffineTransform(rotationAngle: .pi) : .identity
        }
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        applyState()
    }
}

// MARK: - 全屏海报首页（与 Android 当前版本 1:1）

final class PosterHomeViewV2: UIView {
    struct Status {
        var wifiOn = false
        var wifiConnecting = false
        var wifiSsid: String?
        var wifiIp: String?
        var bluetoothOn = false
        var bluetoothName: String?
        var instrumentOn = false
        var instrumentConnecting = false
        var instrumentDetail: String = ""
        var displayed = false
        var castStartedAt: Date?
        var specPrimary: String = ""
        var specRest: String = ""
        var subtitle: String = ""
        var subtitleDot: UIColor = PosterThemeColor.dotOff
    }

    struct State {
        var title: String = ""
        var subtitle: String = ""
        var subtitleDot: UIColor = PosterThemeColor.dotOff
        var status = Status()
        var hero: UIImage?
        var launchBusy = false
        var launchTitle: String = ""
        var dockSelected: Int = 0
    }

    enum ToastKind { case wifi, bluetooth, instrument }

    var onCastClick: (() -> Void)?
    var onOpenWifiSettings: (() -> Void)?
    var onOpenHome: (() -> Void)?
    var onOpenSettings: (() -> Void)?
    var onCarStatus: (() -> Void)?
    var onChangeVehicle: (() -> Void)?
    var onDiagnostics: (() -> Void)?
    var onShare: (() -> Void)?
    var onLaunch: (() -> Void)?

    private let bgGradient = CAGradientLayer()
    private let redGlow = CAGradientLayer()
    private let blueGlow = CAGradientLayer()
    private let beamLayer = CAGradientLayer()
    private let heroView = UIImageView()
    private let titleLabel = UILabel()
    private let swapButton = UIControl()
    private let swapIcon = UIImageView()
    private let subtitleDot = UIView()
    private let subtitleLabel = UILabel()
    private let durationLabel = UILabel()
    private let runBadge = UILabel()
    private let progressTrack = UIView()
    private let progressFill = UIView()
    private let progressGradient = CAGradientLayer()
    private let specLabel = UILabel()
    private let metricTap = UIControl()
    private var summaryChip = PosterStatusChipView(label: CWL("多项状态"), count: "0/4", state: 0)
    /// 展开后的四项状态胶囊：直接作为子视图手工排布（不再放进 UIStackView，避免栈覆盖手工 frame）
    private var detailChips: [PosterStatusChipView] = []
    private let carStatusTab = UIControl()
    private let shareButton = UIControl()
    private let shareIcon = UIImageView()
    private let shareLabel = UILabel()
    private let toastButton = UIControl()
    private let toastIcon = UIImageView()
    private let toastTitle = UILabel()
    private let toastDivider = UIView()
    private let toastDetail = UILabel()
    let dockBar = PosterDockBar()
    private var statusExpanded = false
    private var toastKind: ToastKind?
    private var toastWork: DispatchWorkItem?
    private var durationTimer: Timer?
    private var castStartedAt: Date?
    private var displayed = false
    private var state = State()
    private var s: CGFloat = 1

    override init(frame: CGRect) {
        super.init(frame: frame)
        clipsToBounds = true
        backgroundColor = PosterThemeColor.bgTop

        bgGradient.locations = [0, 0.35, 0.72, 1]
        layer.addSublayer(bgGradient)
        redGlow.type = .radial
        redGlow.locations = [0, 1]
        layer.addSublayer(redGlow)
        blueGlow.type = .radial
        blueGlow.locations = [0, 1]
        layer.addSublayer(blueGlow)
        beamLayer.startPoint = CGPoint(x: 0, y: 0.5)
        beamLayer.endPoint = CGPoint(x: 1, y: 0.5)
        beamLayer.locations = [0, 0.22, 0.5, 0.78, 1]
        beamLayer.setAffineTransform(CGAffineTransform(rotationAngle: -8 * .pi / 180))
        layer.addSublayer(beamLayer)

        heroView.contentMode = .scaleAspectFit
        heroView.isUserInteractionEnabled = false
        heroView.layer.shadowColor = UIColor(red: 20 / 255, green: 28 / 255, blue: 45 / 255, alpha: 1).cgColor
        heroView.layer.shadowOpacity = 0.16
        heroView.layer.shadowRadius = 18
        heroView.layer.shadowOffset = CGSize(width: 0, height: 18)
        addSubview(heroView)

        titleLabel.font = .systemFont(ofSize: 22, weight: .heavy)
        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        titleLabel.adjustsFontSizeToFitWidth = true
        titleLabel.minimumScaleFactor = 0.65
        addSubview(titleLabel)

        swapButton.layer.cornerRadius = 9
        swapButton.layer.cornerCurve = .continuous
        swapButton.layer.borderWidth = 1
        swapIcon.image = safeSymbol("arrow.left.and.right", fallback: "arrow.triangle.swap",
                                    configuration: UIImage.SymbolConfiguration(pointSize: 15, weight: .bold))
        swapIcon.contentMode = .scaleAspectFit
        swapIcon.isUserInteractionEnabled = false
        swapButton.addSubview(swapIcon)
        swapButton.addAction(UIAction { [weak self] _ in self?.onChangeVehicle?() }, for: .touchUpInside)
        swapButton.isAccessibilityElement = true
        swapButton.accessibilityLabel = CWL("换车型")
        swapButton.accessibilityTraits = .button
        addSubview(swapButton)

        subtitleDot.layer.cornerRadius = 3.5
        subtitleDot.layer.borderWidth = 1
        addSubview(subtitleDot)
        subtitleLabel.font = .systemFont(ofSize: 11, weight: .semibold)
        subtitleLabel.numberOfLines = 1
        subtitleLabel.lineBreakMode = .byTruncatingTail
        addSubview(subtitleLabel)

        durationLabel.font = .systemFont(ofSize: 26, weight: .heavy)
        durationLabel.numberOfLines = 1
        durationLabel.adjustsFontSizeToFitWidth = true
        durationLabel.minimumScaleFactor = 0.75
        runBadge.font = .systemFont(ofSize: 9.5, weight: .bold)
        runBadge.numberOfLines = 2
        runBadge.isHidden = true
        progressTrack.layer.cornerRadius = 2
        progressFill.layer.cornerRadius = 2
        progressFill.layer.masksToBounds = true
        progressGradient.colors = [UIColor(red: 26 / 255, green: 173 / 255, blue: 102 / 255, alpha: 1).cgColor,
                                   UIColor(red: 55 / 255, green: 211 / 255, blue: 255 / 255, alpha: 1).cgColor]
        progressGradient.startPoint = CGPoint(x: 0, y: 0.5)
        progressGradient.endPoint = CGPoint(x: 1, y: 0.5)
        progressFill.layer.addSublayer(progressGradient)
        specLabel.font = .systemFont(ofSize: 9.2, weight: .semibold)
        specLabel.numberOfLines = 1
        specLabel.lineBreakMode = .byTruncatingTail
        specLabel.adjustsFontSizeToFitWidth = true
        specLabel.minimumScaleFactor = 0.7
        metricTap.isUserInteractionEnabled = true
        metricTap.addSubview(durationLabel)
        metricTap.addSubview(runBadge)
        metricTap.addAction(UIAction { [weak self] _ in
            guard let self, self.displayed else { return }
            self.onCastClick?()
        }, for: .touchUpInside)
        metricTap.isAccessibilityElement = true
        metricTap.accessibilityTraits = .button
        addSubview(metricTap)
        addSubview(progressTrack)
        addSubview(specLabel)

        summaryChip.addTarget(self, action: #selector(toggleStatus), for: .touchUpInside)
        addSubview(summaryChip)

        carStatusTab.layer.cornerCurve = .continuous
        carStatusTab.layer.maskedCorners = [.layerMinXMinYCorner, .layerMinXMaxYCorner]
        carStatusTab.layer.borderWidth = 1
        carStatusTab.layer.shadowColor = UIColor.black.cgColor
        carStatusTab.layer.shadowOpacity = 0.12
        carStatusTab.layer.shadowRadius = 8
        carStatusTab.layer.shadowOffset = CGSize(width: -2, height: 3)
        let tabDot = UIView()
        tabDot.tag = 1
        tabDot.layer.cornerRadius = 3
        carStatusTab.addSubview(tabDot)
        let v1 = UILabel(); v1.tag = 2; v1.text = "车"; v1.font = .systemFont(ofSize: 9, weight: .bold); v1.textAlignment = .center
        let v2 = UILabel(); v2.tag = 3; v2.text = "况"; v2.font = .systemFont(ofSize: 9, weight: .bold); v2.textAlignment = .center
        let chev = UILabel(); chev.tag = 4; chev.text = "›"; chev.font = .systemFont(ofSize: 11, weight: .bold); chev.textAlignment = .center
        carStatusTab.addSubview(v1); carStatusTab.addSubview(v2); carStatusTab.addSubview(chev)
        carStatusTab.addAction(UIAction { [weak self] _ in self?.onCarStatus?() }, for: .touchUpInside)
        carStatusTab.isAccessibilityElement = true
        carStatusTab.accessibilityLabel = CWL("车况")
        carStatusTab.accessibilityTraits = .button
        addSubview(carStatusTab)

        shareButton.layer.cornerRadius = 15
        shareButton.layer.borderWidth = 1
        shareButton.layer.shadowColor = UIColor.black.cgColor
        shareButton.layer.shadowOpacity = 0.08
        shareButton.layer.shadowRadius = 4
        shareIcon.image = safeSymbol("square.and.arrow.up", fallback: "arrow.up.doc",
                                     configuration: UIImage.SymbolConfiguration(pointSize: 13, weight: .semibold))
        shareIcon.contentMode = .scaleAspectFit
        shareIcon.isUserInteractionEnabled = false
        shareButton.addSubview(shareIcon)
        shareLabel.text = CWL("分享")
        shareLabel.font = .systemFont(ofSize: 7.5, weight: .bold)
        shareLabel.textAlignment = .center
        shareLabel.isUserInteractionEnabled = false
        shareButton.addSubview(shareLabel)
        shareButton.addAction(UIAction { [weak self] _ in self?.onShare?() }, for: .touchUpInside)
        shareButton.isAccessibilityElement = true
        shareButton.accessibilityLabel = CWL("分享")
        shareButton.accessibilityTraits = .button
        addSubview(shareButton)

        toastButton.isHidden = true
        toastButton.layer.cornerRadius = 23
        toastButton.layer.cornerCurve = .continuous
        toastButton.layer.borderWidth = 1.4
        toastButton.backgroundColor = UIColor(red: 30 / 255, green: 32 / 255, blue: 36 / 255, alpha: 0.95)
        toastButton.layer.shadowColor = UIColor(red: 16 / 255, green: 30 / 255, blue: 48 / 255, alpha: 0.32).cgColor
        toastButton.layer.shadowOpacity = 1
        toastButton.layer.shadowRadius = 12
        toastButton.layer.shadowOffset = CGSize(width: 0, height: 8)
        toastIcon.contentMode = .scaleAspectFit
        toastIcon.isUserInteractionEnabled = false
        toastTitle.font = .systemFont(ofSize: 12, weight: .heavy)
        toastTitle.textColor = .white
        toastTitle.numberOfLines = 1
        toastTitle.isUserInteractionEnabled = false
        toastDivider.backgroundColor = UIColor(white: 1, alpha: 0.22)
        toastDivider.isUserInteractionEnabled = false
        toastDetail.font = .systemFont(ofSize: 12, weight: .semibold)
        toastDetail.textColor = UIColor(red: 198 / 255, green: 205 / 255, blue: 219 / 255, alpha: 1)
        toastDetail.numberOfLines = 1
        toastDetail.lineBreakMode = .byTruncatingTail
        toastDetail.isUserInteractionEnabled = false
        toastButton.addSubview(toastIcon)
        toastButton.addSubview(toastTitle)
        toastButton.addSubview(toastDivider)
        toastButton.addSubview(toastDetail)
        toastButton.addAction(UIAction { [weak self] _ in
            guard let self else { return }
            self.hideToast()
            if self.toastKind == .wifi { self.onOpenWifiSettings?() }
        }, for: .touchUpInside)
        addSubview(toastButton)

        dockBar.onHome = { [weak self] in self?.onOpenHome?() }
        dockBar.onWifi = { [weak self] in self?.onOpenWifiSettings?() }
        dockBar.onDiagnostics = { [weak self] in self?.onDiagnostics?() }
        dockBar.onSettings = { [weak self] in self?.onOpenSettings?() }
        dockBar.onLaunch = { [weak self] in self?.onLaunch?() }
        addSubview(dockBar)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    deinit {
        toastWork?.cancel()
        durationTimer?.invalidate()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        applyColors()
    }

    func update(_ state: State) {
        let heroChanged = self.state.hero !== state.hero
        self.state = state
        self.displayed = state.status.displayed
        self.castStartedAt = state.status.castStartedAt
        titleLabel.text = state.title
        subtitleLabel.text = state.subtitle
        subtitleDot.backgroundColor = state.subtitleDot
        heroView.image = state.hero ?? UIImage(named: "brand_sym.png")
        if heroChanged { setNeedsLayout() }
        dockBar.selected = state.dockSelected
        dockBar.stopping = state.launchTitle.hasPrefix(CWL("停止"))
        dockBar.launchBusy = state.launchBusy
        dockBar.launchTitle = state.launchTitle
        runBadge.text = CWL("本次投屏") + "\n" + CWL("运行中")
        specLabel.text = [state.status.specPrimary, state.status.specRest]
            .filter { !$0.isEmpty }.joined(separator: " · ")
        updateDuration()
        updateStatusChips()
        applyColors()
        setNeedsLayout()
    }

    @objc private func toggleStatus() {
        statusExpanded.toggle()
        updateStatusChips()
        setNeedsLayout()
    }

    private func updateDuration() {
        durationTimer?.invalidate()
        durationTimer = nil
        if displayed, let start = castStartedAt {
            durationLabel.text = PosterHomeViewV2.formatDuration(Date().timeIntervalSince(start))
            runBadge.isHidden = false
            durationTimer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
                guard let self, let start = self.castStartedAt else { return }
                self.durationLabel.text = PosterHomeViewV2.formatDuration(Date().timeIntervalSince(start))
            }
        } else {
            durationLabel.text = CWL("准备就绪")
            runBadge.isHidden = true
        }
    }

    static func formatDuration(_ seconds: TimeInterval) -> String {
        let total = max(0, Int(seconds))
        let h = total / 3600, m = (total % 3600) / 60, sec = total % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, sec) : String(format: "%02d:%02d", m, sec)
    }

    private func buildItems() -> (summaryState: Int, count: String, details: [PosterStatusItem]) {
        let st = state.status
        let connected = [st.wifiOn, st.bluetoothOn, st.instrumentOn, st.displayed].filter { $0 }.count
        let summaryState = connected == 4 ? 2 : (connected > 0 ? 1 : 0)
        let cast = PosterStatusItem(label: st.displayed ? CWL("投屏运行中") : CWL("投屏未启动"),
                                    state: st.displayed ? 2 : 0,
                                    onTap: st.displayed ? { [weak self] in self?.onCastClick?() } : nil)
        let wifi = PosterStatusItem(label: st.wifiOn ? CWL("Wi‑Fi 已连接") : (st.wifiConnecting ? CWL("Wi‑Fi 连接中") : CWL("Wi‑Fi 未连接")),
                                    state: st.wifiOn ? 2 : (st.wifiConnecting ? 1 : 0),
                                    onTap: { [weak self] in self?.showToast(.wifi) })
        let bluetooth = PosterStatusItem(label: st.bluetoothOn ? CWL("蓝牙已连接") : CWL("蓝牙未连接"),
                                         state: st.bluetoothOn ? 2 : 0,
                                         onTap: { [weak self] in self?.showToast(.bluetooth) })
        let instrument = PosterStatusItem(label: st.instrumentOn ? CWL("仪表已连接") : (st.instrumentConnecting ? CWL("仪表连接中") : CWL("仪表未连接")),
                                          state: st.instrumentOn ? 2 : (st.instrumentConnecting ? 1 : 0),
                                          onTap: { [weak self] in self?.showToast(.instrument) })
        let details = st.displayed ? [cast, wifi, bluetooth, instrument] : [wifi, bluetooth, instrument, cast]
        return (summaryState, "\(connected)/4", details)
    }

    private func updateStatusChips() {
        let info = buildItems()
        summaryChip.setSummary(text: CWL("多项状态"), count: info.count, state: info.summaryState, expanded: statusExpanded)
        detailChips.forEach { $0.removeFromSuperview() }
        detailChips.removeAll()
        guard statusExpanded else { return }
        for item in info.details {
            let chip = PosterStatusChipView(label: item.label, count: nil, state: item.state)
            chip.applyScale(s)
            if let tap = item.onTap { chip.addAction(UIAction { _ in tap() }, for: .touchUpInside) }
            addSubview(chip)
            detailChips.append(chip)
        }
    }

    private func showToast(_ kind: ToastKind) {
        toastKind = kind
        let st = state.status
        let tone: UIColor
        let symbol: String
        switch kind {
        case .wifi:
            tone = st.wifiOn ? UIColor(red: 51 / 255, green: 196 / 255, blue: 124 / 255, alpha: 1)
                             : UIColor(red: 154 / 255, green: 161 / 255, blue: 172 / 255, alpha: 1)
            symbol = "wifi"
            toastTitle.text = st.wifiOn ? (st.wifiSsid ?? CWL("已连接 Wi‑Fi")) : CWL("未连接 Wi‑Fi · 点击去设置")
            toastDetail.text = st.wifiOn ? (st.wifiIp ?? "—") : ""
            toastDivider.isHidden = !st.wifiOn
            toastDetail.isHidden = !st.wifiOn
        case .bluetooth:
            tone = st.bluetoothOn ? UIColor(red: 51 / 255, green: 196 / 255, blue: 124 / 255, alpha: 1)
                                  : UIColor(red: 154 / 255, green: 161 / 255, blue: 172 / 255, alpha: 1)
            symbol = "antenna.radiowaves.left.and.right"
            toastTitle.text = st.bluetoothOn ? CWL("蓝牙已连接") : CWL("蓝牙未连接")
            toastDetail.text = st.bluetoothOn
                ? (st.bluetoothName ?? CWL("已匹配仪表蓝牙"))
                : ((st.bluetoothName?.isEmpty == false) ? CWL("当前未连接 {1}", [st.bluetoothName ?? ""]) : CWL("请在输出设置中选择仪表蓝牙"))
            toastDivider.isHidden = false
            toastDetail.isHidden = false
        case .instrument:
            tone = st.instrumentOn ? UIColor(red: 51 / 255, green: 196 / 255, blue: 124 / 255, alpha: 1)
                                   : (st.instrumentConnecting ? UIColor(red: 229 / 255, green: 160 / 255, blue: 36 / 255, alpha: 1)
                                                              : UIColor(red: 154 / 255, green: 161 / 255, blue: 172 / 255, alpha: 1))
            symbol = "gauge"
            toastTitle.text = st.instrumentOn ? CWL("仪表已连接") : (st.instrumentConnecting ? CWL("仪表连接中") : CWL("仪表未连接"))
            toastDetail.text = st.instrumentOn
                ? (st.instrumentDetail.isEmpty ? CWL("仪表连接正常") : st.instrumentDetail)
                : (st.instrumentConnecting ? CWL("正在建立仪表连接") : CWL("请确认已加入仪表热点"))
            toastDivider.isHidden = false
            toastDetail.isHidden = false
        }
        toastIcon.image = safeSymbol(symbol, fallback: "circle.fill",
                                     configuration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold))
        toastIcon.tintColor = tone
        toastButton.layer.borderColor = tone.withAlphaComponent(0.55).cgColor
        toastButton.isHidden = false
        toastButton.alpha = 0
        UIView.animate(withDuration: 0.18) { self.toastButton.alpha = 1 }
        toastWork?.cancel()
        let work = DispatchWorkItem { [weak self] in self?.hideToast() }
        toastWork = work
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.8, execute: work)
        setNeedsLayout()
    }

    private func hideToast() {
        toastWork?.cancel()
        toastKind = nil
        UIView.animate(withDuration: 0.16, animations: { self.toastButton.alpha = 0 }, completion: { _ in
            self.toastButton.isHidden = true
        })
    }

    private func applyColors() {
        let trait = traitCollection
        let dark = trait.userInterfaceStyle == .dark
        let r = { (c: UIColor) -> CGColor in c.resolvedColor(with: trait).cgColor }
        bgGradient.colors = [r(PosterThemeColor.bgTop), r(PosterThemeColor.bg1),
                             r(PosterThemeColor.bg2), r(PosterThemeColor.bgBottom)]
        redGlow.colors = [r(PosterThemeColor.glowRed), UIColor.clear.cgColor]
        blueGlow.colors = [r(PosterThemeColor.glowBlue), UIColor.clear.cgColor]
        beamLayer.colors = [UIColor.clear.cgColor,
                            r(PosterThemeColor.beamRed),
                            r(PosterThemeColor.beamCenter),
                            r(PosterThemeColor.beamBlue),
                            UIColor.clear.cgColor]
        titleLabel.textColor = PosterThemeColor.ink.resolvedColor(with: trait)
        subtitleLabel.textColor = PosterThemeColor.subtitle.resolvedColor(with: trait)
        subtitleDot.layer.borderColor = (dark ? UIColor(white: 1, alpha: 0.2) : UIColor(white: 1, alpha: 0.14)).cgColor
        swapButton.backgroundColor = dark ? UIColor(red: 28 / 255, green: 35 / 255, blue: 48 / 255, alpha: 0.94)
                                          : UIColor.white
        swapButton.layer.borderColor = PosterThemeColor.glassBorder.resolvedColor(with: trait).cgColor
        swapButton.layer.shadowColor = PosterThemeColor.shadow.resolvedColor(with: trait).cgColor
        swapIcon.tintColor = PosterThemeColor.statusIconIdle.resolvedColor(with: trait)
        durationLabel.textColor = PosterThemeColor.ink.resolvedColor(with: trait)
        runBadge.textColor = PosterThemeColor.runningGreen.resolvedColor(with: trait)
        progressTrack.backgroundColor = PosterThemeColor.track.resolvedColor(with: trait)
        specLabel.textColor = PosterThemeColor.specRest.resolvedColor(with: trait)
        carStatusTab.backgroundColor = dark ? UIColor(red: 28 / 255, green: 35 / 255, blue: 48 / 255, alpha: 0.9)
                                            : UIColor(white: 1, alpha: 0.84)
        carStatusTab.layer.borderColor = PosterThemeColor.railBorder.resolvedColor(with: trait).cgColor
        for sub in carStatusTab.subviews {
            switch sub.tag {
            case 1: (sub as? UIView)?.backgroundColor = PosterThemeColor.railDot.resolvedColor(with: trait)
            case 2, 3: (sub as? UILabel)?.textColor = PosterThemeColor.railText.resolvedColor(with: trait)
            case 4: (sub as? UILabel)?.textColor = PosterThemeColor.railChevron.resolvedColor(with: trait)
            default: break
            }
        }
        shareButton.backgroundColor = dark ? UIColor(red: 28 / 255, green: 35 / 255, blue: 48 / 255, alpha: 0.9)
                                           : UIColor(white: 1, alpha: 0.9)
        shareButton.layer.borderColor = PosterThemeColor.glassBorder.resolvedColor(with: trait).cgColor
        shareIcon.tintColor = PosterThemeColor.shareIcon.resolvedColor(with: trait)
        shareLabel.textColor = PosterThemeColor.shareLabel.resolvedColor(with: trait)
        shareLabel.backgroundColor = PosterThemeColor.shareLabelBg.resolvedColor(with: trait)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let w = bounds.width, h = bounds.height
        guard w > 1, h > 1 else { return }
        s = w / 360
        let topInset = safeAreaInsets.top
        let bottomInset = safeAreaInsets.bottom
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        bgGradient.frame = bounds
        let redR = w * 0.62
        redGlow.frame = CGRect(x: w * 0.25 - redR, y: h * 0.52 - redR, width: redR * 2, height: redR * 2)
        let blueR = w * 0.58
        blueGlow.frame = CGRect(x: w * 0.92 - blueR, y: h * 0.51 - blueR, width: blueR * 2, height: blueR * 2)
        let bandH = 100 * s
        beamLayer.frame = CGRect(x: -w * 0.3, y: h * 0.40 - bandH / 2, width: w * 1.6, height: bandH)

        // 车图：328×266 显示区，水平居中，整体下移 24pt（offset -16）
        let heroBox = CGRect(x: 16 * s, y: (h - 266 * s) / 2 - 16 * s, width: w - 32 * s, height: 266 * s)
        if let img = heroView.image {
            let ratio = img.size.width > 0 ? img.size.height / img.size.width : 0.6
            var fw = heroBox.width, fh = fw * ratio
            if fh > heroBox.height { fh = heroBox.height; fw = fh / max(0.01, ratio) }
            heroView.frame = CGRect(x: heroBox.midX - fw / 2, y: heroBox.midY - fh / 2, width: fw, height: fh)
        }

        // 顶部车型名 + 紧挨的换车型按钮（垂直居中）
        let titleY = topInset + 4 * s
        let swapSide = 28 * s
        titleLabel.font = .systemFont(ofSize: 22 * s, weight: .heavy)
        swapIcon.frame = CGRect(x: 6 * s, y: 6 * s, width: 16 * s, height: 16 * s)
        swapButton.frame = CGRect(x: w - 18 * s - swapSide, y: titleY, width: swapSide, height: swapSide)
        swapButton.layer.cornerRadius = 9 * s
        titleLabel.frame = CGRect(x: 18 * s, y: titleY, width: max(0, swapButton.frame.minX - 5 * s - 18 * s), height: swapSide)
        let subtitleY = titleY + swapSide + 3 * s
        subtitleDot.frame = CGRect(x: 18 * s, y: subtitleY + 4.5 * s, width: 7 * s, height: 7 * s)
        subtitleDot.layer.cornerRadius = 3.5 * s
        subtitleLabel.font = .systemFont(ofSize: 11 * s, weight: .semibold)
        subtitleLabel.frame = CGRect(x: 29 * s, y: subtitleY, width: w - 47 * s, height: 16 * s)

        // 左上读数区（点击时长可进投屏页）
        let metricY = topInset + 58 * s
        durationLabel.font = .systemFont(ofSize: 26 * s, weight: .heavy)
        runBadge.font = .systemFont(ofSize: 10 * s, weight: .bold)
        let durationW: CGFloat = displayed ? 104 * s : 150 * s
        durationLabel.frame = CGRect(x: 0, y: 0, width: durationW, height: 30 * s)
        runBadge.frame = CGRect(x: durationW + 5 * s, y: 2 * s, width: 56 * s, height: 26 * s)
        metricTap.frame = CGRect(x: 18 * s, y: metricY, width: min(w - 138 * s, 174 * s), height: 30 * s)
        progressTrack.frame = CGRect(x: 18 * s, y: metricY + 32 * s, width: 104 * s, height: 3.5 * s)
        progressFill.frame = CGRect(x: 0, y: 0, width: progressTrack.bounds.width * (displayed ? 0.64 : 0.72), height: 3.5 * s)
        progressGradient.frame = progressFill.bounds
        specLabel.font = .systemFont(ofSize: 9.2 * s, weight: .semibold)
        specLabel.frame = CGRect(x: 18 * s, y: metricY + 39 * s, width: min(w - 138 * s, 240 * s), height: 14 * s)

        // 右上多项状态汇总 + 明细
        summaryChip.applyScale(s)
        let chipW = summaryChip.intrinsicContentSize.width * s
        summaryChip.frame = CGRect(x: w - 18 * s - chipW, y: metricY, width: chipW, height: 30 * s)
        var detailY = summaryChip.frame.maxY + 5 * s
        for chip in detailChips {
            chip.applyScale(s)
            let cw = chip.intrinsicContentSize.width * s
            let x = w - 18 * s - cw - 8 * s
            chip.frame = CGRect(x: x, y: detailY, width: cw, height: 30 * s)
            detailY += 35 * s
        }

        // 右侧车况竖签 + 分享圆按钮（随车图下移）
        // 竖签贴右边缘（Android: align TopEnd + padding top 184dp，24×72dp）
        carStatusTab.frame = CGRect(x: w - 24 * s, y: topInset + 184 * s, width: 24 * s, height: 72 * s)
        carStatusTab.layer.cornerRadius = 12 * s
        if let dot = carStatusTab.viewWithTag(1) {
            let d = 6 * s
            dot.frame = CGRect(x: (24 * s - d) / 2, y: 9 * s, width: d, height: d)
            dot.layer.cornerRadius = d / 2
        }
        carStatusTab.viewWithTag(2)?.frame = CGRect(x: 0, y: 20 * s, width: 24 * s, height: 11 * s)
        carStatusTab.viewWithTag(3)?.frame = CGRect(x: 0, y: 31 * s, width: 24 * s, height: 11 * s)
        carStatusTab.viewWithTag(4)?.frame = CGRect(x: 0, y: 47 * s, width: 24 * s, height: 13 * s)
        shareButton.frame = CGRect(x: w - 8 * s - 30 * s, y: topInset + 324 * s, width: 30 * s, height: 30 * s)
        shareButton.layer.cornerRadius = 15 * s
        shareIcon.frame = CGRect(x: 8 * s, y: 7 * s, width: 14 * s, height: 14 * s)
        shareLabel.font = .systemFont(ofSize: 7.5 * s, weight: .bold)
        shareLabel.frame = CGRect(x: -4 * s, y: 32 * s, width: 38 * s, height: 11 * s)
        shareLabel.layer.cornerRadius = 4 * s
        shareLabel.layer.masksToBounds = true

        // 状态提示胶囊：位于车图下沿与底栏之间
        if !toastButton.isHidden {
            let toastW = min(328 * s, w - 36 * s)
            toastButton.frame = CGRect(x: (w - toastW) / 2, y: topInset + 404 * s, width: toastW, height: 46 * s)
            toastButton.layer.cornerRadius = 23 * s
            toastIcon.frame = CGRect(x: 16 * s, y: 14 * s, width: 18 * s, height: 18 * s)
            toastTitle.font = .systemFont(ofSize: 12 * s, weight: .heavy)
            toastDetail.font = .systemFont(ofSize: 12 * s, weight: .semibold)
            toastTitle.frame = CGRect(x: 42 * s, y: 10 * s, width: toastW * 0.48, height: 26 * s)
            toastDivider.frame = CGRect(x: toastTitle.frame.maxX + 6 * s, y: 16 * s, width: 1, height: 14 * s)
            toastDetail.frame = CGRect(x: toastDivider.frame.maxX + 8 * s, y: 10 * s,
                                       width: max(0, toastW - toastDivider.frame.maxX - 16 * s), height: 26 * s)
        }

        // B 版胶囊底栏
        let dockW = w - 36 * s
        let dockH = 64 * s
        dockBar.frame = CGRect(x: 18 * s, y: h - bottomInset - 8 * s - dockH, width: dockW, height: dockH)
        CATransaction.commit()
    }

    override var intrinsicContentSize: CGSize {
        CGSize(width: 360, height: 640)
    }
}

// MARK: - 真实页面实例缩放预览（与 Android 主题弹窗一致）

/// 将真实首页视图按 360×640 逻辑尺寸整体缩放到卡片内，包含当前选中车辆。
final class HomeThemeRealPreviewView: UIView {
    private var contentView: UIView?
    private let classicShot = UIImageView()

    init(theme: HomeTheme, posterState: PosterHomeViewV2.State, classicSnapshot: UIImage?) {
        super.init(frame: .zero)
        backgroundColor = .clear
        layer.cornerRadius = 10
        layer.cornerCurve = .continuous
        layer.masksToBounds = true
        isUserInteractionEnabled = false
        switch theme {
        case .poster:
            let poster = PosterHomeViewV2(frame: CGRect(x: 0, y: 0, width: 360, height: 640))
            poster.update(posterState)
            addSubview(poster)
            contentView = poster
        case .classic:
            if let snapshot = classicSnapshot {
                classicShot.image = snapshot
                classicShot.contentMode = .scaleAspectFill
                addSubview(classicShot)
            } else {
                let fallback = ClassicRealPreviewView(posterState: posterState)
                addSubview(fallback)
                contentView = fallback
            }
        }
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        let scale = bounds.width / 360
        if let content = contentView {
            // 先复位 transform 再设 bounds/center（直接对已缩放视图设 frame 会把 bounds 放大 1/scale，
            // 结果预览以 1:1 绘制并溢出卡片；经典卡片靠静态 frame 侥幸正常，海报页则是 bounds 驱动布局）
            content.transform = .identity
            content.bounds = CGRect(x: 0, y: 0, width: 360, height: 640)
            content.center = CGPoint(x: bounds.midX, y: bounds.midY)
            content.transform = CGAffineTransform(scaleX: scale, y: scale)
        }
        classicShot.frame = CGRect(x: 0, y: 0, width: bounds.width, height: bounds.height)
    }
}

/// 经典卡片主题的真实组件缩略页（复用 DashboardBackgroundView / VehicleArtView / DashboardTabBar，非手绘）。
private final class ClassicRealPreviewView: UIView {
    private let background = DashboardBackgroundView()
    private let wordmark = UILabel()
    private let greeting = UILabel()
    private let card = UIView()
    private let eyebrow = UILabel()
    private let modelLabel = UILabel()
    private let statusLabel = UILabel()
    private let vehicleArt = VehicleArtView(frame: .zero)
    private let launchButton = UIButton(type: .system)
    private let tabBar = DashboardTabBar(items: [
        (title: CWL("显示设置"), symbol: "rectangle.on.rectangle"),
        (title: CWL("WiFi 设置"), symbol: "wifi"),
        (title: CWL("设置"), symbol: "gearshape")
    ])

    init(posterState: PosterHomeViewV2.State) {
        super.init(frame: CGRect(x: 0, y: 0, width: 360, height: 640))
        backgroundColor = DashboardPalette.backgroundBottom
        addSubview(background)
        wordmark.text = "CarWithin."
        wordmark.font = .systemFont(ofSize: 20, weight: .heavy)
        wordmark.textColor = DashboardPalette.primaryText
        addSubview(wordmark)
        greeting.text = CWL("你好，骑士。")
        greeting.font = .systemFont(ofSize: 26, weight: .heavy)
        greeting.textColor = DashboardPalette.greeting
        addSubview(greeting)

        card.layer.cornerRadius = 22
        card.layer.cornerCurve = .continuous
        card.layer.borderWidth = 1
        addSubview(card)
        eyebrow.text = CWL("当前车辆")
        eyebrow.font = .systemFont(ofSize: 9.5, weight: .medium)
        eyebrow.textColor = DashboardPalette.secondaryText
        card.addSubview(eyebrow)
        modelLabel.text = posterState.title.isEmpty ? CWL("车辆") : posterState.title
        modelLabel.font = .systemFont(ofSize: 21, weight: .heavy)
        modelLabel.textColor = DashboardPalette.primaryText
        modelLabel.numberOfLines = 1
        modelLabel.adjustsFontSizeToFitWidth = true
        modelLabel.minimumScaleFactor = 0.6
        card.addSubview(modelLabel)
        statusLabel.text = [CWL("准备就绪"), posterState.status.specPrimary, posterState.status.specRest]
            .filter { !$0.isEmpty }.joined(separator: " · ")
        statusLabel.font = .systemFont(ofSize: 10, weight: .semibold)
        statusLabel.textColor = DashboardPalette.secondaryText
        statusLabel.numberOfLines = 1
        statusLabel.adjustsFontSizeToFitWidth = true
        card.addSubview(statusLabel)
        vehicleArt.setImage(posterState.hero)
        // VehicleArtView / DashboardTabBar 默认关闭 autoresizing 转约束；在此手工 frame 布局的
        // 缩略预览中必须恢复，否则 Auto Layout 会用图片 intrinsicSize 撑爆车图并把 Tab 栏挪到顶部。
        vehicleArt.translatesAutoresizingMaskIntoConstraints = true
        vehicleArt.clipsToBounds = true
        card.addSubview(vehicleArt)

        launchButton.setTitle("▶  " + CWL("启动 CarPlay"), for: .normal)
        launchButton.titleLabel?.font = .systemFont(ofSize: 15, weight: .heavy)
        launchButton.tintColor = UIColor(red: 14 / 255, green: 28 / 255, blue: 63 / 255, alpha: 1)
        launchButton.backgroundColor = UIColor(red: 158 / 255, green: 192 / 255, blue: 255 / 255, alpha: 1)
        launchButton.layer.cornerRadius = 27
        launchButton.layer.cornerCurve = .continuous
        launchButton.isUserInteractionEnabled = false
        addSubview(launchButton)
        tabBar.selectedIndex = 0
        tabBar.isUserInteractionEnabled = false
        tabBar.translatesAutoresizingMaskIntoConstraints = true
        addSubview(tabBar)

        background.frame = bounds
        wordmark.frame = CGRect(x: 18, y: 32, width: 200, height: 26)
        greeting.frame = CGRect(x: 18, y: 62, width: 324, height: 34)
        card.frame = CGRect(x: 14, y: 108, width: 332, height: 250)
        eyebrow.frame = CGRect(x: 16, y: 14, width: 220, height: 14)
        modelLabel.frame = CGRect(x: 16, y: 34, width: 190, height: 28)
        statusLabel.frame = CGRect(x: 16, y: 68, width: 300, height: 16)
        vehicleArt.frame = CGRect(x: 168, y: 76, width: 148, height: 154)
        launchButton.frame = CGRect(x: 14, y: 372, width: 332, height: 54)
        tabBar.frame = CGRect(x: 18, y: 558, width: 324, height: 70)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        background.frame = bounds
        vehicleArt.frame = CGRect(x: 168, y: 76, width: 148, height: 154)
        tabBar.frame = CGRect(x: 18, y: 558, width: 324, height: 70)
        let trait = traitCollection
        card.backgroundColor = DashboardPalette.cardTop.resolvedColor(with: trait)
        card.layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: trait).cgColor
    }
}
