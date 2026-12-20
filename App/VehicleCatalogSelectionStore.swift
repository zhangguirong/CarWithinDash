import UIKit

/// A catalog pick persisted for the home vehicle card. Presentation only; it does not
/// change any CarPlay or instrument protocol setting. Keys match the upstream HondaDash
/// `VehicleProfileStore` so a shared UserDefaults suite stays compatible.
struct DashboardCatalogSelection: Equatable {
    let brandId: String
    let brandName: String
    let modelId: String
    let modelName: String
    let colorName: String
    let imagePath: String
}

enum VehicleCatalogSelectionStore {
    private static let brandIdKey = "dashboardCatalogBrandId"
    private static let brandNameKey = "dashboardCatalogBrandName"
    private static let modelIdKey = "dashboardCatalogModelId"
    private static let modelNameKey = "dashboardCatalogModelName"
    private static let colorNameKey = "dashboardCatalogColorName"
    private static let imagePathKey = "dashboardCatalogImagePath"
    private static let customImageKey = "dashboardVehicleImagePNG"

    private static var keys: [String] {
        [brandIdKey, brandNameKey, modelIdKey, modelNameKey, colorNameKey, imagePathKey]
    }

    static var selection: DashboardCatalogSelection? {
        let store = UserDefaults.standard
        guard let brandId = store.string(forKey: brandIdKey),
              let modelId = store.string(forKey: modelIdKey),
              let imagePath = store.string(forKey: imagePathKey) else { return nil }
        return DashboardCatalogSelection(
            brandId: brandId,
            brandName: store.string(forKey: brandNameKey) ?? "",
            modelId: modelId,
            modelName: store.string(forKey: modelNameKey) ?? "",
            colorName: store.string(forKey: colorNameKey) ?? "",
            imagePath: imagePath
        )
    }

    static func save(brand: VehicleCatalogBrand, model: VehicleCatalogModel, color: VehicleCatalogColor) {
        let store = UserDefaults.standard
        keys.forEach { store.removeObject(forKey: $0) }
        store.set(brand.id, forKey: brandIdKey)
        store.set(brand.name, forKey: brandNameKey)
        store.set(model.id, forKey: modelIdKey)
        store.set(model.name, forKey: modelNameKey)
        store.set(color.name, forKey: colorNameKey)
        store.set(color.image, forKey: imagePathKey)
        // An official catalog image replaces a photo chosen from the album.
        store.removeObject(forKey: customImageKey)
    }

    static func clear() {
        keys.forEach { UserDefaults.standard.removeObject(forKey: $0) }
    }

    static var imageSourceDescription: String {
        if let selection {
            let brand = selection.brandName.isEmpty ? "" : selection.brandName + " "
            let color = selection.colorName.isEmpty ? "" : " · " + selection.colorName
            return CWL("官方车型库 · {1}", [brand + selection.modelName + color])
        }
        if DashboardVehicleStore.customImage != nil { return CWL("自选图片") }
        return CWL("未设置")
    }

    /// Priority: selected official catalog image (downloaded and cached locally) → user photo.
    static var heroImage: UIImage? {
        if let selection, let image = VehicleCatalogService.cachedImage(relativePath: selection.imagePath) {
            return image
        }
        return DashboardVehicleStore.customImage
    }
}
