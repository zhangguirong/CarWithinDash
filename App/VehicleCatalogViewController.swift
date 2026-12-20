import UIKit

final class VehicleCatalogCell: UITableViewCell {
    private let thumb = UIImageView()
    private let nameLabel = UILabel()
    private let detailLabel = UILabel()
    private let checkView = UIImageView()
    private(set) var imagePath: String?

    override init(style: UITableViewCell.CellStyle, reuseIdentifier: String?) {
        super.init(style: style, reuseIdentifier: reuseIdentifier)
        selectionStyle = .default
        thumb.contentMode = .scaleAspectFit
        thumb.backgroundColor = DashboardPalette.pillBackground
        thumb.layer.cornerRadius = 10
        thumb.layer.cornerCurve = .continuous
        thumb.clipsToBounds = true
        thumb.translatesAutoresizingMaskIntoConstraints = false
        nameLabel.font = .systemFont(ofSize: 15, weight: .semibold)
        nameLabel.numberOfLines = 1
        nameLabel.lineBreakMode = .byTruncatingTail
        nameLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        detailLabel.font = .systemFont(ofSize: 12, weight: .regular)
        detailLabel.textColor = .secondaryLabel
        detailLabel.numberOfLines = 2
        detailLabel.lineBreakMode = .byTruncatingTail
        detailLabel.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        checkView.contentMode = .scaleAspectFit
        checkView.translatesAutoresizingMaskIntoConstraints = false
        let textStack = UIStackView(arrangedSubviews: [nameLabel, detailLabel])
        textStack.axis = .vertical
        textStack.alignment = .fill
        textStack.spacing = 3
        textStack.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        textStack.translatesAutoresizingMaskIntoConstraints = false
        let stack = UIStackView(arrangedSubviews: [thumb, textStack, checkView])
        stack.axis = .horizontal
        stack.alignment = .center
        stack.spacing = 12
        stack.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: contentView.layoutMarginsGuide.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: contentView.layoutMarginsGuide.trailingAnchor),
            stack.topAnchor.constraint(equalTo: contentView.topAnchor, constant: 8),
            stack.bottomAnchor.constraint(equalTo: contentView.bottomAnchor, constant: -8),
            thumb.widthAnchor.constraint(equalToConstant: 78),
            thumb.heightAnchor.constraint(equalToConstant: 62),
            checkView.widthAnchor.constraint(equalToConstant: 20),
            checkView.heightAnchor.constraint(equalToConstant: 20)
        ])
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    func configure(model: VehicleCatalogModel, selected: Bool, image: UIImage?) {
        imagePath = model.image
        nameLabel.text = model.name
        var parts: [String] = []
        if let code = model.code, !code.isEmpty, code != model.name { parts.append(code) }
        let category = model.displayGroup
        if !category.isEmpty { parts.append(category) }
        let colorCount = model.catalogColors.count
        if colorCount > 1 { parts.append(CWL("{1} 种颜色", [String(colorCount)])) }
        if let status = model.status, !status.isEmpty { parts.append(status) }
        detailLabel.text = parts.joined(separator: " · ")
        checkView.image = selected ? UIImage(systemName: "checkmark.circle.fill") : nil
        checkView.tintColor = .systemBlue
        thumb.image = image
        thumb.isHidden = false
    }

    func setImage(_ image: UIImage?) {
        thumb.image = image
    }
}

final class VehicleCatalogViewController: UIViewController, UITableViewDataSource, UITableViewDelegate, UISearchResultsUpdating {
    var onSelect: ((VehicleCatalogBrand, VehicleCatalogModel, VehicleCatalogColor) -> Void)?
    private let selectedBrandId: String?
    private let selectedModelId: String?
    private let tableView = UITableView(frame: .zero, style: .insetGrouped)
    private let refreshControl = UIRefreshControl()
    private let searchController = UISearchController(searchResultsController: nil)
    private let brandFilter = UISegmentedControl(items: [CWL("全部")])
    private let statusLabel = UILabel()
    private let headerContainer = UIView()
    private var snapshot: VehicleCatalogSnapshot?
    private var sections: [(brand: VehicleCatalogBrand, group: String, models: [VehicleCatalogModel])] = []
    private var imageCache: [String: UIImage] = [:]
    private var loadingImages = Set<String>()
    private var loadTask: Task<Void, Never>?
    private var searchText = ""
    private var brandFilterIndex = 0

    init(selectedBrandId: String?, selectedModelId: String?, onSelect: @escaping (VehicleCatalogBrand, VehicleCatalogModel, VehicleCatalogColor) -> Void) {
        self.selectedBrandId = selectedBrandId
        self.selectedModelId = selectedModelId
        self.onSelect = onSelect
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) is not supported") }

    override func viewDidLoad() {
        super.viewDidLoad()
        title = CWL("选择车型")
        navigationItem.largeTitleDisplayMode = .never
        view.backgroundColor = .systemGroupedBackground

        tableView.translatesAutoresizingMaskIntoConstraints = false
        tableView.dataSource = self
        tableView.delegate = self
        tableView.rowHeight = UITableView.automaticDimension
        tableView.estimatedRowHeight = 80
        tableView.register(VehicleCatalogCell.self, forCellReuseIdentifier: "VehicleCatalogCell")
        tableView.refreshControl = refreshControl
        refreshControl.addTarget(self, action: #selector(refreshTapped), for: .valueChanged)
        view.addSubview(tableView)
        NSLayoutConstraint.activate([
            tableView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            tableView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            tableView.topAnchor.constraint(equalTo: view.topAnchor),
            tableView.bottomAnchor.constraint(equalTo: view.bottomAnchor)
        ])

        searchController.searchResultsUpdater = self
        searchController.obscuresBackgroundDuringPresentation = false
        searchController.searchBar.placeholder = CWL("搜索车型或型号")
        navigationItem.searchController = searchController
        navigationItem.hidesSearchBarWhenScrolling = false
        definesPresentationContext = true
        navigationItem.rightBarButtonItem = UIBarButtonItem(image: UIImage(systemName: "arrow.clockwise"), style: .plain, target: self, action: #selector(refreshTapped))

        statusLabel.font = .systemFont(ofSize: 12, weight: .medium)
        statusLabel.textColor = .secondaryLabel
        statusLabel.numberOfLines = 0
        statusLabel.text = CWL("正在读取 GitHub 官方车型库…")
        brandFilter.addTarget(self, action: #selector(brandFilterChanged), for: .valueChanged)
        brandFilter.translatesAutoresizingMaskIntoConstraints = false
        statusLabel.translatesAutoresizingMaskIntoConstraints = false
        headerContainer.addSubview(brandFilter)
        headerContainer.addSubview(statusLabel)
        NSLayoutConstraint.activate([
            brandFilter.leadingAnchor.constraint(equalTo: headerContainer.leadingAnchor, constant: 20),
            brandFilter.trailingAnchor.constraint(equalTo: headerContainer.trailingAnchor, constant: -20),
            brandFilter.topAnchor.constraint(equalTo: headerContainer.topAnchor, constant: 6),
            brandFilter.heightAnchor.constraint(equalToConstant: 34),
            statusLabel.leadingAnchor.constraint(equalTo: headerContainer.leadingAnchor, constant: 20),
            statusLabel.trailingAnchor.constraint(equalTo: headerContainer.trailingAnchor, constant: -20),
            statusLabel.topAnchor.constraint(equalTo: brandFilter.bottomAnchor, constant: 8),
            statusLabel.bottomAnchor.constraint(equalTo: headerContainer.bottomAnchor, constant: -4)
        ])
        updateTableHeaderLayout()

        if let cached = VehicleCatalogService.cachedSnapshot() {
            apply(cached, status: nil)
        }
        loadCatalog(forceRefresh: true)
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        guard let header = tableView.tableHeaderView else { return }
        if abs(header.frame.width - tableView.bounds.width) > 0.5 {
            updateTableHeaderLayout()
        }
    }

    private func updateTableHeaderLayout() {
        let width = max(1, tableView.bounds.width > 0 ? tableView.bounds.width : UIScreen.main.bounds.width)
        headerContainer.frame = CGRect(x: 0, y: 0, width: width, height: 82)
        headerContainer.layoutIfNeeded()
        let fitted = headerContainer.systemLayoutSizeFitting(
            CGSize(width: width, height: 0),
            withHorizontalFittingPriority: .required,
            verticalFittingPriority: .fittingSizeLevel
        )
        let height = max(82, ceil(fitted.height))
        headerContainer.frame = CGRect(x: 0, y: 0, width: width, height: height)
        tableView.tableHeaderView = headerContainer
    }

    @objc private func refreshTapped() {
        loadCatalog(forceRefresh: true)
    }

    @objc private func brandFilterChanged() {
        brandFilterIndex = brandFilter.selectedSegmentIndex
        rebuildSections()
        tableView.reloadData()
    }

    private func loadCatalog(forceRefresh: Bool) {
        loadTask?.cancel()
        if !forceRefresh, let cached = VehicleCatalogService.cachedSnapshot() {
            apply(cached, status: nil)
        }
        statusLabel.text = CWL("正在更新车型库…")
        updateTableHeaderLayout()
        loadTask = Task { [weak self] in
            do {
                let snapshot = try await VehicleCatalogService.loadCatalog(forceRefresh: forceRefresh)
                await MainActor.run {
                    guard let self else { return }
                    self.apply(snapshot, status: nil)
                    self.refreshControl.endRefreshing()
                }
            } catch {
                await MainActor.run {
                    guard let self else { return }
                    self.refreshControl.endRefreshing()
                    if self.snapshot == nil {
                        self.statusLabel.text = CWL("车型库加载失败：{1}", [error.localizedDescription])
                    } else {
                        self.statusLabel.text = CWL("刷新失败，显示本地缓存")
                    }
                    self.updateTableHeaderLayout()
                }
            }
        }
    }

    private func apply(_ snapshot: VehicleCatalogSnapshot, status: String?) {
        if self.snapshot?.manifest.updatedAt != snapshot.manifest.updatedAt {
            imageCache.removeAll()
        }
        self.snapshot = snapshot
        let titles = [CWL("全部")] + snapshot.brands.map(\.name)
        brandFilter.removeAllSegments()
        titles.enumerated().forEach { brandFilter.insertSegment(withTitle: $0.element, at: $0.offset, animated: false) }
        brandFilterIndex = min(max(0, brandFilterIndex), max(0, titles.count - 1))
        brandFilter.selectedSegmentIndex = brandFilterIndex
        statusLabel.text = status ?? CWL("更新于 {1} · 数据来自 GitHub 官方车型库", [snapshot.manifest.updatedAt])
        updateTableHeaderLayout()
        rebuildSections()
        tableView.reloadData()
    }

    private func rebuildSections() {
        guard let snapshot else { sections = []; return }
        let query = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let order = [CWL("踏板"), CWL("跨骑"), CWL("弯梁"), CWL("电动"), CWL("公务"), CWL("联名/其他"), CWL("其他")]
        var result: [(brand: VehicleCatalogBrand, group: String, models: [VehicleCatalogModel])] = []
        for brand in snapshot.brands {
            if brandFilterIndex > 0, snapshot.brands.indices.contains(brandFilterIndex - 1),
               snapshot.brands[brandFilterIndex - 1].id != brand.id { continue }
            let models = brand.models.filter { model in
                guard !query.isEmpty else { return true }
                return model.name.lowercased().contains(query)
                    || (model.code ?? "").lowercased().contains(query)
                    || model.displayGroup.lowercased().contains(query)
                    || (model.category ?? "").lowercased().contains(query)
            }
            let grouped = Dictionary(grouping: models, by: \.displayGroup)
            let keys = grouped.keys.sorted { a, b in
                let ia = order.firstIndex(of: a) ?? order.count
                let ib = order.firstIndex(of: b) ?? order.count
                return ia == ib ? a < b : ia < ib
            }
            for key in keys {
                if let items = grouped[key], !items.isEmpty {
                    result.append((brand: brand, group: key, models: items))
                }
            }
        }
        sections = result
    }

    func updateSearchResults(for searchController: UISearchController) {
        searchText = searchController.searchBar.text ?? ""
        rebuildSections()
        tableView.reloadData()
    }

    func numberOfSections(in tableView: UITableView) -> Int { sections.count }

    func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        sections[section].models.count
    }

    func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        "\(sections[section].brand.name) · \(sections[section].group)（\(sections[section].models.count)）"
    }

    func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = tableView.dequeueReusableCell(withIdentifier: "VehicleCatalogCell", for: indexPath) as! VehicleCatalogCell
        let brand = sections[indexPath.section].brand
        let model = sections[indexPath.section].models[indexPath.row]
        let selected = selectedBrandId == brand.id && selectedModelId == model.id
        let cached = imageCache[model.image] ?? VehicleCatalogService.cachedImage(relativePath: model.image)
        if let cached { imageCache[model.image] = cached }
        cell.configure(model: model, selected: selected, image: cached)
        if cached == nil, !loadingImages.contains(model.image) {
            loadingImages.insert(model.image)
            let path = model.image
            Task { [weak self] in
                let image = await VehicleCatalogService.downloadImage(relativePath: path)
                await MainActor.run {
                    guard let self else { return }
                    self.loadingImages.remove(path)
                    if let image {
                        self.imageCache[path] = image
                        for visible in self.tableView.visibleCells {
                            if let catalogCell = visible as? VehicleCatalogCell, catalogCell.imagePath == path {
                                catalogCell.setImage(image)
                            }
                        }
                    }
                }
            }
        }
        return cell
    }

    func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        let brand = sections[indexPath.section].brand
        let model = sections[indexPath.section].models[indexPath.row]
        let colors = model.catalogColors
        if colors.count <= 1 {
            choose(brand: brand, model: model, color: colors.first ?? VehicleCatalogColor(name: model.color ?? CWL("默认配色"), image: model.image, sourceImageUrl: model.sourceImageUrl))
            return
        }
        let alert = UIAlertController(title: CWL("选择颜色"), message: model.name, preferredStyle: .actionSheet)
        for color in colors {
            alert.addAction(UIAlertAction(title: color.name, style: .default) { [weak self] _ in
                self?.choose(brand: brand, model: model, color: color)
            })
        }
        alert.addAction(UIAlertAction(title: CWL("取消"), style: .cancel))
        if let pop = alert.popoverPresentationController {
            pop.sourceView = tableView
            pop.sourceRect = tableView.rectForRow(at: indexPath)
        }
        present(alert, animated: true)
    }

    private func choose(brand: VehicleCatalogBrand, model: VehicleCatalogModel, color: VehicleCatalogColor) {
        onSelect?(brand, model, color)
        navigationController?.popViewController(animated: true)
    }
}
