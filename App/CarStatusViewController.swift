import Combine
import UIKit
#if SWIFT_PACKAGE
import TDSCarKitCore
#endif

// MARK: - 车况数据（本机手动记录 + BLE 实时合并；无数据一律 --，与 Android CarStatusStore v2 口径一致）

struct CarRefuelRecord: Equatable {
    var date: String = ""
    var grade: String = ""
    var liters: Double = 0
    /// 加油时总里程（km）；0 = 未填
    var odometerKm: Int = 0
}

struct CarStatusData {
    /// 仅当车型无官方油箱容量（非三阳/未知车型）时的手动兜底；0 = 未设置
    var tankLiters: Double = 0
    /// 手动总里程；0 = 未填
    var totalKm: Int = 0
    /// 手动下次保养里程；0 = 未设置
    var maintenanceNextKm: Int = 0
    /// 加油记录，最新在前，最多 10 条
    var refuels: [CarRefuelRecord] = []
    var updatedAt: Double = 0

    var lastRefuel: CarRefuelRecord? { refuels.first }

    /// 两次加满法：本次加油量 ÷ (本次总里程 − 上次总里程) × 100；不足两次或里程差 < 30 km 返回 nil。
    var computedAvgConsumption: Double? {
        guard refuels.count >= 2 else { return nil }
        let latest = refuels[0], prev = refuels[1]
        guard latest.liters > 0, latest.odometerKm > 0, prev.odometerKm > 0 else { return nil }
        let delta = latest.odometerKm - prev.odometerKm
        guard delta >= 30 else { return nil }
        return latest.liters / Double(delta) * 100
    }

    static func trimNumber(_ value: Double) -> String {
        let s = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), value)
        return s.trimmingCharacters(in: CharacterSet(charactersIn: "0")).trimmingCharacters(in: CharacterSet(charactersIn: "."))
    }

    /// 按三阳官网参数映射首页目录所选车型的油箱容量（L，与 Android fuelTankForCatalog 一致）；未命中/非三阳返回 nil。
    static func fuelTankLiters(catalogModelId: String?, catalogName: String?) -> Double? {
        let key = ((catalogModelId ?? "") + " " + (catalogName ?? "")).uppercased()
        guard !key.trimmingCharacters(in: .whitespaces).isEmpty else { return nil }
        if key.contains("HUSKY") && key.contains("150") { return key.contains("26") ? 15.2 : 15 }
        if key.contains("HUSKY") && key.contains("300") { return 16 }
        if key.contains("JOYMAX") || key.contains("九妹") { return 12 }
        if (key.contains("CRUISYM") || key.contains("巡弋")) && key.contains("250") { return 12 }
        if (key.contains("CRUISYM") || key.contains("巡弋")) && key.contains("400") { return 14.5 }
        if key.contains("FIDDLE") || key.contains("飞度") { return 7 }
        if key.contains("DRG") { return 7.3 }
        return nil
    }
}

enum CarStatusStore {
    private static let key = "car_status_record_v2"

    static func load() -> CarStatusData {
        guard let raw = UserDefaults.standard.string(forKey: key),
              let data = raw.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return CarStatusData()
        }
        var result = CarStatusData()
        result.tankLiters = (obj["tankLiters"] as? NSNumber)?.doubleValue ?? 0
        result.totalKm = (obj["totalKm"] as? NSNumber)?.intValue ?? 0
        result.maintenanceNextKm = (obj["maintenanceNextKm"] as? NSNumber)?.intValue ?? 0
        result.updatedAt = (obj["updatedAt"] as? NSNumber)?.doubleValue ?? 0
        if let list = obj["refuels"] as? [[String: Any]] {
            result.refuels = Array(list.map { r in
                CarRefuelRecord(
                    date: r["date"] as? String ?? "",
                    grade: r["grade"] as? String ?? "",
                    liters: (r["liters"] as? NSNumber)?.doubleValue ?? 0,
                    odometerKm: (r["odometerKm"] as? NSNumber)?.intValue ?? 0
                )
            }.prefix(10))
        }
        return result
    }

    static func save(_ data: CarStatusData) {
        let refuels: [[String: Any]] = data.refuels.map {
            ["date": $0.date, "grade": $0.grade, "liters": $0.liters, "odometerKm": $0.odometerKm]
        }
        let obj: [String: Any] = [
            "tankLiters": data.tankLiters, "totalKm": data.totalKm,
            "maintenanceNextKm": data.maintenanceNextKm,
            "refuels": refuels, "updatedAt": data.updatedAt
        ]
        guard let json = try? JSONSerialization.data(withJSONObject: obj),
              let raw = String(data: json, encoding: .utf8) else { return }
        UserDefaults.standard.set(raw, forKey: key)
    }
}

// MARK: - 自定义视图

/// 油量环形进度（右侧 96pt 圆环 + 内圈百分比）。
private final class FuelRingView: UIView {
    private let track = CAShapeLayer()
    private let fill = CAShapeLayer()
    private let inner = UIView()
    private let percentLabel = UILabel()
    private let captionLabel = UILabel()
    private var percent: Int?

    override init(frame: CGRect) {
        super.init(frame: frame)
        translatesAutoresizingMaskIntoConstraints = false
        track.fillColor = nil
        track.lineWidth = 9
        layer.addSublayer(track)
        fill.fillColor = nil
        fill.lineWidth = 9
        fill.lineCap = .round
        fill.strokeEnd = 0
        layer.addSublayer(fill)

        inner.translatesAutoresizingMaskIntoConstraints = false
        inner.layer.cornerRadius = 39
        inner.layer.cornerCurve = .continuous
        inner.clipsToBounds = true
        addSubview(inner)
        percentLabel.font = .systemFont(ofSize: 19, weight: .heavy)
        percentLabel.textAlignment = .center
        percentLabel.translatesAutoresizingMaskIntoConstraints = false
        inner.addSubview(percentLabel)
        captionLabel.text = CWL("油量")
        captionLabel.font = .systemFont(ofSize: 8.5, weight: .bold)
        captionLabel.textAlignment = .center
        captionLabel.translatesAutoresizingMaskIntoConstraints = false
        inner.addSubview(captionLabel)
        NSLayoutConstraint.activate([
            widthAnchor.constraint(equalToConstant: 96),
            heightAnchor.constraint(equalToConstant: 96),
            inner.centerXAnchor.constraint(equalTo: centerXAnchor),
            inner.centerYAnchor.constraint(equalTo: centerYAnchor),
            inner.widthAnchor.constraint(equalToConstant: 78),
            inner.heightAnchor.constraint(equalToConstant: 78),
            percentLabel.centerXAnchor.constraint(equalTo: inner.centerXAnchor),
            percentLabel.topAnchor.constraint(equalTo: inner.topAnchor, constant: 21),
            captionLabel.centerXAnchor.constraint(equalTo: inner.centerXAnchor),
            captionLabel.topAnchor.constraint(equalTo: percentLabel.bottomAnchor, constant: 1)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func layoutSubviews() {
        super.layoutSubviews()
        let rect = bounds.insetBy(dx: 6.5, dy: 6.5)
        let path = UIBezierPath(arcCenter: CGPoint(x: bounds.midX, y: bounds.midY),
                                radius: rect.width / 2,
                                startAngle: -.pi / 2, endAngle: 1.5 * .pi, clockwise: true).cgPath
        track.frame = bounds
        fill.frame = bounds
        track.path = path
        fill.path = path
    }

    func update(percent: Int?, trait: UITraitCollection, dark: Bool) {
        self.percent = percent
        percentLabel.text = percent.map { "\($0)%" } ?? "--%"
        percentLabel.textColor = DashboardPalette.primaryText.resolvedColor(with: trait)
        captionLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
        track.strokeColor = (dark ? UIColor(white: 1, alpha: 0.12) : UIColor(red: 0.16, green: 0.24, blue: 0.39, alpha: 0.12)).cgColor
        fill.strokeColor = DashboardPalette.accent.resolvedColor(with: trait).cgColor
        inner.backgroundColor = (dark ? UIColor(red: 0.16, green: 0.20, blue: 0.26, alpha: 1)
            : UIColor(red: 0.96, green: 0.98, blue: 1, alpha: 1))
        fill.strokeEnd = CGFloat(min(100, max(0, percent ?? 0))) / 100
    }
}

/// 三格数据卡（总里程 / 平均油耗 / 本月里程）。
private final class StatCardView: UIView {
    private let capLabel = UILabel()
    private let valueLabel = UILabel()
    private let unitLabel = UILabel()
    private let subLabel = UILabel()
    private let editIcon = UIImageView()
    var onTap: (() -> Void)?

    init(title: String, unit: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        layer.cornerRadius = 18
        layer.cornerCurve = .continuous
        layer.borderWidth = 1
        heightAnchor.constraint(equalToConstant: 82).isActive = true

        capLabel.text = title
        capLabel.font = .systemFont(ofSize: 9, weight: .bold)
        capLabel.textColor = DashboardPalette.secondaryText
        valueLabel.font = .systemFont(ofSize: 18, weight: .heavy)
        valueLabel.textColor = DashboardPalette.primaryText
        valueLabel.adjustsFontSizeToFitWidth = true
        valueLabel.minimumScaleFactor = 0.65
        unitLabel.text = unit
        unitLabel.font = .systemFont(ofSize: 8.5, weight: .bold)
        unitLabel.textColor = DashboardPalette.primaryText
        unitLabel.setContentCompressionResistancePriority(.required, for: .horizontal)
        subLabel.font = .systemFont(ofSize: 8.5, weight: .semibold)
        subLabel.textColor = DashboardPalette.tertiaryText
        subLabel.numberOfLines = 1
        editIcon.image = UIImage(systemName: "pencil")
        editIcon.tintColor = DashboardPalette.accent
        editIcon.contentMode = .scaleAspectFit
        editIcon.translatesAutoresizingMaskIntoConstraints = false
        editIcon.widthAnchor.constraint(equalToConstant: 10).isActive = true
        editIcon.heightAnchor.constraint(equalToConstant: 10).isActive = true
        editIcon.isHidden = true

        let valueRow = UIStackView(arrangedSubviews: [valueLabel, unitLabel])
        valueRow.axis = .horizontal
        valueRow.alignment = .lastBaseline
        valueRow.spacing = 2
        let subRow = UIStackView(arrangedSubviews: [subLabel, editIcon])
        subRow.axis = .horizontal
        subRow.alignment = .center
        subRow.spacing = 3
        let col = UIStackView(arrangedSubviews: [capLabel, valueRow, subRow])
        col.axis = .vertical
        col.alignment = .leading
        col.spacing = 2
        col.translatesAutoresizingMaskIntoConstraints = false
        addSubview(col)
        NSLayoutConstraint.activate([
            col.topAnchor.constraint(equalTo: topAnchor, constant: 10),
            col.leadingAnchor.constraint(equalTo: leadingAnchor, constant: 11),
            col.trailingAnchor.constraint(lessThanOrEqualTo: trailingAnchor, constant: -6)
        ])
        let tap = UITapGestureRecognizer(target: self, action: #selector(handleTap))
        addGestureRecognizer(tap)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    @objc private func handleTap() { onTap?() }

    func update(value: String, sub: String, editable: Bool, showEditIcon: Bool,
                trait: UITraitCollection, dark: Bool) {
        valueLabel.text = value
        subLabel.text = sub
        subLabel.textColor = editable ? DashboardPalette.accent.resolvedColor(with: trait)
            : DashboardPalette.tertiaryText.resolvedColor(with: trait)
        editIcon.isHidden = !showEditIcon
        layer.borderColor = (editable
            ? (dark ? UIColor(red: 0.54, green: 0.70, blue: 1, alpha: 0.48) : UIColor(red: 0.15, green: 0.32, blue: 0.88, alpha: 0.5))
            : DashboardPalette.cardBorder.resolvedColor(with: trait)).cgColor
    }
}

/// 记录行（上次加油 / 保养提醒）：图标 + 标题 + 值 + 右侧小胶囊操作。
private final class RecordRowView: UIView {
    private let iconView = UIImageView()
    private let iconBox = UIView()
    private let titleLabel = UILabel()
    private let valueLabel = UILabel()
    private let pillLabel = UILabel()
    var onTap: (() -> Void)?

    init(icon: String, tint: UIColor, iconBg: UIColor, title: String) {
        super.init(frame: .zero)
        translatesAutoresizingMaskIntoConstraints = false
        heightAnchor.constraint(equalToConstant: 37).isActive = true
        iconBox.translatesAutoresizingMaskIntoConstraints = false
        iconBox.layer.cornerRadius = 9
        iconBox.layer.cornerCurve = .continuous
        iconBox.backgroundColor = iconBg
        iconView.translatesAutoresizingMaskIntoConstraints = false
        iconView.image = UIImage(systemName: icon)
        iconView.tintColor = tint
        iconView.contentMode = .scaleAspectFit
        iconBox.addSubview(iconView)
        addSubview(iconBox)

        titleLabel.text = title
        titleLabel.font = .systemFont(ofSize: 10.5, weight: .bold)
        titleLabel.textColor = DashboardPalette.primaryText
        titleLabel.translatesAutoresizingMaskIntoConstraints = false
        titleLabel.setContentHuggingPriority(.required, for: .horizontal)
        addSubview(titleLabel)

        valueLabel.font = .systemFont(ofSize: 10, weight: .bold)
        valueLabel.translatesAutoresizingMaskIntoConstraints = false
        valueLabel.textAlignment = .right
        valueLabel.adjustsFontSizeToFitWidth = true
        valueLabel.minimumScaleFactor = 0.75
        addSubview(valueLabel)

        pillLabel.font = .systemFont(ofSize: 8.5, weight: .heavy)
        pillLabel.textAlignment = .center
        pillLabel.translatesAutoresizingMaskIntoConstraints = false
        pillLabel.layer.borderWidth = 1
        pillLabel.layer.cornerRadius = 7
        pillLabel.clipsToBounds = true
        addSubview(pillLabel)

        NSLayoutConstraint.activate([
            iconBox.leadingAnchor.constraint(equalTo: leadingAnchor),
            iconBox.centerYAnchor.constraint(equalTo: centerYAnchor),
            iconBox.widthAnchor.constraint(equalToConstant: 24),
            iconBox.heightAnchor.constraint(equalToConstant: 24),
            iconView.centerXAnchor.constraint(equalTo: iconBox.centerXAnchor),
            iconView.centerYAnchor.constraint(equalTo: iconBox.centerYAnchor),
            iconView.widthAnchor.constraint(equalToConstant: 13),
            iconView.heightAnchor.constraint(equalToConstant: 13),
            titleLabel.leadingAnchor.constraint(equalTo: iconBox.trailingAnchor, constant: 8),
            titleLabel.centerYAnchor.constraint(equalTo: centerYAnchor),
            valueLabel.leadingAnchor.constraint(greaterThanOrEqualTo: titleLabel.trailingAnchor, constant: 8),
            valueLabel.centerYAnchor.constraint(equalTo: centerYAnchor),
            pillLabel.leadingAnchor.constraint(equalTo: valueLabel.trailingAnchor, constant: 6),
            pillLabel.trailingAnchor.constraint(equalTo: trailingAnchor),
            pillLabel.centerYAnchor.constraint(equalTo: centerYAnchor),
            pillLabel.widthAnchor.constraint(greaterThanOrEqualToConstant: 32),
            pillLabel.heightAnchor.constraint(equalToConstant: 15)
        ])
        let tap = UITapGestureRecognizer(target: self, action: #selector(handleTap))
        addGestureRecognizer(tap)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    @objc private func handleTap() { onTap?() }

    func update(value: String, muted: Bool, pill: String?, trait: UITraitCollection) {
        valueLabel.text = value
        valueLabel.textColor = (muted ? DashboardPalette.secondaryText : DashboardPalette.primaryText).resolvedColor(with: trait)
        if let pill {
            pillLabel.isHidden = false
            pillLabel.text = pill
            let accent = DashboardPalette.accent.resolvedColor(with: trait)
            pillLabel.textColor = accent
            pillLabel.layer.borderColor = accent.withAlphaComponent(0.45).cgColor
        } else {
            pillLabel.isHidden = true
        }
    }
}

// MARK: - 车况页

final class CarStatusViewController: UIViewController {
    private let officialTankLiters: Double?
    private var data = CarStatusStore.load()
    private let gradient = CAGradientLayer()
    private let nav = UIView()
    private let scroll = UIScrollView()
    private let stack = UIStackView()
    private let banner = UIView()
    private let bannerDot = UIView()
    private let bannerLabel = UILabel()
    private let bannerActions = UIStackView()
    private let fuelCard = UIView()
    private let fuelNumberLabel = UILabel()
    private let fuelSubLabel = UILabel()
    private let rangePill = UIView()
    private let rangeLabel = UILabel()
    private let ring = FuelRingView()
    private let totalCard = StatCardView(title: CWL("总里程"), unit: "km")
    private let avgCard = StatCardView(title: CWL("平均油耗"), unit: "L/100km")
    private let monthCard = StatCardView(title: CWL("本月里程"), unit: "km")
    private let liveCard = UIView()
    private var liveValueLabels: [UILabel] = []
    private let chartCard = UIView()
    private let recordsCard = UIView()
    private let lastRefuelRow = RecordRowView(icon: "fuelpump.fill", tint: .systemBlue,
                                              iconBg: UIColor.systemBlue.withAlphaComponent(0.16), title: CWL("上次加油"))
    private let maintenanceRow = RecordRowView(icon: "checkmark.shield.fill", tint: .systemGreen,
                                               iconBg: UIColor.systemGreen.withAlphaComponent(0.16), title: CWL("保养提醒"))
    private let footerLabel = UILabel()
    private let van = SYMVanBLEConnection()
    private var vanCancellable: Set<AnyCancellable> = []

    init(tankLiters: Double? = nil) {
        self.officialTankLiters = tankLiters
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
        van.$state
            .receive(on: RunLoop.main)
            .sink { [weak self] _ in self?.render() }
            .store(in: &vanCancellable)
        render()
        van.autoStart()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        navigationController?.setNavigationBarHidden(true, animated: false)
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if isMovingFromParent || navigationController?.isBeingDismissed == true {
            van.stop()
        }
    }

    override var preferredStatusBarStyle: UIStatusBarStyle {
        traitCollection.userInterfaceStyle == .dark ? .lightContent : .default
    }

    override func traitCollectionDidChange(_ previousTraitCollection: UITraitCollection?) {
        super.traitCollectionDidChange(previousTraitCollection)
        applyTraitColors()
        render()
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        gradient.frame = view.bounds
    }

    private func applyTraitColors() {
        let trait = traitCollection
        let dark = trait.userInterfaceStyle == .dark
        gradient.colors = [DashboardPalette.backgroundTop.resolvedColor(with: trait).cgColor,
                           DashboardPalette.backgroundBottom.resolvedColor(with: trait).cgColor]
        for card in [fuelCard, liveCard, chartCard, recordsCard, totalCard, avgCard, monthCard] {
            card.backgroundColor = dark ? UIColor(red: 0.11, green: 0.14, blue: 0.19, alpha: 0.94)
                : UIColor.white.withAlphaComponent(0.92)
            card.layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: trait).cgColor
            card.layer.borderWidth = 1
        }
        banner.backgroundColor = dark ? UIColor(red: 1, green: 0.81, blue: 0.48, alpha: 0.08)
            : UIColor(red: 0.95, green: 0.70, blue: 0.24, alpha: 0.14)
        banner.layer.borderColor = (dark ? UIColor(red: 1, green: 0.81, blue: 0.48, alpha: 0.24)
            : UIColor(red: 0.88, green: 0.63, blue: 0.19, alpha: 0.4)).cgColor
        bannerDot.backgroundColor = dark ? UIColor(red: 1, green: 0.81, blue: 0.48, alpha: 1)
            : UIColor(red: 0.82, green: 0.54, blue: 0, alpha: 1)
        bannerLabel.textColor = dark ? UIColor(red: 0.94, green: 0.84, blue: 0.64, alpha: 1)
            : UIColor(red: 0.48, green: 0.32, blue: 0, alpha: 1)
        footerLabel.textColor = DashboardPalette.tertiaryText.resolvedColor(with: trait)
        fuelNumberLabel.textColor = DashboardPalette.primaryText.resolvedColor(with: trait)
        fuelSubLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
        rangeLabel.textColor = DashboardPalette.accent.resolvedColor(with: trait)
        rangePill.backgroundColor = DashboardPalette.accent.resolvedColor(with: trait).withAlphaComponent(0.14)
    }

    private func buildNav() {
        nav.translatesAutoresizingMaskIntoConstraints = false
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
        title.text = CWL("车况")
        title.font = .systemFont(ofSize: 17, weight: .bold)
        title.textColor = DashboardPalette.primaryText
        title.textAlignment = .center
        nav.addSubview(title)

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
            title.centerYAnchor.constraint(equalTo: nav.centerYAnchor)
        ])
    }

    private func buildBody() {
        scroll.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(scroll)
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.axis = .vertical
        stack.spacing = 10
        scroll.addSubview(stack)
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: nav.bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            scroll.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            stack.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 4),
            stack.leadingAnchor.constraint(equalTo: scroll.frameLayoutGuide.leadingAnchor, constant: 18),
            stack.trailingAnchor.constraint(equalTo: scroll.frameLayoutGuide.trailingAnchor, constant: -18),
            stack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -16),
            stack.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -36)
        ])

        buildBanner()
        stack.addArrangedSubview(banner)
        stack.setCustomSpacing(8, after: banner)

        buildFuelCard()
        stack.addArrangedSubview(fuelCard)

        let statsRow = UIStackView(arrangedSubviews: [totalCard, avgCard, monthCard])
        statsRow.axis = .horizontal
        statsRow.spacing = 8
        statsRow.distribution = .fillEqually
        totalCard.onTap = { [weak self] in self?.openTotalEditor() }
        stack.addArrangedSubview(statsRow)

        buildLiveCard()
        stack.addArrangedSubview(liveCard)
        liveCard.isHidden = true

        buildChartCard()
        stack.addArrangedSubview(chartCard)

        buildRecordsCard()
        stack.addArrangedSubview(recordsCard)

        footerLabel.translatesAutoresizingMaskIntoConstraints = false
        footerLabel.font = .systemFont(ofSize: 9.5, weight: .semibold)
        footerLabel.textAlignment = .center
        stack.addArrangedSubview(footerLabel)
        stack.setCustomSpacing(8, after: recordsCard)
    }

    private func buildBanner() {
        banner.translatesAutoresizingMaskIntoConstraints = false
        banner.layer.cornerRadius = 17
        banner.layer.cornerCurve = .continuous
        banner.layer.borderWidth = 1
        banner.heightAnchor.constraint(equalToConstant: 34).isActive = true

        bannerDot.translatesAutoresizingMaskIntoConstraints = false
        bannerDot.layer.cornerRadius = 3.5
        banner.addSubview(bannerDot)

        bannerLabel.translatesAutoresizingMaskIntoConstraints = false
        bannerLabel.font = .systemFont(ofSize: 10.5, weight: .bold)
        bannerLabel.adjustsFontSizeToFitWidth = true
        bannerLabel.minimumScaleFactor = 0.8
        banner.addSubview(bannerLabel)

        bannerActions.translatesAutoresizingMaskIntoConstraints = false
        bannerActions.axis = .horizontal
        bannerActions.spacing = 4
        banner.addSubview(bannerActions)

        NSLayoutConstraint.activate([
            bannerDot.leadingAnchor.constraint(equalTo: banner.leadingAnchor, constant: 12),
            bannerDot.centerYAnchor.constraint(equalTo: banner.centerYAnchor),
            bannerDot.widthAnchor.constraint(equalToConstant: 7),
            bannerDot.heightAnchor.constraint(equalToConstant: 7),
            bannerLabel.leadingAnchor.constraint(equalTo: bannerDot.trailingAnchor, constant: 7),
            bannerLabel.centerYAnchor.constraint(equalTo: banner.centerYAnchor),
            bannerActions.leadingAnchor.constraint(equalTo: bannerLabel.trailingAnchor, constant: 6),
            bannerActions.trailingAnchor.constraint(equalTo: banner.trailingAnchor, constant: -8),
            bannerActions.centerYAnchor.constraint(equalTo: banner.centerYAnchor),
            bannerLabel.trailingAnchor.constraint(lessThanOrEqualTo: bannerActions.leadingAnchor, constant: -6)
        ])
        bannerLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
    }

    private func buildFuelCard() {
        fuelCard.layer.cornerRadius = 22
        fuelCard.layer.cornerCurve = .continuous
        fuelCard.addSubview(ring)
        let title = UILabel()
        title.translatesAutoresizingMaskIntoConstraints = false
        title.text = CWL("剩余油量")
        title.font = .systemFont(ofSize: 10, weight: .bold)
        title.textColor = DashboardPalette.secondaryText
        fuelCard.addSubview(title)

        fuelNumberLabel.translatesAutoresizingMaskIntoConstraints = false
        fuelNumberLabel.font = .systemFont(ofSize: 34, weight: .heavy)
        fuelCard.addSubview(fuelNumberLabel)
        let unit = UILabel()
        unit.translatesAutoresizingMaskIntoConstraints = false
        unit.text = "L"
        unit.font = .systemFont(ofSize: 12, weight: .heavy)
        unit.textColor = DashboardPalette.primaryText
        fuelCard.addSubview(unit)

        fuelSubLabel.translatesAutoresizingMaskIntoConstraints = false
        fuelSubLabel.font = .systemFont(ofSize: 9.5, weight: .semibold)
        fuelSubLabel.numberOfLines = 1
        fuelSubLabel.adjustsFontSizeToFitWidth = true
        fuelSubLabel.minimumScaleFactor = 0.8
        fuelCard.addSubview(fuelSubLabel)

        rangePill.translatesAutoresizingMaskIntoConstraints = false
        rangePill.layer.cornerRadius = 12
        rangePill.layer.cornerCurve = .continuous
        fuelCard.addSubview(rangePill)
        let gauge = UIImageView(image: UIImage(systemName: "gauge"))
        gauge.translatesAutoresizingMaskIntoConstraints = false
        gauge.tintColor = DashboardPalette.accent
        gauge.contentMode = .scaleAspectFit
        rangePill.addSubview(gauge)
        rangeLabel.translatesAutoresizingMaskIntoConstraints = false
        rangeLabel.font = .systemFont(ofSize: 10, weight: .bold)
        rangePill.addSubview(rangeLabel)

        NSLayoutConstraint.activate([
            fuelCard.heightAnchor.constraint(equalToConstant: 132),
            ring.trailingAnchor.constraint(equalTo: fuelCard.trailingAnchor, constant: -14),
            ring.centerYAnchor.constraint(equalTo: fuelCard.centerYAnchor),
            title.topAnchor.constraint(equalTo: fuelCard.topAnchor, constant: 18),
            title.leadingAnchor.constraint(equalTo: fuelCard.leadingAnchor, constant: 16),
            fuelNumberLabel.topAnchor.constraint(equalTo: title.bottomAnchor, constant: 2),
            fuelNumberLabel.leadingAnchor.constraint(equalTo: title.leadingAnchor),
            unit.leadingAnchor.constraint(equalTo: fuelNumberLabel.trailingAnchor, constant: 3),
            unit.lastBaselineAnchor.constraint(equalTo: fuelNumberLabel.lastBaselineAnchor),
            unit.trailingAnchor.constraint(lessThanOrEqualTo: ring.leadingAnchor, constant: -6),
            fuelSubLabel.topAnchor.constraint(equalTo: fuelNumberLabel.bottomAnchor, constant: 2),
            fuelSubLabel.leadingAnchor.constraint(equalTo: title.leadingAnchor),
            fuelSubLabel.trailingAnchor.constraint(lessThanOrEqualTo: ring.leadingAnchor, constant: -8),
            rangePill.topAnchor.constraint(equalTo: fuelSubLabel.bottomAnchor, constant: 8),
            rangePill.leadingAnchor.constraint(equalTo: title.leadingAnchor),
            rangePill.heightAnchor.constraint(equalToConstant: 24),
            rangePill.trailingAnchor.constraint(lessThanOrEqualTo: ring.leadingAnchor, constant: -6),
            gauge.leadingAnchor.constraint(equalTo: rangePill.leadingAnchor, constant: 9),
            gauge.centerYAnchor.constraint(equalTo: rangePill.centerYAnchor),
            gauge.widthAnchor.constraint(equalToConstant: 12),
            gauge.heightAnchor.constraint(equalToConstant: 12),
            rangeLabel.leadingAnchor.constraint(equalTo: gauge.trailingAnchor, constant: 4),
            rangeLabel.trailingAnchor.constraint(equalTo: rangePill.trailingAnchor, constant: -9),
            rangeLabel.centerYAnchor.constraint(equalTo: rangePill.centerYAnchor)
        ])
        let tap = UITapGestureRecognizer(target: self, action: #selector(fuelCardTapped))
        fuelCard.addGestureRecognizer(tap)
    }

    @objc private func fuelCardTapped() {
        if officialTankLiters == nil { openTankEditor() }
    }

    /// 实时车况小卡：水温 / 电压 / 小计里程 / 故障 / 胎压，仅 BLE fresh 时显示。
    private func buildLiveCard() {
        liveCard.layer.cornerRadius = 20
        liveCard.layer.cornerCurve = .continuous
        liveCard.heightAnchor.constraint(equalToConstant: 82).isActive = true
        let title = UILabel()
        title.translatesAutoresizingMaskIntoConstraints = false
        title.text = CWL("实时车况")
        title.font = .systemFont(ofSize: 11, weight: .heavy)
        title.textColor = DashboardPalette.primaryText
        liveCard.addSubview(title)
        let badge = UILabel()
        badge.translatesAutoresizingMaskIntoConstraints = false
        badge.text = "BLE 实时"
        badge.font = .systemFont(ofSize: 8, weight: .heavy)
        badge.textColor = DashboardPalette.statusGreen
        badge.backgroundColor = DashboardPalette.statusGreen.withAlphaComponent(0.16)
        badge.textAlignment = .center
        badge.layer.cornerRadius = 8
        badge.layer.masksToBounds = true
        liveCard.addSubview(badge)
        let row = UIStackView()
        row.translatesAutoresizingMaskIntoConstraints = false
        row.axis = .horizontal
        row.distribution = .fillEqually
        row.alignment = .top
        for t in [CWL("水温"), CWL("电压"), CWL("小计里程"), CWL("故障"), CWL("胎压")] {
            let col = UIStackView()
            col.axis = .vertical
            col.alignment = .leading
            col.spacing = 3
            let cap = UILabel()
            cap.text = t
            cap.font = .systemFont(ofSize: 9, weight: .semibold)
            cap.textColor = DashboardPalette.secondaryText
            let val = UILabel()
            val.text = "—"
            val.font = .systemFont(ofSize: 12, weight: .heavy)
            val.textColor = DashboardPalette.primaryText
            val.adjustsFontSizeToFitWidth = true
            val.minimumScaleFactor = 0.6
            liveValueLabels.append(val)
            col.addArrangedSubview(cap)
            col.addArrangedSubview(val)
            row.addArrangedSubview(col)
        }
        liveCard.addSubview(row)
        NSLayoutConstraint.activate([
            title.topAnchor.constraint(equalTo: liveCard.topAnchor, constant: 12),
            title.leadingAnchor.constraint(equalTo: liveCard.leadingAnchor, constant: 14),
            badge.centerYAnchor.constraint(equalTo: title.centerYAnchor),
            badge.trailingAnchor.constraint(equalTo: liveCard.trailingAnchor, constant: -14),
            badge.widthAnchor.constraint(equalToConstant: 52),
            badge.heightAnchor.constraint(equalToConstant: 16),
            row.topAnchor.constraint(equalTo: title.bottomAnchor, constant: 9),
            row.leadingAnchor.constraint(equalTo: liveCard.leadingAnchor, constant: 14),
            row.trailingAnchor.constraint(equalTo: liveCard.trailingAnchor, constant: -12)
        ])
    }

    private func buildChartCard() {
        chartCard.layer.cornerRadius = 22
        chartCard.layer.cornerCurve = .continuous
        chartCard.heightAnchor.constraint(equalToConstant: 104).isActive = true
        let title = UILabel()
        title.translatesAutoresizingMaskIntoConstraints = false
        title.text = CWL("近 7 天油耗")
        title.font = .systemFont(ofSize: 11, weight: .heavy)
        title.textColor = DashboardPalette.primaryText
        chartCard.addSubview(title)
        let unit = UILabel()
        unit.translatesAutoresizingMaskIntoConstraints = false
        unit.text = "L/100km"
        unit.font = .systemFont(ofSize: 9, weight: .bold)
        unit.textColor = DashboardPalette.secondaryText
        chartCard.addSubview(unit)
        let emptyTitle = UILabel()
        emptyTitle.translatesAutoresizingMaskIntoConstraints = false
        emptyTitle.text = CWL("暂无数据")
        emptyTitle.font = .systemFont(ofSize: 10.5, weight: .bold)
        emptyTitle.textColor = DashboardPalette.secondaryText
        emptyTitle.textAlignment = .center
        chartCard.addSubview(emptyTitle)
        let emptySub = UILabel()
        emptySub.translatesAutoresizingMaskIntoConstraints = false
        emptySub.text = CWL("车机不上报每日油耗")
        emptySub.font = .systemFont(ofSize: 9, weight: .semibold)
        emptySub.textColor = DashboardPalette.tertiaryText
        emptySub.textAlignment = .center
        chartCard.addSubview(emptySub)
        NSLayoutConstraint.activate([
            title.topAnchor.constraint(equalTo: chartCard.topAnchor, constant: 13),
            title.leadingAnchor.constraint(equalTo: chartCard.leadingAnchor, constant: 16),
            unit.centerYAnchor.constraint(equalTo: title.centerYAnchor),
            unit.trailingAnchor.constraint(equalTo: chartCard.trailingAnchor, constant: -16),
            emptyTitle.centerXAnchor.constraint(equalTo: chartCard.centerXAnchor),
            emptyTitle.centerYAnchor.constraint(equalTo: chartCard.centerYAnchor, constant: 10),
            emptySub.centerXAnchor.constraint(equalTo: chartCard.centerXAnchor),
            emptySub.topAnchor.constraint(equalTo: emptyTitle.bottomAnchor, constant: 3)
        ])
    }

    private func buildRecordsCard() {
        recordsCard.layer.cornerRadius = 22
        recordsCard.layer.cornerCurve = .continuous
        recordsCard.heightAnchor.constraint(equalToConstant: 76).isActive = true
        lastRefuelRow.onTap = { [weak self] in self?.openRefuelEditor() }
        maintenanceRow.onTap = { [weak self] in self?.openMaintenanceEditor() }
        let divider = UIView()
        divider.translatesAutoresizingMaskIntoConstraints = false
        divider.backgroundColor = UIColor.label.withAlphaComponent(0.08)
        let col = UIStackView(arrangedSubviews: [lastRefuelRow, divider, maintenanceRow])
        col.axis = .vertical
        col.translatesAutoresizingMaskIntoConstraints = false
        recordsCard.addSubview(col)
        NSLayoutConstraint.activate([
            col.leadingAnchor.constraint(equalTo: recordsCard.leadingAnchor, constant: 14),
            col.trailingAnchor.constraint(equalTo: recordsCard.trailingAnchor, constant: -14),
            col.centerYAnchor.constraint(equalTo: recordsCard.centerYAnchor),
            divider.heightAnchor.constraint(equalToConstant: 1)
        ])
    }

    // MARK: 渲染

    private struct Display {
        let tank: Double
        let fuelLiters: Double?
        let fuelPercent: Int?
        let fuelLive: Bool
        let fuelSub: String
        let rangeText: String
        let avg: Double?
        let avgLive: Bool
        let avgComputed: Bool
        let total: Int?
        let totalLive: Bool
        let maintRemain: Int?
        let maintNext: Int?
        let maintLive: Bool
        let live: SYMVanReading?
        let updatedAt: Date?
    }

    private func resolve() -> Display {
        let s = van.state
        let live = s.fresh ? s.reading : nil
        let liveAny = (live?.hasAny ?? false) ? live : nil
        let tank = officialTankLiters ?? (data.tankLiters > 0 ? data.tankLiters : 0)
        let oilPct = liveAny?.oilPercent.map { min(100, max(0, $0)) }
        let fuelLiters: Double? = (oilPct != nil && tank > 0) ? tank * Double(oilPct!) / 100 : nil
        let liveAvg: Double? = liveAny?.avgFuelL100.map { Double($0) }.flatMap { $0 > 0 ? $0 : nil }
        let computed = data.computedAvgConsumption
        let avg = liveAvg ?? computed
        let liveTotal: Int? = liveAny?.odometerKm.flatMap { $0 > 0 ? $0 : nil }
        let total = liveTotal ?? (data.totalKm > 0 ? data.totalKm : nil)
        let liveMaint = liveAny?.maintenanceRemainKm
        let manualNext = data.maintenanceNextKm > 0 ? data.maintenanceNextKm : nil
        let manualRemain: Int? = (liveMaint == nil && manualNext != nil && total != nil) ? manualNext! - total! : nil
        let tankText = tank > 0 ? CarStatusData.trimNumber(tank) : "--"
        let rangeText: String
        if let range = liveAny?.rangeKm {
            rangeText = CWL("实时续航 {1} km", [String(range)])
        } else if let fuelLiters, let avg, avg > 0 {
            rangeText = CWL("预估续航 ≈ {1} km", [String(max(0, Int((fuelLiters / avg * 100).rounded())))])
        } else {
            rangeText = CWL("续航 --")
        }
        let fuelSub: String
        if let oilPct {
            fuelSub = "\(oilPct)% · " + CWL("油箱容量 {1} L · 实时", [tankText])
        } else if liveAny != nil {
            fuelSub = CWL("车机未上报油量 · 油箱容量 {1} L", [tankText])
        } else {
            fuelSub = CWL("尚未连接车辆 · 油箱容量 {1} L", [tankText])
        }
        let dates = [s.updatedAt, data.updatedAt > 0 ? Date(timeIntervalSince1970: data.updatedAt) : nil].compactMap { $0 }
        return Display(tank: tank, fuelLiters: fuelLiters, fuelPercent: oilPct, fuelLive: oilPct != nil,
                       fuelSub: fuelSub, rangeText: rangeText,
                       avg: avg, avgLive: liveAvg != nil, avgComputed: liveAvg == nil && computed != nil,
                       total: total, totalLive: liveTotal != nil,
                       maintRemain: liveMaint ?? manualRemain, maintNext: manualNext, maintLive: liveMaint != nil,
                       live: liveAny, updatedAt: dates.max())
    }

    private func render() {
        let d = resolve()
        let s = van.state
        let trait = traitCollection
        let dark = trait.userInterfaceStyle == .dark

        fuelNumberLabel.text = d.fuelLiters.map { CarStatusData.trimNumber($0) } ?? "--"
        fuelSubLabel.text = d.fuelSub
        rangeLabel.text = d.rangeText
        ring.update(percent: d.fuelPercent, trait: trait, dark: dark)

        let totalSub: String
        if d.totalLive { totalSub = CWL("实时 · 车辆上报") }
        else if d.total != nil { totalSub = CWL("手动 · 点击修改") }
        else { totalSub = CWL("点击填写") }
        if d.totalLive {
            totalCard.onTap = nil
        } else {
            totalCard.onTap = { [weak self] in self?.openTotalEditor() }
        }
        totalCard.update(value: d.total.map { Self.formatKm($0) } ?? "--", sub: totalSub,
                         editable: !d.totalLive, showEditIcon: d.total == nil && !d.totalLive,
                         trait: trait, dark: dark)

        let avgSub: String
        if d.avgLive { avgSub = CWL("实时 · 车辆上报") }
        else if d.avgComputed { avgSub = CWL("按加油记录计算") }
        else { avgSub = CWL("需 2 次加油记录") }
        let avgValue = d.avg.map { String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), $0) } ?? "--"
        avgCard.update(value: avgValue, sub: avgSub, editable: false, showEditIcon: false, trait: trait, dark: dark)
        monthCard.update(value: "--", sub: CWL("车机未上报"), editable: false, showEditIcon: false, trait: trait, dark: dark)

        if let last = data.lastRefuel {
            let text = (last.date.isEmpty ? "--" : last.date) + " · " + (last.grade.isEmpty ? "--" : last.grade)
                + " · " + CarStatusData.trimNumber(last.liters) + " L"
            lastRefuelRow.update(value: text, muted: false, pill: CWL("修改"), trait: trait)
        } else {
            lastRefuelRow.update(value: "--", muted: true, pill: CWL("记录"), trait: trait)
        }

        if d.maintLive {
            maintenanceRow.onTap = nil
            maintenanceRow.update(value: CWL("还剩 {1} km（实时）", [Self.formatKm(max(0, d.maintRemain ?? 0))]),
                                  muted: false, pill: nil, trait: trait)
        } else {
            maintenanceRow.onTap = { [weak self] in self?.openMaintenanceEditor() }
            let text: String
            let muted: Bool
            if let remain = d.maintRemain {
                muted = false
                if remain >= 0 {
                    text = CWL("还剩 {1} km（下次 {2} km）", [Self.formatKm(remain), Self.formatKm(d.maintNext ?? 0)])
                } else {
                    text = CWL("已超 {1} km", [Self.formatKm(-remain)])
                }
            } else {
                text = "--"
                muted = true
            }
            maintenanceRow.update(value: text, muted: muted, pill: CWL("设置"), trait: trait)
        }

        if let live = d.live {
            liveCard.isHidden = false
            liveValueLabels[0].text = live.coolantC.map { "\($0)℃" } ?? "—"
            liveValueLabels[1].text = live.voltageV.map { String(format: "%.1f V", locale: Locale(identifier: "en_US_POSIX"), $0) } ?? "—"
            liveValueLabels[2].text = live.tripKm.map { Self.formatKm($0) + " km" } ?? "—"
            if let fault = live.fault {
                liveValueLabels[3].text = fault == 0 ? CWL("正常") : CWL("故障 {1}", [String(fault)])
                liveValueLabels[3].textColor = fault > 0 ? .systemRed : DashboardPalette.primaryText.resolvedColor(with: trait)
            } else {
                liveValueLabels[3].text = "—"
                liveValueLabels[3].textColor = DashboardPalette.primaryText.resolvedColor(with: trait)
            }
            if let tp = live.tirePressureKpa, tp.0 != 0 || tp.1 != 0 {
                liveValueLabels[4].text = "\(tp.0)/\(tp.1) kPa"
            } else {
                liveValueLabels[4].text = "—"
            }
        } else {
            liveCard.isHidden = true
        }

        if let updated = d.updatedAt {
            footerLabel.text = CWL("更新于 ") + Self.footerDate(updated)
        } else {
            footerLabel.text = CWL("更新于 --")
        }
        updateBanner(s)
    }

    private static func formatKm(_ value: Int) -> String {
        // Foundation 的 String(format:) 不支持 Java 的 "%,d" 分组标志（会原样输出 "%,d"），用 NumberFormatter
        let nf = NumberFormatter()
        nf.numberStyle = .decimal
        nf.locale = Locale(identifier: "en_US_POSIX")
        return nf.string(from: NSNumber(value: value)) ?? String(value)
    }

    private static func footerDate(_ date: Date) -> String {
        let df = DateFormatter()
        df.locale = Locale(identifier: "zh_CN")
        df.dateFormat = "yyyy年M月d日"
        return df.string(from: date)
    }

    private func updateBanner(_ s: SYMVanBLEConnection.State) {
        let connected = s.phase == .streaming && s.fresh
        if connected {
            banner.isHidden = true
            return
        }
        banner.isHidden = false
        for v in bannerActions.arrangedSubviews {
            bannerActions.removeArrangedSubview(v)
            v.removeFromSuperview()
        }
        var actions: [(String, () -> Void)] = []
        let text: String
        if s.permissionNeeded {
            text = CWL("车机蓝牙未连接 · 需要蓝牙权限")
            actions = [(CWL("去授权"), { [weak self] in self?.openAppSettings() })]
        } else if s.multipleFound {
            text = CWL("发现多台车机蓝牙，请去设置选择")
            actions = [(CWL("去设置"), { [weak self] in self?.openVanSheet() })]
        } else if s.phase == .scan || s.phase == .connect || s.phase == .discover || s.phase == .reconnect {
            text = CWL("正在识别车机蓝牙…")
        } else {
            text = CWL("车机蓝牙未连接")
            actions = [
                (CWL("重试"), { [weak self] in self?.van.retry() }),
                (CWL("去设置"), { [weak self] in self?.openVanSheet() })
            ]
        }
        bannerLabel.text = text
        for (title, handler) in actions {
            let btn = UIButton(type: .system)
            btn.setTitle(title, for: .normal)
            btn.titleLabel?.font = .systemFont(ofSize: 11, weight: .heavy)
            btn.setTitleColor(DashboardPalette.accent, for: .normal)
            btn.addAction(UIAction { _ in handler() }, for: .touchUpInside)
            bannerActions.addArrangedSubview(btn)
        }
    }

    // MARK: 本地编辑

    private func saveAndRender(_ updated: CarStatusData) {
        data = updated
        CarStatusStore.save(updated)
        render()
    }

    private func showInputError(_ message: String) {
        let alert = UIAlertController(title: CWL("无法保存"), message: message, preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: CWL("知道了"), style: .default))
        present(alert, animated: true)
    }

    private func openTotalEditor() {
        let alert = UIAlertController(title: CWL("设置总里程"), message: CWL("仅保存在本机，用于车况展示"), preferredStyle: .alert)
        alert.addTextField { tf in
            tf.placeholder = CWL("总里程 (km)")
            tf.keyboardType = .numberPad
            tf.text = self.data.totalKm > 0 ? String(self.data.totalKm) : ""
        }
        alert.addAction(UIAlertAction(title: CWL("取消"), style: .cancel))
        alert.addAction(UIAlertAction(title: CWL("保存"), style: .default) { [weak self] _ in
            guard let self else { return }
            let text = alert.textFields?.first?.text?.trimmingCharacters(in: .whitespaces) ?? ""
            guard let v = Int(text), v >= 0 else {
                self.showInputError(CWL("请输入有效数字"))
                return
            }
            var updated = self.data
            updated.totalKm = v
            updated.updatedAt = Date().timeIntervalSince1970
            self.saveAndRender(updated)
        })
        present(alert, animated: true)
    }

    private func openMaintenanceEditor() {
        let alert = UIAlertController(title: CWL("设置下次保养里程"), message: CWL("仅保存在本机，用于车况展示"), preferredStyle: .alert)
        alert.addTextField { tf in
            tf.placeholder = CWL("下次保养里程 (km)")
            tf.keyboardType = .numberPad
            tf.text = self.data.maintenanceNextKm > 0 ? String(self.data.maintenanceNextKm) : ""
        }
        alert.addAction(UIAlertAction(title: CWL("取消"), style: .cancel))
        alert.addAction(UIAlertAction(title: CWL("保存"), style: .default) { [weak self] _ in
            guard let self else { return }
            let text = alert.textFields?.first?.text?.trimmingCharacters(in: .whitespaces) ?? ""
            guard let v = Int(text), v >= 0 else {
                self.showInputError(CWL("请输入有效数字"))
                return
            }
            var updated = self.data
            updated.maintenanceNextKm = v
            updated.updatedAt = Date().timeIntervalSince1970
            self.saveAndRender(updated)
        })
        present(alert, animated: true)
    }

    private func openTankEditor() {
        let alert = UIAlertController(title: CWL("设置油箱容量"), message: CWL("仅保存在本机，用于车况展示"), preferredStyle: .alert)
        alert.addTextField { tf in
            tf.placeholder = CWL("油箱容量 (L)")
            tf.keyboardType = .decimalPad
            tf.text = self.data.tankLiters > 0 ? CarStatusData.trimNumber(self.data.tankLiters) : ""
        }
        alert.addAction(UIAlertAction(title: CWL("取消"), style: .cancel))
        alert.addAction(UIAlertAction(title: CWL("保存"), style: .default) { [weak self] _ in
            guard let self else { return }
            let text = alert.textFields?.first?.text?.trimmingCharacters(in: .whitespaces) ?? ""
            guard let v = Double(text), v > 0 else {
                self.showInputError(CWL("请输入大于 0 的数字"))
                return
            }
            var updated = self.data
            updated.tankLiters = v
            updated.updatedAt = Date().timeIntervalSince1970
            self.saveAndRender(updated)
        })
        present(alert, animated: true)
    }

    private func openRefuelEditor() {
        let latest = data.lastRefuel
        let df = DateFormatter()
        df.locale = Locale(identifier: "zh_CN")
        df.dateFormat = "MM-dd"
        let defaultOdo = resolve().total ?? 0
        let alert = UIAlertController(
            title: CWL("记录加油"),
            message: CWL("保存后记为最新一次加油（保留最近 10 条）；填了两次总里程即可计算平均油耗"),
            preferredStyle: .alert
        )
        let odoText: String = {
            if let latest, latest.odometerKm > 0 { return String(latest.odometerKm) }
            return defaultOdo > 0 ? String(defaultOdo) : ""
        }()
        let placeholders = [CWL("加油日期 (MM-dd)"), CWL("油品"), CWL("加油量 (L)"), CWL("加油时总里程 (km)")]
        let values = [
            latest?.date.isEmpty == false ? latest!.date : df.string(from: Date()),
            latest?.grade.isEmpty == false ? latest!.grade : "92#",
            (latest?.liters ?? 0) > 0 ? CarStatusData.trimNumber(latest!.liters) : "",
            odoText
        ]
        let keyboards: [UIKeyboardType] = [.default, .default, .decimalPad, .numberPad]
        for (i, p) in placeholders.enumerated() {
            alert.addTextField { tf in
                tf.placeholder = p
                tf.text = values[i]
                tf.keyboardType = keyboards[i]
            }
        }
        alert.addAction(UIAlertAction(title: CWL("取消"), style: .cancel))
        if latest != nil {
            alert.addAction(UIAlertAction(title: CWL("删除上次记录"), style: .destructive) { [weak self] _ in
                guard let self else { return }
                var updated = self.data
                updated.refuels = Array(updated.refuels.dropFirst())
                updated.updatedAt = Date().timeIntervalSince1970
                self.saveAndRender(updated)
            })
        }
        alert.addAction(UIAlertAction(title: CWL("保存"), style: .default) { [weak self] _ in
            guard let self, let fields = alert.textFields, fields.count == 4 else { return }
            let date = (fields[0].text ?? "").trimmingCharacters(in: .whitespaces)
            let grade = (fields[1].text ?? "").trimmingCharacters(in: .whitespaces)
            let litersText = (fields[2].text ?? "").trimmingCharacters(in: .whitespaces)
            let odoText = (fields[3].text ?? "").trimmingCharacters(in: .whitespaces)
            guard !date.isEmpty else { self.showInputError(CWL("请填写加油日期")); return }
            guard let liters = Double(litersText), liters > 0 else { self.showInputError(CWL("请填写加油量（L）")); return }
            let odo: Int
            if odoText.isEmpty { odo = 0 }
            else if let v = Int(odoText), v >= 0 { odo = v }
            else { self.showInputError(CWL("总里程需为数字")); return }
            let record = CarRefuelRecord(date: String(date.prefix(5)),
                                         grade: grade.isEmpty ? "—" : String(grade.prefix(6)),
                                         liters: liters, odometerKm: odo)
            let now = Date().timeIntervalSince1970
            var updated = self.data
            if let latest, latest == record {
                updated.updatedAt = now
            } else {
                updated.refuels = Array(([record] + updated.refuels).prefix(10))
                updated.updatedAt = now
            }
            self.saveAndRender(updated)
        })
        present(alert, animated: true)
    }

    // MARK: 导航与蓝牙设置

    private func openAppSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
    }

    private func openVanSheet() {
        let picker = SYMVanPickerController(connection: van)
        let wrap = UINavigationController(rootViewController: picker)
        wrap.modalPresentationStyle = .pageSheet
        if let sheet = wrap.sheetPresentationController {
            sheet.detents = [.medium(), .large()]
            sheet.prefersGrabberVisible = true
        }
        present(wrap, animated: true)
    }

    private func goBack() {
        van.stop()
        if let nav = navigationController { nav.popViewController(animated: true) }
        else { dismiss(animated: true) }
    }
}

// MARK: - 车辆蓝牙（VAN）连接管理（设置页入口 + 车况页「去设置」）

final class SYMVanPickerController: UIViewController, UITableViewDataSource, UITableViewDelegate {
    private let connection: SYMVanBLEConnection
    private let ownsConnection: Bool
    private var cancellable: Set<AnyCancellable> = []
    private let statusLabel = UILabel()
    private let hintLabel = UILabel()
    private let table = UITableView(frame: .zero, style: .insetGrouped)
    private let actionButton = UIButton(type: .system)

    init(connection: SYMVanBLEConnection, ownsConnection: Bool = false) {
        self.connection = connection
        self.ownsConnection = ownsConnection
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func viewDidLoad() {
        super.viewDidLoad()
        title = CWL("车辆蓝牙 · 车况")
        view.backgroundColor = .systemGroupedBackground
        navigationItem.rightBarButtonItem = UIBarButtonItem(title: CWL("完成"), style: .done, target: self, action: #selector(close))
        let refresh = UIBarButtonItem(title: CWL("重新扫描"), style: .plain, target: self, action: #selector(rescan))
        navigationItem.leftBarButtonItem = refresh

        statusLabel.font = .systemFont(ofSize: 13, weight: .semibold)
        statusLabel.numberOfLines = 2
        statusLabel.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(statusLabel)
        hintLabel.text = CWL("车机同一时间只接受一个连接，请先退出手机上的 MotoFUN；车机需通电（ON）。")
        hintLabel.font = .systemFont(ofSize: 11, weight: .regular)
        hintLabel.textColor = .secondaryLabel
        hintLabel.numberOfLines = 0
        hintLabel.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(hintLabel)

        table.translatesAutoresizingMaskIntoConstraints = false
        table.dataSource = self
        table.delegate = self
        view.addSubview(table)

        actionButton.translatesAutoresizingMaskIntoConstraints = false
        actionButton.titleLabel?.font = .systemFont(ofSize: 14, weight: .semibold)
        actionButton.addAction(UIAction { [weak self] _ in self?.toggleConnection() }, for: .touchUpInside)
        view.addSubview(actionButton)

        NSLayoutConstraint.activate([
            statusLabel.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 12),
            statusLabel.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 20),
            statusLabel.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -20),
            hintLabel.topAnchor.constraint(equalTo: statusLabel.bottomAnchor, constant: 6),
            hintLabel.leadingAnchor.constraint(equalTo: statusLabel.leadingAnchor),
            hintLabel.trailingAnchor.constraint(equalTo: statusLabel.trailingAnchor),
            table.topAnchor.constraint(equalTo: hintLabel.bottomAnchor, constant: 6),
            table.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            table.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            table.bottomAnchor.constraint(equalTo: actionButton.topAnchor, constant: -6),
            actionButton.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 20),
            actionButton.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -20),
            actionButton.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -8),
            actionButton.heightAnchor.constraint(equalToConstant: 44)
        ])

        connection.$state
            .receive(on: RunLoop.main)
            .sink { [weak self] _ in self?.reload() }
            .store(in: &cancellable)
        reload()
        if ownsConnection {
            if connection.state.saved != nil && connection.state.enabled {
                connection.startIfSaved()
            } else {
                connection.scan()
            }
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        if ownsConnection && (isMovingFromParent || isBeingDismissed || navigationController?.isBeingDismissed == true) {
            connection.stop()
        }
    }

    private func reload() {
        let s = connection.state
        statusLabel.text = s.status + (s.saved.map { "\n" + CWL("已保存：") + $0.name + " · " + String($0.id.uuidString.prefix(8)) } ?? "")
        table.reloadData()
        switch s.phase {
        case .streaming:
            actionButton.setTitle(CWL("断开车辆蓝牙"), for: .normal)
            actionButton.setTitleColor(.systemRed, for: .normal)
            actionButton.isEnabled = true
        case .failed:
            actionButton.setTitle(CWL("重试连接"), for: .normal)
            actionButton.setTitleColor(.systemBlue, for: .normal)
            actionButton.isEnabled = s.saved != nil
        case .scan, .idle:
            actionButton.setTitle(ownsConnection ? CWL("关闭") : CWL("断开"), for: .normal)
            actionButton.setTitleColor(.systemGray, for: .normal)
            actionButton.isEnabled = true
        case .reconnect, .connect, .discover:
            actionButton.setTitle(CWL("断开"), for: .normal)
            actionButton.setTitleColor(.systemRed, for: .normal)
            actionButton.isEnabled = true
        }
    }

    @objc private func close() {
        if ownsConnection {
            connection.stop()
            if let nav = navigationController, nav.viewControllers.first !== self {
                nav.popViewController(animated: true)
                return
            }
        }
        dismiss(animated: true)
    }

    @objc private func rescan() { connection.scan() }

    private func toggleConnection() {
        switch connection.state.phase {
        case .streaming, .reconnect, .connect, .discover:
            connection.disconnect()
        case .failed:
            if connection.state.saved != nil { connection.retry() } else { connection.scan() }
        default:
            if ownsConnection {
                close()
            } else {
                dismiss(animated: true)
            }
        }
    }

    func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        let s = connection.state
        return s.devices.count + (s.saved == nil ? 0 : 1)
    }

    func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        CWL("附近的车机（显示全部 BLE 设备）")
    }

    func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .subtitle, reuseIdentifier: nil)
        let s = connection.state
        if let saved = s.saved, indexPath.row == 0 {
            cell.textLabel?.text = saved.name + CWL("（已保存）")
            cell.detailTextLabel?.text = saved.id.uuidString
            cell.accessoryType = s.phase == .streaming ? .checkmark : .disclosureIndicator
        } else {
            let offset = s.saved == nil ? 0 : 1
            let device = s.devices[indexPath.row - offset]
            cell.textLabel?.text = device.name
            cell.detailTextLabel?.text = device.id.uuidString
            cell.accessoryType = .disclosureIndicator
        }
        return cell
    }

    func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        let s = connection.state
        let offset = s.saved == nil ? 0 : 1
        if let saved = s.saved, indexPath.row == 0 {
            if s.phase == .idle || s.phase == .failed { connection.connect(saved) }
            return
        }
        let index = indexPath.row - offset
        guard index >= 0, index < s.devices.count else { return }
        connection.connect(s.devices[index])
    }
}
