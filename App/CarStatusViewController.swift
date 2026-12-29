import UIKit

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
    private var chartBars: [UIView] = []

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = DashboardPalette.backgroundBottom
        gradient.startPoint = CGPoint(x: 0.5, y: 0)
        gradient.endPoint = CGPoint(x: 0.5, y: 1)
        view.layer.insertSublayer(gradient, at: 0)
        buildNav()
        buildBody()
        applyTraitColors()
        render()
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
        for card in stack.arrangedSubviews {
            card.backgroundColor = DashboardPalette.cardTop.resolvedColor(with: trait)
            card.layer.borderColor = DashboardPalette.cardBorder.resolvedColor(with: trait).cgColor
        }
        fuelPercentLabel.textColor = DashboardPalette.primaryText.resolvedColor(with: trait)
        fuelValueLabel.textColor = DashboardPalette.secondaryText.resolvedColor(with: trait)
        rangeLabel.textColor = DashboardPalette.accent.resolvedColor(with: trait)
        updatedLabel.textColor = DashboardPalette.tertiaryText.resolvedColor(with: trait)
        ringTrack.strokeColor = DashboardPalette.pillBackground.resolvedColor(with: trait).cgColor
        ringFill.strokeColor = DashboardPalette.statusGreen.resolvedColor(with: trait).cgColor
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
            edit.centerYAnchor.constraint(equalTo: nav.centerYAnchor)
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
        stack.addArrangedSubview(stats)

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

    private func render() {
        let pct = data.fuelPercent
        fuelPercentLabel.text = "\(pct)%"
        fuelValueLabel.text = CWL("剩余 {1} L / 油箱 {2} L", [CarStatusData.trimNumber(data.fuelLiters), CarStatusData.trimNumber(data.tankLiters)])
        rangeLabel.text = CWL("预估续航 {1} km", [String(data.estimatedRangeKm)])
        ringFill.strokeEnd = CGFloat(pct) / 100

        let stats = stack.arrangedSubviews[1]
        let km = String(format: "%,d", locale: Locale(identifier: "en_US_POSIX"), data.totalKm)
        let avg = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), data.avgConsumption)
        (stats.viewWithTag(100) as? UILabel)?.text = km
        (stats.viewWithTag(200) as? UILabel)?.text = "km · " + CWL("累计骑行")
        (stats.viewWithTag(101) as? UILabel)?.text = avg
        (stats.viewWithTag(201) as? UILabel)?.text = "L/100km · " + CWL("近 500 km")
        (stats.viewWithTag(102) as? UILabel)?.text = "\(data.monthKm)"
        (stats.viewWithTag(202) as? UILabel)?.text = "km · " + CWL("共 {1} 次骑行", [String(data.monthTrips)])

        let maxDaily = max(0.1, data.daily.max() ?? 0.1)
        for (i, bar) in chartBars.enumerated() {
            let value = i < data.daily.count ? data.daily[i] : 0
            let ratio = max(0.08, min(1, CGFloat(value / maxDaily)))
            bar.constraints.filter { $0.firstAttribute == .height }.forEach { $0.constant = 88 * ratio }
        }
        let record = stack.arrangedSubviews[3]
        (record.viewWithTag(300) as? UILabel)?.text =
            CWL("上次加油 {1} · {2} · {3} L", [data.lastRefuelDate, data.lastRefuelGrade, CarStatusData.trimNumber(data.lastRefuelLiters)])
            + "\n" + CWL("距离下次保养还有 {1} km", [String(data.maintenanceRemainKm)])
        if data.updatedAt > 0 {
            let df = DateFormatter()
            df.dateFormat = "HH:mm"
            updatedLabel.text = CWL("更新于 {1}", [df.string(from: Date(timeIntervalSince1970: data.updatedAt))])
        } else {
            updatedLabel.text = CWL("示例数据 · 点右上角更新")
        }
    }

    private func openEditor() {
        let alert = UIAlertController(title: CWL("更新车况记录"), message: CWL("数据仅保存在本机，用于车况展示。"), preferredStyle: .alert)
        let dailyText = data.daily.map { CarStatusData.trimNumber($0) }.joined(separator: ",")
        let fields: [(String, String)] = [
            (CWL("剩余油量 (L)"), CarStatusData.trimNumber(data.fuelLiters)),
            (CWL("总里程 (km)"), String(data.totalKm)),
            (CWL("平均油耗 (L/100km)"), CarStatusData.trimNumber(data.avgConsumption)),
            (CWL("本月里程 (km)"), String(data.monthKm)),
            (CWL("下次保养里程 (km)"), String(data.maintenanceNextKm)),
            (CWL("近 7 天油耗，逗号分隔"), dailyText)
        ]
        for (title, value) in fields {
            alert.addTextField { tf in
                tf.placeholder = title
                tf.text = value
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
            updated.fuelLiters = max(0, num(0, fallback: updated.fuelLiters))
            updated.totalKm = max(0, Int(num(1, fallback: Double(updated.totalKm))))
            updated.avgConsumption = max(0, num(2, fallback: updated.avgConsumption))
            updated.monthKm = max(0, Int(num(3, fallback: Double(updated.monthKm))))
            updated.maintenanceNextKm = max(0, Int(num(4, fallback: Double(updated.maintenanceNextKm))))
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
        if let nav = navigationController { nav.popViewController(animated: true) }
        else { dismiss(animated: true) }
    }
}
