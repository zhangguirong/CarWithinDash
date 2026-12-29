import Combine
import UIKit
#if SWIFT_PACKAGE
import TDSCarKitCore
#endif

// MARK: - 车况数据（本机手动记录，默认示例值，与 Android CarStatusStore 口径一致）

struct CarStatusData {
    var fuelLiters: Double = 5.6
    var tankLiters: Double = 7.5
    var totalKm: Int = 12486
    var avgConsumption: Double = 2.8
    var monthKm: Int = 186
    var monthTrips: Int = 12
    /// 近 7 天油耗，周一至周日
    var daily: [Double] = [2.9, 2.7, 2.6, 3.0, 2.8, 2.5, 2.6]
    var lastRefuelDate: String = "12-20"
    var lastRefuelGrade: String = "92#"
    var lastRefuelLiters: Double = 4.4
    var maintenanceNextKm: Int = 13000
    var updatedAt: Double = 0

    var fuelPercent: Int {
        guard tankLiters > 0 else { return 0 }
        return min(100, max(0, Int((fuelLiters / tankLiters) * 100)))
    }
    var estimatedRangeKm: Int {
        guard avgConsumption > 0 else { return 0 }
        return max(0, Int(((fuelLiters / avgConsumption) * 100).rounded()))
    }
    var maintenanceRemainKm: Int { max(0, maintenanceNextKm - totalKm) }

    static func trimNumber(_ value: Double) -> String {
        let s = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), value)
        return s.trimmingCharacters(in: CharacterSet(charactersIn: "0")).trimmingCharacters(in: CharacterSet(charactersIn: "."))
    }
}

enum CarStatusStore {
    private static let key = "car_status_record"

    static func load() -> CarStatusData {
        guard let raw = UserDefaults.standard.string(forKey: key),
              let data = raw.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return CarStatusData()
        }
        var result = CarStatusData()
        result.fuelLiters = (obj["fuelLiters"] as? NSNumber)?.doubleValue ?? result.fuelLiters
        result.tankLiters = (obj["tankLiters"] as? NSNumber)?.doubleValue ?? result.tankLiters
        result.totalKm = (obj["totalKm"] as? NSNumber)?.intValue ?? result.totalKm
        result.avgConsumption = (obj["avgConsumption"] as? NSNumber)?.doubleValue ?? result.avgConsumption
        result.monthKm = (obj["monthKm"] as? NSNumber)?.intValue ?? result.monthKm
        result.monthTrips = (obj["monthTrips"] as? NSNumber)?.intValue ?? result.monthTrips
        if let days = obj["daily"] as? [Any], days.count == 7 {
            result.daily = days.compactMap { ($0 as? NSNumber)?.doubleValue }
            if result.daily.count != 7 { result.daily = CarStatusData().daily }
        }
        result.lastRefuelDate = obj["lastRefuelDate"] as? String ?? result.lastRefuelDate
        result.lastRefuelGrade = obj["lastRefuelGrade"] as? String ?? result.lastRefuelGrade
        result.lastRefuelLiters = (obj["lastRefuelLiters"] as? NSNumber)?.doubleValue ?? result.lastRefuelLiters
        result.maintenanceNextKm = (obj["maintenanceNextKm"] as? NSNumber)?.intValue ?? result.maintenanceNextKm
        result.updatedAt = (obj["updatedAt"] as? NSNumber)?.doubleValue ?? result.updatedAt
        return result
    }

    static func save(_ data: CarStatusData) {
        let obj: [String: Any] = [
            "fuelLiters": data.fuelLiters, "tankLiters": data.tankLiters,
            "totalKm": data.totalKm, "avgConsumption": data.avgConsumption,
            "monthKm": data.monthKm, "monthTrips": data.monthTrips,
            "daily": data.daily, "lastRefuelDate": data.lastRefuelDate,
            "lastRefuelGrade": data.lastRefuelGrade, "lastRefuelLiters": data.lastRefuelLiters,
            "maintenanceNextKm": data.maintenanceNextKm, "updatedAt": data.updatedAt
        ]
        guard let json = try? JSONSerialization.data(withJSONObject: obj),
              let raw = String(data: json, encoding: .utf8) else { return }
        UserDefaults.standard.set(raw, forKey: key)
    }
}

// MARK: - 车况页

final class CarStatusViewController: UIViewController {
    private var data = CarStatusStore.load()
    private let gradient = CAGradientLayer()
    private let nav = UIView()
    private let scroll = UIScrollView()
    private let stack = UIStackView()
    private weak var fuelCardView: UIView?
    private let ringTrack = CAShapeLayer()
    private let ringFill = CAShapeLayer()
    private let fuelPercentLabel = UILabel()
    private let fuelValueLabel = UILabel()
    private let rangeLabel = UILabel()
    private let updatedLabel = UILabel()
    private let sourceLabel = UILabel()
    private var chartBars: [UIView] = []
    private weak var statsCard: UIView?
    private weak var recordDetailLabel: UILabel?
    private let van = SYMVanBLEConnection()
    private var vanCancellable: AnyCancellable?
    private var vanButton: UIButton?
    private let liveCard = UIView()
    private var liveValueLabels: [UILabel] = []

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
        van.startIfSaved()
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
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        gradient.frame = view.bounds
        guard let card = fuelCardView else { return }
        ringTrack.frame = card.bounds
        ringFill.frame = card.bounds
        ringTrack.path = ringPath(in: card.bounds)
        ringFill.path = ringPath(in: card.bounds)
    }

    private func ringPath(in bounds: CGRect) -> CGPath {
        let side: CGFloat = 156
        let rect = CGRect(x: (bounds.width - side) / 2, y: 20, width: side, height: side)
        return UIBezierPath(ovalIn: rect.insetBy(dx: 10, dy: 10)).cgPath
    }

    private func applyTraitColors() {
        let trait = traitCollection
        gradient.colors = [DashboardPalette.backgroundTop.resolvedColor(with: trait).cgColor,
                           DashboardPalette.backgroundBottom.resolvedColor(with: trait).cgColor]
        nav.backgroundColor = DashboardPalette.cardTop.resolvedColor(with: trait)
        for card in stack.arrangedSubviews where card !== sourceLabel {
            card.backgroundColor = DashboardPalette.cardTop.resolvedColor(with: trait)
            card.layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: trait).cgColor
        }
        fuelPercentLabel.textColor = DashboardPalette.primaryText.resolvedColor(with: trait)
        fuelValueLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
        rangeLabel.textColor = DashboardPalette.accent.resolvedColor(with: trait)
        updatedLabel.textColor = DashboardPalette.tertiaryText.resolvedColor(with: trait)
        sourceLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
        ringTrack.strokeColor = DashboardPalette.pillBackground.resolvedColor(with: trait).cgColor
        ringFill.strokeColor = DashboardPalette.statusGreen.resolvedColor(with: trait).cgColor
        for (i, label) in liveValueLabels.enumerated() {
            label.textColor = (i == 3 && van.state.fresh && (van.state.reading?.fault ?? 0) > 0)
                ? UIColor.systemRed
                : DashboardPalette.primaryText.resolvedColor(with: trait)
        }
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

        let vanBtn = UIButton(type: .system)
        vanBtn.translatesAutoresizingMaskIntoConstraints = false
        vanBtn.setImage(safeSymbol("dot.radiowaves.left.and.right", fallback: "antenna.radiowaves.left.and.right",
                                    configuration: UIImage.SymbolConfiguration(pointSize: 16, weight: .semibold)), for: .normal)
        vanBtn.tintColor = DashboardPalette.accent
        vanBtn.accessibilityLabel = CWL("车辆蓝牙")
        vanBtn.addAction(UIAction { [weak self] _ in self?.openVanSheet() }, for: .touchUpInside)
        nav.addSubview(vanBtn)
        vanButton = vanBtn

        let edit = UIButton(type: .system)
        edit.translatesAutoresizingMaskIntoConstraints = false
        edit.setTitle(CWL("编辑"), for: .normal)
        edit.setTitleColor(DashboardPalette.accent, for: .normal)
        edit.titleLabel?.font = .systemFont(ofSize: 13, weight: .semibold)
        edit.addAction(UIAction { [weak self] _ in self?.openEditor() }, for: .touchUpInside)
        nav.addSubview(edit)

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
            edit.trailingAnchor.constraint(equalTo: nav.trailingAnchor, constant: -14),
            edit.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            vanBtn.trailingAnchor.constraint(equalTo: edit.leadingAnchor, constant: -8),
            vanBtn.centerYAnchor.constraint(equalTo: nav.centerYAnchor),
            vanBtn.widthAnchor.constraint(equalToConstant: 38),
            vanBtn.heightAnchor.constraint(equalToConstant: 38)
        ])
    }

    private func makeCard(height: CGFloat) -> UIView {
        let card = UIView()
        card.translatesAutoresizingMaskIntoConstraints = false
        card.backgroundColor = DashboardPalette.cardTop
        card.layer.cornerRadius = 18
        card.layer.cornerCurve = .continuous
        card.layer.borderWidth = 1
        card.layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor
        card.heightAnchor.constraint(equalToConstant: height).isActive = true
        return card
    }

    private func buildBody() {
        scroll.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(scroll)
        stack.translatesAutoresizingMaskIntoConstraints = false
        stack.axis = .vertical
        stack.spacing = 12
        scroll.addSubview(stack)
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: nav.bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            scroll.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            stack.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 14),
            stack.leadingAnchor.constraint(equalTo: scroll.frameLayoutGuide.leadingAnchor, constant: 16),
            stack.trailingAnchor.constraint(equalTo: scroll.frameLayoutGuide.trailingAnchor, constant: -16),
            stack.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -24),
            stack.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -32)
        ])

        sourceLabel.translatesAutoresizingMaskIntoConstraints = false
        sourceLabel.font = .systemFont(ofSize: 11, weight: .semibold)
        sourceLabel.textColor = DashboardPalette.secondaryText
        sourceLabel.numberOfLines = 1
        stack.addArrangedSubview(sourceLabel)
        stack.setCustomSpacing(8, after: sourceLabel)

        // 油量主卡（环形进度 + 剩余油量 + 预估续航）
        let fuel = makeCard(height: 224)
        ringTrack.lineWidth = 12
        ringTrack.fillColor = nil
        ringTrack.strokeEnd = 1
        ringTrack.lineCap = .round
        fuel.layer.addSublayer(ringTrack)
        ringFill.lineWidth = 12
        ringFill.fillColor = nil
        ringFill.lineCap = .round
        fuel.layer.addSublayer(ringFill)
        fuelPercentLabel.font = .systemFont(ofSize: 32, weight: .heavy)
        fuelPercentLabel.textAlignment = .center
        fuelPercentLabel.translatesAutoresizingMaskIntoConstraints = false
        fuel.addSubview(fuelPercentLabel)
        fuelValueLabel.font = .systemFont(ofSize: 11.5, weight: .semibold)
        fuelValueLabel.textAlignment = .center
        fuelValueLabel.translatesAutoresizingMaskIntoConstraints = false
        fuel.addSubview(fuelValueLabel)
        rangeLabel.font = .systemFont(ofSize: 12, weight: .bold)
        rangeLabel.textAlignment = .center
        rangeLabel.translatesAutoresizingMaskIntoConstraints = false
        fuel.addSubview(rangeLabel)
        let fuelTitle = UILabel()
        fuelTitle.translatesAutoresizingMaskIntoConstraints = false
        fuelTitle.text = CWL("剩余油量")
        fuelTitle.font = .systemFont(ofSize: 11, weight: .bold)
        fuelTitle.textColor = DashboardPalette.secondaryText
        fuel.addSubview(fuelTitle)
        NSLayoutConstraint.activate([
            fuelTitle.topAnchor.constraint(equalTo: fuel.topAnchor, constant: 14),
            fuelTitle.leadingAnchor.constraint(equalTo: fuel.leadingAnchor, constant: 16),
            fuelPercentLabel.centerXAnchor.constraint(equalTo: fuel.centerXAnchor),
            fuelPercentLabel.centerYAnchor.constraint(equalTo: fuel.topAnchor, constant: 98),
            fuelValueLabel.centerXAnchor.constraint(equalTo: fuel.centerXAnchor),
            fuelValueLabel.topAnchor.constraint(equalTo: fuelPercentLabel.bottomAnchor, constant: 2),
            rangeLabel.centerXAnchor.constraint(equalTo: fuel.centerXAnchor),
            rangeLabel.topAnchor.constraint(equalTo: fuelValueLabel.bottomAnchor, constant: 10)
        ])
        fuelCardView = fuel
        stack.addArrangedSubview(fuel)

        // 三格数据卡
        let stats = makeCard(height: 94)
        let row = UIStackView()
        row.translatesAutoresizingMaskIntoConstraints = false
        row.axis = .horizontal
        row.distribution = .fillEqually
        let titles = [CWL("总里程"), CWL("平均油耗"), CWL("本月里程")]
        for (i, t) in titles.enumerated() {
            let col = UIStackView()
            col.axis = .vertical
            col.alignment = .center
            col.spacing = 4
            let cap = UILabel()
            cap.text = t
            cap.font = .systemFont(ofSize: 10, weight: .semibold)
            cap.textColor = DashboardPalette.secondaryText
            let val = UILabel()
            val.tag = 100 + i
            val.font = .systemFont(ofSize: 18, weight: .heavy)
            val.textColor = DashboardPalette.primaryText
            val.adjustsFontSizeToFitWidth = true
            val.minimumScaleFactor = 0.7
            let unit = UILabel()
            unit.tag = 200 + i
            unit.font = .systemFont(ofSize: 9, weight: .medium)
            unit.textColor = DashboardPalette.tertiaryText
            col.addArrangedSubview(cap)
            col.addArrangedSubview(val)
            col.addArrangedSubview(unit)
            row.addArrangedSubview(col)
        }
        stats.addSubview(row)
        NSLayoutConstraint.activate([
            row.leadingAnchor.constraint(equalTo: stats.leadingAnchor, constant: 8),
            row.trailingAnchor.constraint(equalTo: stats.trailingAnchor, constant: -8),
            row.centerYAnchor.constraint(equalTo: stats.centerYAnchor)
        ])
        statsCard = stats
        stack.addArrangedSubview(stats)

        buildLiveCard()

        // 近 7 天油耗柱状图
        let chart = makeCard(height: 158)
        let chartTitle = UILabel()
        chartTitle.translatesAutoresizingMaskIntoConstraints = false
        chartTitle.text = CWL("近 7 天油耗")
        chartTitle.font = .systemFont(ofSize: 12, weight: .heavy)
        chartTitle.textColor = DashboardPalette.primaryText
        chart.addSubview(chartTitle)
        let barsRow = UIStackView()
        barsRow.translatesAutoresizingMaskIntoConstraints = false
        barsRow.axis = .horizontal
        barsRow.alignment = .bottom
        barsRow.distribution = .fillEqually
        barsRow.spacing = 10
        let days = [CWL("一"), CWL("二"), CWL("三"), CWL("四"), CWL("五"), CWL("六"), CWL("日")]
        for day in days {
            let col = UIStackView()
            col.axis = .vertical
            col.alignment = .center
            col.spacing = 6
            let bar = UIView()
            bar.backgroundColor = DashboardPalette.accent
            bar.layer.cornerRadius = 6
            bar.layer.cornerCurve = .continuous
            bar.widthAnchor.constraint(equalToConstant: 20).isActive = true
            bar.heightAnchor.constraint(equalToConstant: 20).isActive = true
            chartBars.append(bar)
            let cap = UILabel()
            cap.text = day
            cap.font = .systemFont(ofSize: 9.5, weight: .semibold)
            cap.textColor = DashboardPalette.tertiaryText
            col.addArrangedSubview(bar)
            col.addArrangedSubview(cap)
            barsRow.addArrangedSubview(col)
        }
        chart.addSubview(barsRow)
        NSLayoutConstraint.activate([
            chartTitle.topAnchor.constraint(equalTo: chart.topAnchor, constant: 14),
            chartTitle.leadingAnchor.constraint(equalTo: chart.leadingAnchor, constant: 16),
            barsRow.leadingAnchor.constraint(equalTo: chart.leadingAnchor, constant: 14),
            barsRow.trailingAnchor.constraint(equalTo: chart.trailingAnchor, constant: -14),
            barsRow.bottomAnchor.constraint(equalTo: chart.bottomAnchor, constant: -14),
            barsRow.heightAnchor.constraint(equalToConstant: 96)
        ])
        stack.addArrangedSubview(chart)

        // 记录卡
        let record = makeCard(height: 104)
        let recTitle = UILabel()
        recTitle.translatesAutoresizingMaskIntoConstraints = false
        recTitle.text = CWL("加油与保养")
        recTitle.font = .systemFont(ofSize: 12, weight: .heavy)
        recTitle.textColor = DashboardPalette.primaryText
        record.addSubview(recTitle)
        let recDetail = UILabel()
        recDetail.translatesAutoresizingMaskIntoConstraints = false
        recDetail.tag = 300
        recDetail.font = .systemFont(ofSize: 11, weight: .medium)
        recDetail.textColor = DashboardPalette.secondaryText
        recDetail.numberOfLines = 2
        record.addSubview(recDetail)
        recordDetailLabel = recDetail
        updatedLabel.translatesAutoresizingMaskIntoConstraints = false
        updatedLabel.font = .systemFont(ofSize: 10, weight: .medium)
        record.addSubview(updatedLabel)
        NSLayoutConstraint.activate([
            recTitle.topAnchor.constraint(equalTo: record.topAnchor, constant: 14),
            recTitle.leadingAnchor.constraint(equalTo: record.leadingAnchor, constant: 16),
            recDetail.topAnchor.constraint(equalTo: recTitle.bottomAnchor, constant: 8),
            recDetail.leadingAnchor.constraint(equalTo: record.leadingAnchor, constant: 16),
            recDetail.trailingAnchor.constraint(equalTo: record.trailingAnchor, constant: -16),
            updatedLabel.leadingAnchor.constraint(equalTo: record.leadingAnchor, constant: 16),
            updatedLabel.bottomAnchor.constraint(equalTo: record.bottomAnchor, constant: -12)
        ])
        stack.addArrangedSubview(record)
    }

    /// 实时车况小卡：水温 / 电压 / 小计里程 / 故障 / 胎压，仅 BLE fresh 时显示。
    private func buildLiveCard() {
        liveCard.translatesAutoresizingMaskIntoConstraints = false
        liveCard.backgroundColor = DashboardPalette.cardTop
        liveCard.layer.cornerRadius = 18
        liveCard.layer.cornerCurve = .continuous
        liveCard.layer.borderWidth = 1
        liveCard.layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: traitCollection).cgColor
        liveCard.heightAnchor.constraint(equalToConstant: 88).isActive = true
        liveCard.isHidden = true

        let title = UILabel()
        title.translatesAutoresizingMaskIntoConstraints = false
        title.text = CWL("实时车况")
        title.font = .systemFont(ofSize: 12, weight: .heavy)
        title.textColor = DashboardPalette.primaryText
        liveCard.addSubview(title)

        let badge = UILabel()
        badge.translatesAutoresizingMaskIntoConstraints = false
        badge.text = "BLE 实时"
        badge.font = .systemFont(ofSize: 9, weight: .heavy)
        badge.textColor = DashboardPalette.statusGreen
        badge.backgroundColor = DashboardPalette.statusGreen.withAlphaComponent(0.14)
        badge.textAlignment = .center
        badge.layer.cornerRadius = 8
        badge.layer.masksToBounds = true
        liveCard.addSubview(badge)

        let row = UIStackView()
        row.translatesAutoresizingMaskIntoConstraints = false
        row.axis = .horizontal
        row.distribution = .fillEqually
        row.alignment = .top
        let titles = [CWL("水温"), CWL("电压"), CWL("小计里程"), CWL("故障"), CWL("胎压")]
        for t in titles {
            let col = UIStackView()
            col.axis = .vertical
            col.alignment = .leading
            col.spacing = 3
            let cap = UILabel()
            cap.text = t
            cap.font = .systemFont(ofSize: 9.5, weight: .semibold)
            cap.textColor = DashboardPalette.secondaryText
            let val = UILabel()
            val.text = "—"
            val.font = .systemFont(ofSize: 12.5, weight: .heavy)
            val.textColor = DashboardPalette.primaryText
            val.adjustsFontSizeToFitWidth = true
            val.minimumScaleFactor = 0.65
            liveValueLabels.append(val)
            col.addArrangedSubview(cap)
            col.addArrangedSubview(val)
            row.addArrangedSubview(col)
        }
        liveCard.addSubview(row)
        NSLayoutConstraint.activate([
            title.topAnchor.constraint(equalTo: liveCard.topAnchor, constant: 12),
            title.leadingAnchor.constraint(equalTo: liveCard.leadingAnchor, constant: 16),
            badge.centerYAnchor.constraint(equalTo: title.centerYAnchor),
            badge.trailingAnchor.constraint(equalTo: liveCard.trailingAnchor, constant: -16),
            badge.widthAnchor.constraint(equalToConstant: 54),
            badge.heightAnchor.constraint(equalToConstant: 16),
            row.topAnchor.constraint(equalTo: title.bottomAnchor, constant: 10),
            row.leadingAnchor.constraint(equalTo: liveCard.leadingAnchor, constant: 16),
            row.trailingAnchor.constraint(equalTo: liveCard.trailingAnchor, constant: -14)
        ])
        stack.addArrangedSubview(liveCard)
    }

    private func render() {
        let vanState = van.state
        let live = vanState.fresh ? vanState.reading : nil
        let liveOil = live?.oilPercent
        let pct = min(100, max(0, liveOil ?? data.fuelPercent))
        let fuelLiters = liveOil != nil ? data.tankLiters * Double(pct) / 100 : data.fuelLiters
        let liveAvg = (live?.avgFuelL100).flatMap { $0 > 0 ? Double($0) : nil }
        let avg = liveAvg ?? data.avgConsumption
        let liveTotal = (live?.odometerKm).flatMap { $0 > 0 ? $0 : nil }
        let total = liveTotal ?? data.totalKm
        let liveMaint = live?.maintenanceRemainKm
        let maint = liveMaint ?? data.maintenanceRemainKm
        let estimate = avg > 0 ? max(0, Int(((fuelLiters / avg) * 100).rounded())) : 0
        let timeText = { (date: Date) -> String in
            let df = DateFormatter()
            df.dateFormat = "HH:mm"
            return df.string(from: date)
        }

        fuelPercentLabel.text = "\(pct)%"
        fuelValueLabel.text = CWL("剩余 {1} L / 油箱 {2} L",
                                  [CarStatusData.trimNumber(fuelLiters), CarStatusData.trimNumber(data.tankLiters)])
        if let range = live?.rangeKm {
            rangeLabel.text = CWL("实时续航 {1} km", [String(range)])
        } else {
            rangeLabel.text = CWL("预估续航 {1} km", ["≈ " + String(estimate)])
        }
        ringFill.strokeEnd = CGFloat(pct) / 100

        let km = String(format: "%,d", locale: Locale(identifier: "en_US_POSIX"), total)
        let avgText = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), avg)
        if let stats = statsCard {
            (stats.viewWithTag(100) as? UILabel)?.text = km
            (stats.viewWithTag(200) as? UILabel)?.text = "km · " + CWL("累计骑行") + " · " + (liveTotal != nil ? CWL("实时") : CWL("手动"))
            (stats.viewWithTag(101) as? UILabel)?.text = avgText
            (stats.viewWithTag(201) as? UILabel)?.text = "L/100km · " + CWL("近 500 km") + " · " + (liveAvg != nil ? CWL("实时") : CWL("手动"))
            (stats.viewWithTag(102) as? UILabel)?.text = "\(data.monthKm)"
            (stats.viewWithTag(202) as? UILabel)?.text = "km · " + CWL("共 {1} 次骑行", [String(data.monthTrips)])
        }

        let maxDaily = max(0.1, data.daily.max() ?? 0.1)
        for (i, bar) in chartBars.enumerated() {
            let value = i < data.daily.count ? data.daily[i] : 0
            let ratio = max(0.08, min(1, CGFloat(value / maxDaily)))
            bar.constraints.filter { $0.firstAttribute == .height }.forEach { $0.constant = 88 * ratio }
        }
        let maintenanceText = liveMaint != nil
            ? CWL("还剩 {1} km（实时）", [String(maint)])
            : CWL("距离下次保养还有 {1} km", [String(maint)])
        recordDetailLabel?.text =
            CWL("上次加油 {1} · {2} · {3} L", [data.lastRefuelDate, data.lastRefuelGrade, CarStatusData.trimNumber(data.lastRefuelLiters)])
            + "\n" + maintenanceText

        let source: String
        if live != nil, let updated = vanState.updatedAt {
            source = CWL("BLE 实时 · 更新于 {1}", [timeText(updated)])
        } else if data.updatedAt > 0 {
            source = CWL("手动记录 · 更新于 {1}", [timeText(Date(timeIntervalSince1970: data.updatedAt))])
        } else {
            source = CWL("示例数据")
        }
        sourceLabel.text = source
        updatedLabel.text = source

        // 蓝牙连接按钮状态：实时连接绿色实心，失败红色，其余主题蓝
        if let btn = vanButton {
            let connected = vanState.phase == .streaming && vanState.fresh
            let image = connected
                ? safeSymbol("dot.radiowaves.left.and.right", fallback: "antenna.radiowaves.left.and.right",
                             configuration: UIImage.SymbolConfiguration(pointSize: 16, weight: .semibold))
                : safeSymbol("dot.radiowaves.left.and.right", fallback: "antenna.radiowaves.left.and.right",
                             configuration: UIImage.SymbolConfiguration(pointSize: 16, weight: .semibold))
            btn.setImage(image, for: .normal)
            btn.tintColor = connected ? DashboardPalette.statusGreen
                : (vanState.phase == .failed ? .systemRed : DashboardPalette.accent)
            btn.accessibilityValue = vanState.status
        }

        // 实时车况小卡
        if let live {
            liveCard.isHidden = false
            liveValueLabels[0].text = live.coolantC.map { "\($0)℃" } ?? "—"
            liveValueLabels[1].text = live.voltageV.map { String(format: "%.1f V", locale: Locale(identifier: "en_US_POSIX"), $0) } ?? "—"
            liveValueLabels[2].text = live.tripKm.map { String(format: "%,d km", locale: Locale(identifier: "en_US_POSIX"), $0) } ?? "—"
            if let fault = live.fault {
                liveValueLabels[3].text = fault == 0 ? CWL("正常") : CWL("故障 {1}", [String(fault)])
                liveValueLabels[3].textColor = fault > 0 ? .systemRed : DashboardPalette.primaryText.resolvedColor(with: traitCollection)
            } else {
                liveValueLabels[3].text = "—"
            }
            if let tp = live.tirePressureKpa, tp.0 != 0 || tp.1 != 0 {
                liveValueLabels[4].text = "\(tp.0)/\(tp.1) kPa"
            } else {
                liveValueLabels[4].text = "—"
            }
        } else {
            liveCard.isHidden = true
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
        if van.state.phase == .idle || van.state.phase == .failed {
            van.scan()
        }
    }

    private func openEditor() {
        let alert = UIAlertController(title: CWL("更新车况记录"),
                                      message: van.state.fresh ? CWL("置灰项来自车辆实时数据（BLE）") : CWL("数据仅保存在本机，用于车况展示。"),
                                      preferredStyle: .alert)
        let live = van.state.fresh ? van.state.reading : nil
        let dailyText = data.daily.map { CarStatusData.trimNumber($0) }.joined(separator: ",")
        let fields: [(String, String, Bool)] = [
            (CWL("剩余油量 (L)"), live?.oilPercent != nil ? CWL("来自车辆") : CarStatusData.trimNumber(data.fuelLiters), live?.oilPercent != nil),
            (CWL("总里程 (km)"), (live?.odometerKm ?? 0) > 0 ? CWL("来自车辆") : String(data.totalKm), (live?.odometerKm ?? 0) > 0),
            (CWL("平均油耗 (L/100km)"), (live?.avgFuelL100 ?? 0) > 0 ? CWL("来自车辆") : CarStatusData.trimNumber(data.avgConsumption), (live?.avgFuelL100 ?? 0) > 0),
            (CWL("本月里程 (km)"), String(data.monthKm), false),
            (CWL("下次保养里程 (km)"), live?.maintenanceRemainKm != nil ? CWL("来自车辆") : String(data.maintenanceNextKm), live?.maintenanceRemainKm != nil),
            (CWL("近 7 天油耗，逗号分隔"), dailyText, false)
        ]
        for (title, value, locked) in fields {
            alert.addTextField { tf in
                tf.placeholder = locked ? title + CWL("（来自车辆）") : title
                tf.text = value
                tf.isEnabled = !locked
                tf.keyboardType = .decimalPad
            }
        }
        alert.addAction(UIAlertAction(title: CWL("取消"), style: .cancel))
        alert.addAction(UIAlertAction(title: CWL("保存"), style: .default) { [weak self] _ in
            guard let self, let texts = alert.textFields else { return }
            func num(_ idx: Int, fallback: Double) -> Double {
                Double(texts[idx].text?.replacingOccurrences(of: "，", with: ",").trimmingCharacters(in: .whitespaces) ?? "") ?? fallback
            }
            var updated = self.data
            if live?.oilPercent == nil { updated.fuelLiters = max(0, num(0, fallback: updated.fuelLiters)) }
            if (live?.odometerKm ?? 0) <= 0 { updated.totalKm = max(0, Int(num(1, fallback: Double(updated.totalKm)))) }
            if (live?.avgFuelL100 ?? 0) <= 0 { updated.avgConsumption = max(0, num(2, fallback: updated.avgConsumption)) }
            updated.monthKm = max(0, Int(num(3, fallback: Double(updated.monthKm))))
            if live?.maintenanceRemainKm == nil { updated.maintenanceNextKm = max(0, Int(num(4, fallback: Double(updated.maintenanceNextKm)))) }
            let parts = (texts[5].text ?? "").split(separator: ",").compactMap { Double($0.trimmingCharacters(in: .whitespaces)) }
            if parts.count == 7 { updated.daily = parts }
            updated.updatedAt = Date().timeIntervalSince1970
            self.data = updated
            CarStatusStore.save(updated)
            self.render()
        })
        present(alert, animated: true)
    }

    private func goBack() {
        van.stop()
        if let nav = navigationController { nav.popViewController(animated: true) }
        else { dismiss(animated: true) }
    }
}

// MARK: - 车辆蓝牙（VAN）设备选择弹窗

private final class SYMVanPickerController: UIViewController, UITableViewDataSource, UITableViewDelegate {
    private let connection: SYMVanBLEConnection
    private var cancellable: AnyCancellable?
    private let statusLabel = UILabel()
    private let hintLabel = UILabel()
    private let table = UITableView(frame: .zero, style: .insetGrouped)
    private let refreshButton = UIButton(type: .system)
    private let actionButton = UIButton(type: .system)

    init(connection: SYMVanBLEConnection) {
        self.connection = connection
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
        case .reconnect, .connect, .discover:
            actionButton.setTitle(CWL("断开"), for: .normal)
            actionButton.setTitleColor(.systemRed, for: .normal)
            actionButton.isEnabled = true
        default:
            actionButton.setTitle(CWL("关闭"), for: .normal)
            actionButton.setTitleColor(.systemGray, for: .normal)
            actionButton.isEnabled = true
        }
    }

    @objc private func close() { dismiss(animated: true) }

    @objc private func rescan() { connection.scan() }

    private func toggleConnection() {
        switch connection.state.phase {
        case .streaming, .reconnect, .connect, .discover:
            connection.disconnect()
        case .failed:
            connection.retry()
        default:
            dismiss(animated: true)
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
            cell.selectionStyle = .none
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
