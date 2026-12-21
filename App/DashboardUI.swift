import UIKit

/// Colours for the dashboard shell (deep navy glass in dark appearance, soft daylight blue-white
/// in light appearance). The tokens mirror the reference dashboard design so both platforms stay
/// visually consistent.
enum DashboardPalette {
    static let backgroundTop = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.055, green: 0.075, blue: 0.125, alpha: 1)
            : UIColor(red: 0.91, green: 0.94, blue: 1.00, alpha: 1)
    }
    static let backgroundBottom = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.020, green: 0.025, blue: 0.045, alpha: 1)
            : UIColor(red: 0.97, green: 0.98, blue: 1.00, alpha: 1)
    }
    static let glow = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.22, green: 0.38, blue: 0.85, alpha: 1)
            : UIColor(red: 0.45, green: 0.62, blue: 1.00, alpha: 1)
    }
    static let cardTop = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.145, green: 0.165, blue: 0.205, alpha: 0.94)
            : UIColor(red: 1.00, green: 1.00, blue: 1.00, alpha: 0.96)
    }
    static let cardBottom = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.075, green: 0.085, blue: 0.110, alpha: 0.96)
            : UIColor(red: 0.95, green: 0.97, blue: 1.00, alpha: 0.96)
    }
    static let cardBorder = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(white: 1.0, alpha: 0.10)
            : UIColor(red: 0.20, green: 0.32, blue: 0.62, alpha: 0.12)
    }
    static let primaryText = UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(white: 0.98, alpha: 1) : UIColor(red: 0.08, green: 0.11, blue: 0.20, alpha: 1)
    }
    static let secondaryText = UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(white: 0.74, alpha: 1) : UIColor(red: 0.34, green: 0.40, blue: 0.54, alpha: 1)
    }
    static let tertiaryText = UIColor { trait in
        trait.userInterfaceStyle == .dark ? UIColor(white: 0.55, alpha: 1) : UIColor(red: 0.48, green: 0.54, blue: 0.66, alpha: 1)
    }
    static let accent = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.62, green: 0.75, blue: 1.00, alpha: 1)
            : UIColor(red: 0.22, green: 0.40, blue: 0.95, alpha: 1)
    }
    static let accentStrong = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.45, green: 0.62, blue: 1.00, alpha: 1)
            : UIColor(red: 0.15, green: 0.32, blue: 0.88, alpha: 1)
    }
    static let greeting = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.83, green: 0.89, blue: 1.00, alpha: 1)
            : UIColor(red: 0.16, green: 0.26, blue: 0.58, alpha: 1)
    }
    static let pillBackground = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(white: 1.0, alpha: 0.08)
            : UIColor(red: 0.22, green: 0.36, blue: 0.72, alpha: 0.08)
    }
    static let statusGreen = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.44, green: 0.94, blue: 0.68, alpha: 1)
            : UIColor(red: 0.10, green: 0.68, blue: 0.40, alpha: 1)
    }
    static let statusOrange = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 1.00, green: 0.72, blue: 0.40, alpha: 1)
            : UIColor(red: 0.82, green: 0.42, blue: 0.08, alpha: 1)
    }
    static let tabSelectedBackground = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.32, green: 0.42, blue: 0.72, alpha: 0.72)
            : UIColor(red: 0.20, green: 0.36, blue: 0.86, alpha: 0.14)
    }
    static let tabSelectedBorder = UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.58, green: 0.70, blue: 1.00, alpha: 0.45)
            : UIColor(red: 0.20, green: 0.36, blue: 0.86, alpha: 0.28)
    }
}

final class DashboardBackgroundView: UIView {
    private let baseLayer = CAGradientLayer()
    private let topGlow = CAGradientLayer()
    private let bottomGlow = CAGradientLayer()

    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        translatesAutoresizingMaskIntoConstraints = false
        baseLayer.startPoint = CGPoint(x: 0.5, y: 0)
        baseLayer.endPoint = CGPoint(x: 0.5, y: 1)
        layer.addSublayer(baseLayer)

        for glow in [topGlow, bottomGlow] {
            glow.type = .radial
            glow.startPoint = CGPoint(x: 0.5, y: 0.5)
            glow.endPoint = CGPoint(x: 1.0, y: 1.0)
            glow.locations = [0, 0.55, 1]
            layer.addSublayer(glow)
        }
        updateColors()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        baseLayer.frame = bounds
        topGlow.frame = CGRect(x: -bounds.width * 0.25, y: -bounds.height * 0.16,
                               width: bounds.width * 1.5, height: bounds.height * 0.62)
        bottomGlow.frame = CGRect(x: bounds.width * 0.15, y: bounds.height * 0.52,
                                  width: bounds.width * 1.15, height: bounds.height * 0.56)
        CATransaction.commit()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        updateColors()
        setNeedsLayout()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateColors()
    }

    private func updateColors() {
        baseLayer.colors = [DashboardPalette.backgroundTop.resolvedColor(with: traitCollection).cgColor,
                            DashboardPalette.backgroundBottom.resolvedColor(with: traitCollection).cgColor]
        let glow = DashboardPalette.glow.resolvedColor(with: traitCollection)
        topGlow.colors = [glow.withAlphaComponent(traitCollection.userInterfaceStyle == .dark ? 0.34 : 0.20).cgColor,
                          glow.withAlphaComponent(0.05).cgColor,
                          UIColor.clear.cgColor]
        bottomGlow.colors = [glow.withAlphaComponent(traitCollection.userInterfaceStyle == .dark ? 0.16 : 0.10).cgColor,
                             glow.withAlphaComponent(0.03).cgColor,
                             UIColor.clear.cgColor]
    }
}

final class GlassCardView: UIView {
    private let gradientLayer = CAGradientLayer()
    private let borderLayer = CAShapeLayer()
    private let corner: CGFloat

    init(cornerRadius: CGFloat = 28) {
        self.corner = cornerRadius
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = cornerRadius
        layer.cornerCurve = .continuous
        layer.masksToBounds = true
        gradientLayer.startPoint = CGPoint(x: 0.05, y: 0)
        gradientLayer.endPoint = CGPoint(x: 0.95, y: 1)
        layer.addSublayer(gradientLayer)
        borderLayer.fillColor = UIColor.clear.cgColor
        borderLayer.lineWidth = 1
        layer.addSublayer(borderLayer)
        updateColors()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        gradientLayer.frame = bounds
        borderLayer.path = UIBezierPath(roundedRect: bounds.insetBy(dx: 0.5, dy: 0.5), cornerRadius: corner).cgPath
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        updateColors()
        setNeedsLayout()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateColors()
    }

    private func updateColors() {
        let trait = traitCollection
        gradientLayer.colors = [DashboardPalette.cardTop.resolvedColor(with: trait).cgColor,
                                DashboardPalette.cardBottom.resolvedColor(with: trait).cgColor]
        borderLayer.strokeColor = DashboardPalette.cardBorder.resolvedColor(with: trait).cgColor
    }
}

/// A capsule action button with the gradient used by the quick-connect card.
final class PrimaryPillButton: UIButton {
    private let gradientLayer = CAGradientLayer()
    private let iconView = UIImageView()
    private let actionLabel = UILabel()
    private var symbolName = "bolt.fill"

    override init(frame: CGRect) {
        super.init(frame: frame)
        setup()
    }

    required init?(coder: NSCoder) {
        super.init(coder: coder)
        setup()
    }

    private func setup() {
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = 30
        layer.cornerCurve = .continuous
        layer.masksToBounds = true
        gradientLayer.startPoint = CGPoint(x: 0, y: 0.5)
        gradientLayer.endPoint = CGPoint(x: 1, y: 0.5)
        layer.insertSublayer(gradientLayer, at: 0)

        iconView.contentMode = .scaleAspectFit
        iconView.tintColor = DashboardPalette.accent
        iconView.translatesAutoresizingMaskIntoConstraints = false
        actionLabel.font = .systemFont(ofSize: 17, weight: .bold)
        actionLabel.adjustsFontSizeToFitWidth = true
        actionLabel.minimumScaleFactor = 0.72
        actionLabel.numberOfLines = 1
        actionLabel.lineBreakMode = .byTruncatingTail
        actionLabel.textAlignment = .center
        actionLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        actionLabel.translatesAutoresizingMaskIntoConstraints = false
        iconView.setContentHuggingPriority(.required, for: .horizontal)
        iconView.setContentCompressionResistancePriority(.required, for: .horizontal)

        let stack = UIStackView(arrangedSubviews: [iconView, actionLabel])
        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 10
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(greaterThanOrEqualToConstant: 60),
            stack.centerXAnchor.constraint(equalTo: centerXAnchor),
            stack.centerYAnchor.constraint(equalTo: centerYAnchor),
            stack.leadingAnchor.constraint(greaterThanOrEqualTo: leadingAnchor, constant: 18),
            stack.trailingAnchor.constraint(lessThanOrEqualTo: trailingAnchor, constant: -18),
            stack.widthAnchor.constraint(lessThanOrEqualTo: widthAnchor, constant: -36),
            iconView.widthAnchor.constraint(equalToConstant: 22),
            iconView.heightAnchor.constraint(equalToConstant: 22)
        ])
        titleLabel?.isHidden = true
        accessibilityTraits = .button
        setSymbol(symbolName)
        updateColors()
    }

    override var isEnabled: Bool {
        didSet { alpha = isEnabled ? (isHighlighted ? 0.82 : 1) : 0.45 }
    }

    override var isHighlighted: Bool {
        didSet { alpha = isEnabled ? (isHighlighted ? 0.82 : 1) : 0.45 }
    }

    override func setTitle(_ title: String?, for state: UIControl.State) {
        actionLabel.text = title
        accessibilityLabel = title
    }

    func setSymbol(_ name: String) {
        symbolName = name
        iconView.image = UIImage(systemName: name, withConfiguration: UIImage.SymbolConfiguration(pointSize: 17, weight: .bold))
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        gradientLayer.frame = bounds
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        updateColors()
        setNeedsLayout()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        updateColors()
    }

    private func updateColors() {
        let trait = traitCollection
        let dark = trait.userInterfaceStyle == .dark
        if dark {
            gradientLayer.colors = [UIColor(red: 0.94, green: 0.97, blue: 1.00, alpha: 1).cgColor,
                                    UIColor(red: 0.66, green: 0.77, blue: 1.00, alpha: 1).cgColor]
            actionLabel.textColor = UIColor(red: 0.05, green: 0.09, blue: 0.22, alpha: 1)
            iconView.tintColor = UIColor(red: 0.05, green: 0.09, blue: 0.22, alpha: 1)
        } else {
            gradientLayer.colors = [UIColor(red: 0.20, green: 0.42, blue: 0.98, alpha: 1).cgColor,
                                    UIColor(red: 0.42, green: 0.50, blue: 0.98, alpha: 1).cgColor]
            actionLabel.textColor = .white
            iconView.tintColor = .white
        }
    }
}

final class DashboardTabBar: UIView {
    private let blurView = UIVisualEffectView(effect: UIBlurEffect(style: .systemUltraThinMaterial))
    private let itemStack = UIStackView()
    private var itemViews: [DashboardTabItem] = []
    var onSelect: ((Int) -> Void)?
    var selectedIndex = 0 {
        didSet { updateSelection() }
    }

    init(items: [(title: String, symbol: String)]) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = 35
        layer.cornerCurve = .continuous
        layer.masksToBounds = true
        layer.borderWidth = 1
        layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor

        blurView.translatesAutoresizingMaskIntoConstraints = false
        blurView.isUserInteractionEnabled = false
        addSubview(blurView)
        NSLayoutConstraint.activate([
            blurView.leadingAnchor.constraint(equalTo: leadingAnchor),
            blurView.trailingAnchor.constraint(equalTo: trailingAnchor),
            blurView.topAnchor.constraint(equalTo: topAnchor),
            blurView.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])

        itemStack.axis = .horizontal
        itemStack.distribution = .fillEqually
        itemStack.alignment = .fill
        itemStack.spacing = 4
        itemStack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(itemStack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(equalToConstant: 70),
            itemStack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 6),
            itemStack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -6),
            itemStack.topAnchor.constraint(equalTo: topAnchor, constant: 5),
            itemStack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -5)
        ])

        for (index, item) in items.enumerated() {
            let view = DashboardTabItem(title: item.title, symbol: item.symbol)
            view.addAction(UIAction { [weak self] _ in
                self?.onSelect?(index)
            }, for: .touchUpInside)
            itemViews.append(view)
            itemStack.addArrangedSubview(view)
        }
        updateSelection()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor
        updateSelection()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor
    }

    private func updateSelection() {
        for (index, view) in itemViews.enumerated() {
            view.isSelected = index == selectedIndex
        }
    }
}

private final class DashboardTabItem: UIControl {
    private let iconView = UIImageView()
    private let titleLabel = UILabel()
    private let pill = UIView()

    init(title: String, symbol: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        pill.translatesAutoresizingMaskIntoConstraints = false
        pill.isUserInteractionEnabled = false
        pill.layer.cornerRadius = 21
        pill.layer.cornerCurve = .continuous
        pill.layer.borderWidth = 1
        addSubview(pill)

        iconView.image = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 20, weight: .semibold))
        iconView.contentMode = .scaleAspectFit
        iconView.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.text = title
        titleLabel.font = .systemFont(ofSize: 12, weight: .semibold)
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        titleLabel.adjustsFontSizeToFitWidth = true
        titleLabel.minimumScaleFactor = 0.75
        titleLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        titleLabel.translatesAutoresizingMaskIntoConstraints = false

        let stack = UIStackView(arrangedSubviews: [iconView, titleLabel])
        stack.axis = .vertical
        stack.alignment = .center
        stack.spacing = 4
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            pill.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 2),
            pill.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -2),
            pill.topAnchor.constraint(equalTo: topAnchor),
            pill.bottomAnchor.constraint(equalTo: bottomAnchor),
            stack.centerXAnchor.constraint(equalTo: centerXAnchor),
            stack.centerYAnchor.constraint(equalTo: centerYAnchor),
            stack.leadingAnchor.constraint(greaterThanOrEqualTo: leadingAnchor, constant: 4),
            stack.trailingAnchor.constraint(lessThanOrEqualTo: trailingAnchor, constant: -4),
            titleLabel.widthAnchor.constraint(lessThanOrEqualTo: widthAnchor, constant: -8),
            iconView.widthAnchor.constraint(equalToConstant: 24),
            iconView.heightAnchor.constraint(equalToConstant: 24)
        ])
        accessibilityLabel = title
        accessibilityTraits = .button
        updateAppearance()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override var isSelected: Bool {
        didSet { updateAppearance() }
    }

    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.75 : 1 }
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        updateAppearance()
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
            iconView.tintColor = DashboardPalette.accent.resolvedColor(with: trait)
            titleLabel.textColor = DashboardPalette.primaryText.resolvedColor(with: trait)
            accessibilityTraits.insert(.selected)
        } else {
            pill.backgroundColor = .clear
            pill.layer.borderColor = UIColor.clear.cgColor
            iconView.tintColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
            titleLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
            accessibilityTraits.remove(.selected)
        }
    }
}

/// Live status label that notifies the dashboard whenever existing business logic assigns a
/// new status string, so the status dot and action button stay in sync.
final class DashboardStatusLabel: UILabel {
    var onTextChange: ((String?) -> Void)?
    override var text: String? {
        didSet {
            guard text != oldValue else { return }
            onTextChange?(text)
        }
    }
}

/// Vehicle hero artwork: shows the user's chosen photo when available.
final class VehicleArtView: UIView {
    private let imageView = UIImageView()
    private var lastSourceImage: UIImage?

    override init(frame: CGRect) {
        super.init(frame: frame)
        translatesAutoresizingMaskIntoConstraints = false
        backgroundColor = .clear
        isOpaque = false
        contentMode = .redraw
        imageView.contentMode = .scaleAspectFit
        imageView.translatesAutoresizingMaskIntoConstraints = false
        imageView.isHidden = true
        addSubview(imageView)
        NSLayoutConstraint.activate([
            imageView.leadingAnchor.constraint(equalTo: leadingAnchor),
            imageView.trailingAnchor.constraint(equalTo: trailingAnchor),
            imageView.topAnchor.constraint(equalTo: topAnchor),
            imageView.bottomAnchor.constraint(equalTo: bottomAnchor)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func setImage(_ image: UIImage?) {
        guard let image else {
            lastSourceImage = nil
            imageView.image = nil
            imageView.isHidden = true
            return
        }
        if image === lastSourceImage { return }
        lastSourceImage = image
        imageView.image = Self.trimmingTransparentMargins(image)
        imageView.isHidden = false
    }

    /// 官方车型库的 PNG 四周带大块透明留白，直接等比适配后车辆只占中间一小块。
    /// 这里裁掉全透明边缘（保留少量安全边距），让车辆铺满原有的右侧图片区，卡片布局不变。
    private static func trimmingTransparentMargins(_ image: UIImage) -> UIImage {
        guard let cg = image.cgImage else { return image }
        let width = cg.width, height = cg.height
        guard width > 1, height > 1 else { return image }
        let bytesPerPixel = 4
        let bytesPerRow = width * bytesPerPixel
        var pixels = [UInt8](repeating: 0, count: bytesPerRow * height)
        guard let context = CGContext(data: &pixels, width: width, height: height, bitsPerComponent: 8,
                                      bytesPerRow: bytesPerRow, space: CGColorSpaceCreateDeviceRGB(),
                                      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return image }
        context.draw(cg, in: CGRect(x: 0, y: 0, width: width, height: height))
        var minX = width, minY = height, maxX = -1, maxY = -1
        for y in 0..<height {
            let row = y * bytesPerRow
            for x in 0..<width where pixels[row + x * bytesPerPixel + 3] > 16 {
                if x < minX { minX = x }
                if x > maxX { maxX = x }
                if y < minY { minY = y }
                if y > maxY { maxY = y }
            }
        }
        guard maxX >= minX, maxY >= minY else { return image }
        // 已经铺满整张图（例如带背景的相册照片）时不裁剪。
        if minX == 0, minY == 0, maxX == width - 1, maxY == height - 1 { return image }
        let padX = max(3, Int(Double(width) * 0.015))
        let padY = max(3, Int(Double(height) * 0.015))
        let left = max(0, minX - padX), top = max(0, minY - padY)
        let right = min(width - 1, maxX + padX), bottom = min(height - 1, maxY + padY)
        let rect = CGRect(x: left, y: top, width: right - left + 1, height: bottom - top + 1)
        guard let cropped = cg.cropping(to: rect) else { return image }
        return UIImage(cgImage: cropped, scale: image.scale, orientation: image.imageOrientation)
    }
}

/// A left-aligned Wi-Fi preset row with a checkmark, title and detail line.
final class DashboardPresetRow: UIControl {
    private let checkView = UIImageView()
    private let titleLabel = UILabel()
    private let subtitleLabel = UILabel()
    private let isChosen: Bool

    init(title: String, subtitle: String, selected: Bool) {
        self.isChosen = selected
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        clipsToBounds = true
        layer.cornerRadius = 14
        layer.cornerCurve = .continuous
        backgroundColor = selected ? DashboardPalette.pillBackground : .clear

        checkView.image = UIImage(systemName: selected ? "checkmark.circle.fill" : "circle",
                                  withConfiguration: UIImage.SymbolConfiguration(pointSize: 20, weight: .medium))
        checkView.contentMode = .scaleAspectFit
        checkView.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.text = title
        titleLabel.font = .systemFont(ofSize: 15, weight: .semibold)
        titleLabel.textAlignment = .left
        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        titleLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        titleLabel.translatesAutoresizingMaskIntoConstraints = false
        subtitleLabel.text = subtitle
        subtitleLabel.font = .systemFont(ofSize: 12, weight: .regular)
        subtitleLabel.textAlignment = .left
        subtitleLabel.numberOfLines = 2
        subtitleLabel.lineBreakMode = .byTruncatingTail
        subtitleLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        subtitleLabel.textColor = DashboardPalette.secondaryText
        subtitleLabel.translatesAutoresizingMaskIntoConstraints = false

        let textStack = UIStackView(arrangedSubviews: [titleLabel, subtitleLabel])
        textStack.axis = .vertical
        textStack.alignment = .fill
        textStack.spacing = 2
        textStack.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        textStack.isUserInteractionEnabled = false
        textStack.translatesAutoresizingMaskIntoConstraints = false

        let stack = UIStackView(arrangedSubviews: [checkView, textStack])
        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 12
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(greaterThanOrEqualToConstant: 54),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 12),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -12),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: 7),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -7),
            checkView.widthAnchor.constraint(equalToConstant: 22),
            checkView.heightAnchor.constraint(equalToConstant: 22)
        ])
        isAccessibilityElement = true
        accessibilityLabel = "\(title)，\(subtitle)"
        accessibilityTraits = .button
        if selected { accessibilityTraits.insert(.selected) }
        refreshColors()
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.65 : 1 }
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        refreshColors()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        refreshColors()
    }

    private func refreshColors() {
        checkView.tintColor = isChosen ? DashboardPalette.accent : DashboardPalette.secondaryText
        titleLabel.textColor = isChosen ? DashboardPalette.accent : DashboardPalette.primaryText
        subtitleLabel.textColor = DashboardPalette.secondaryText
        backgroundColor = isChosen ? DashboardPalette.pillBackground : .clear
    }
}

/// A dashboard card row with icon, title, optional subtitle and a switch.
final class DashboardSwitchRow: UIView {
    let toggle = UISwitch()
    private let titleLabel = UILabel()
    private let subtitleLabel = UILabel()
    private let iconView = UIImageView()
    private var onToggle: ((Bool) -> Void)?

    init(title: String, subtitle: String? = nil, symbol: String, isOn: Bool, onToggle: @escaping (Bool) -> Void) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        self.onToggle = onToggle
        iconView.image = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 15, weight: .semibold))
        iconView.contentMode = .scaleAspectFit
        iconView.tintColor = DashboardPalette.accent
        iconView.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.text = title
        titleLabel.font = .systemFont(ofSize: 15, weight: .medium)
        titleLabel.textColor = DashboardPalette.primaryText
        titleLabel.numberOfLines = 0
        subtitleLabel.text = subtitle
        subtitleLabel.font = .systemFont(ofSize: 12, weight: .regular)
        subtitleLabel.textColor = DashboardPalette.secondaryText
        subtitleLabel.numberOfLines = 0
        subtitleLabel.isHidden = (subtitle ?? "").isEmpty
        let textStack = UIStackView(arrangedSubviews: [titleLabel, subtitleLabel])
        textStack.axis = .vertical
        textStack.spacing = 2
        textStack.isUserInteractionEnabled = false
        toggle.isOn = isOn
        toggle.onTintColor = DashboardPalette.accentStrong
        toggle.addTarget(self, action: #selector(changed), for: .valueChanged)
        let stack = UIStackView(arrangedSubviews: [iconView, textStack, toggle])
        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 10
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(greaterThanOrEqualToConstant: 52),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: 6),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -6),
            iconView.widthAnchor.constraint(equalToConstant: 20),
            iconView.heightAnchor.constraint(equalToConstant: 20)
        ])
        toggle.setContentHuggingPriority(.required, for: .horizontal)
        toggle.setContentCompressionResistancePriority(.required, for: .horizontal)
        accessibilityLabel = subtitle?.isEmpty == false ? "\(title)，\(subtitle!)" : title
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    @objc private func changed() { onToggle?(toggle.isOn) }

    func setOn(_ value: Bool) { toggle.setOn(value, animated: false) }
}

/// A tappable summary row inside a dashboard card (title + current value + chevron).
final class DashboardInfoRow: UIControl {
    let valueLabel = UILabel()
    private let titleLabel = UILabel()
    private let iconView = UIImageView()
    private let chevron = UIImageView(image: UIImage(systemName: "chevron.right",
        withConfiguration: UIImage.SymbolConfiguration(pointSize: 12, weight: .semibold)))

    init(title: String, symbol: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        iconView.image = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: 15, weight: .semibold))
        iconView.contentMode = .scaleAspectFit
        iconView.tintColor = DashboardPalette.accent
        iconView.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.text = title
        titleLabel.font = .systemFont(ofSize: 15, weight: .medium)
        titleLabel.textColor = DashboardPalette.secondaryText
        titleLabel.numberOfLines = 1
        titleLabel.lineBreakMode = .byTruncatingTail
        // 标题必须完整显示，不能被右侧长文本挤压/遮挡。
        titleLabel.setContentCompressionResistancePriority(.required, for: .horizontal)
        titleLabel.translatesAutoresizingMaskIntoConstraints = false
        valueLabel.font = .systemFont(ofSize: 15, weight: .semibold)
        valueLabel.textColor = DashboardPalette.primaryText
        valueLabel.textAlignment = .right
        valueLabel.numberOfLines = 2
        valueLabel.lineBreakMode = .byTruncatingTail
        // 多行标签不使用 adjustsFontSizeToFitWidth（该属性仅对单行可靠，多行会缩放异常导致文字重叠）。
        valueLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        valueLabel.translatesAutoresizingMaskIntoConstraints = false
        chevron.contentMode = .scaleAspectFit
        chevron.tintColor = DashboardPalette.tertiaryText
        chevron.translatesAutoresizingMaskIntoConstraints = false

        let stack = UIStackView(arrangedSubviews: [iconView, titleLabel, valueLabel, chevron])
        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 10
        stack.isUserInteractionEnabled = false
        stack.translatesAutoresizingMaskIntoConstraints = false
        addSubview(stack)
        NSLayoutConstraint.activate([
            heightAnchor.constraint(greaterThanOrEqualToConstant: 44),
            stack.leadingAnchor.constraint(equalTo: leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.topAnchor.constraint(equalTo: topAnchor, constant: 4),
            stack.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -4),
            iconView.widthAnchor.constraint(equalToConstant: 20),
            iconView.heightAnchor.constraint(equalToConstant: 20),
            chevron.widthAnchor.constraint(equalToConstant: 10)
        ])
        titleLabel.setContentHuggingPriority(.required, for: .horizontal)
        valueLabel.setContentHuggingPriority(.defaultLow, for: .horizontal)
        accessibilityTraits = .button
        isAccessibilityElement = true
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        let parts = [titleLabel.text, valueLabel.text].compactMap { $0 }.filter { !$0.isEmpty }
        accessibilityLabel = parts.joined(separator: "，")
    }

    override var isHighlighted: Bool {
        didSet { alpha = isHighlighted ? 0.65 : 1 }
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        refreshColors()
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        refreshColors()
    }

    private func refreshColors() {
        titleLabel.textColor = DashboardPalette.secondaryText
        valueLabel.textColor = DashboardPalette.primaryText
        iconView.tintColor = DashboardPalette.accent
        chevron.tintColor = DashboardPalette.tertiaryText
    }
}

// MARK: - Home vehicle profile (presentation only)

/// User-editable display information for the dashboard vehicle card. It is purely presentation
/// data; the actual CarPlay / instrument protocol settings are untouched.
struct DashboardVehicleProfile: Equatable {
    var brand: String
    var model: String
    var color: String
    var year: String
}

enum DashboardVehicleStore {
    private static let brandKey = "dashboardVehicleBrand"
    private static let modelKey = "dashboardVehicleModel"
    private static let colorKey = "dashboardVehicleColor"
    private static let yearKey = "dashboardVehicleYear"
    private static let imageKey = "dashboardVehicleImagePNG"

    static func profile(defaults: DashboardVehicleProfile) -> DashboardVehicleProfile {
        let store = UserDefaults.standard
        return DashboardVehicleProfile(
            brand: store.string(forKey: brandKey) ?? defaults.brand,
            model: store.string(forKey: modelKey) ?? defaults.model,
            color: store.string(forKey: colorKey) ?? defaults.color,
            year: store.string(forKey: yearKey) ?? defaults.year
        )
    }

    static func save(_ profile: DashboardVehicleProfile) {
        let store = UserDefaults.standard
        store.set(profile.brand, forKey: brandKey)
        store.set(profile.model, forKey: modelKey)
        store.set(profile.color, forKey: colorKey)
        store.set(profile.year, forKey: yearKey)
    }

    static func reset() {
        let store = UserDefaults.standard
        [brandKey, modelKey, colorKey, yearKey].forEach { store.removeObject(forKey: $0) }
        VehicleCatalogSelectionStore.clear()
    }

    static var customImage: UIImage? {
        guard let data = UserDefaults.standard.data(forKey: imageKey) else { return nil }
        return UIImage(data: data)
    }

    static func saveCustomImage(_ image: UIImage?) {
        let store = UserDefaults.standard
        // A photo from the album replaces a pick from the official catalog.
        VehicleCatalogSelectionStore.clear()
        guard let image else {
            store.removeObject(forKey: imageKey)
            return
        }
        let maxSide: CGFloat = 1000
        let scale = min(1, maxSide / max(image.size.width, image.size.height))
        let target = CGSize(width: max(1, image.size.width * scale), height: max(1, image.size.height * scale))
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = false
        let png = UIGraphicsImageRenderer(size: target, format: format).pngData { _ in
            image.draw(in: CGRect(origin: .zero, size: target))
        }
        store.set(png, forKey: imageKey)
    }

    /// Official catalog pick takes priority over an album photo; see VehicleCatalogSelectionStore.
    static var heroImage: UIImage? { VehicleCatalogSelectionStore.heroImage }
}
