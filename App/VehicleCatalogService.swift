import UIKit

struct VehicleCatalogManifest: Codable, Equatable {
    let schemaVersion: Int
    let updatedAt: String
    let brands: [VehicleCatalogBrandRef]
}

struct VehicleCatalogBrandRef: Codable, Equatable {
    let id: String
    let name: String
    let models: String
}

struct VehicleCatalogBrandInfo: Codable, Equatable {
    let id: String
    let name: String
}

struct VehicleCatalogColor: Codable, Equatable {
    let name: String
    let image: String
    let sourceImageUrl: String?
}

struct VehicleCatalogModel: Codable, Equatable {
    let id: String
    let name: String
    let code: String?
    let category: String?
    let group: String?
    let image: String
    let pageUrl: String?
    let sourceImageUrl: String?
    let status: String?
    let color: String?
    let colors: [VehicleCatalogColor]?

    var catalogColors: [VehicleCatalogColor] {
        if let colors, !colors.isEmpty { return colors }
        return [VehicleCatalogColor(name: color ?? CWL("默认配色"), image: image, sourceImageUrl: sourceImageUrl)]
    }

    var displayGroup: String {
        let value = group?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !value.isEmpty { return value }
        let category = category?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if category.contains("踏板") { return "踏板" }
        if category.contains("跨骑") || category.contains("骑式") { return "跨骑" }
        if category.contains("弯梁") { return "弯梁" }
        if category.contains("电动") { return "电动" }
        return category.isEmpty ? CWL("其他") : category
    }
}

struct VehicleCatalogBrandFile: Codable {
    let brand: VehicleCatalogBrandInfo
    let models: [VehicleCatalogModel]
}

struct VehicleCatalogBrand: Codable, Equatable {
    let id: String
    let name: String
    let models: [VehicleCatalogModel]
}

struct VehicleCatalogSnapshot: Codable {
    let manifest: VehicleCatalogManifest
    let brands: [VehicleCatalogBrand]
}

enum VehicleCatalogError: LocalizedError {
    case invalidResponse
    case unsupportedSchema
    case invalidData

    var errorDescription: String? {
        switch self {
        case .invalidResponse: return CWL("车型库服务器返回异常")
        case .unsupportedSchema: return CWL("车型库数据版本不兼容")
        case .invalidData: return CWL("车型库数据格式错误")
        }
    }
}

/// Remote catalog stored under `docs/catalog` of the CarWithinDash repository.
/// The app fetches the manifest and per-brand model lists, then lazily downloads
/// and caches transparent PNG images. Set `vehicleCatalogCustomBaseURL` in
/// UserDefaults to point at a self-hosted mirror (must be https and end with `/`).
enum VehicleCatalogService {
    static let customBaseURLKey = "vehicleCatalogCustomBaseURL"

    static var baseURLs: [URL] {
        var urls: [URL] = []
        if let custom = UserDefaults.standard.string(forKey: customBaseURLKey),
           let url = URL(string: custom), url.scheme == "https", url.absoluteString.hasSuffix("/") {
            urls.append(url)
        }
        urls += [
            // 合并上游时保留 fork 侧取值：国内 raw.githubusercontent.com 直连经常超时，
            // jsDelivr 最快最稳放首位；gh-proxy 镜像兜底；GitHub Pages 作第四级兜底。
            URL(string: "https://cdn.jsdelivr.net/gh/zhangguirong/CarWithinDash@main/docs/catalog/")!,
            URL(string: "https://raw.githubusercontent.com/zhangguirong/CarWithinDash/main/docs/catalog/")!,
            URL(string: "https://gh-proxy.com/https://raw.githubusercontent.com/zhangguirong/CarWithinDash/main/docs/catalog/")!,
            URL(string: "https://zhangguirong.github.io/CarWithinDash/catalog/")!
        ]
        return urls
    }

    private static let lastCheckKey = "vehicleCatalogLastCheck"
    private static let cacheFolderName = "VehicleCatalog"
    private static let imageCacheFolderName = "VehicleCatalogImages"
    private static let maxJSONBytes = 8 * 1024 * 1024
    private static let maxImageBytes = 8 * 1024 * 1024

    private static var supportDirectory: URL? {
        guard let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else { return nil }
        let dir = base.appendingPathComponent(cacheFolderName, isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    private static var imageDirectory: URL? {
        guard let base = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask).first else { return nil }
        let dir = base.appendingPathComponent(imageCacheFolderName, isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    private static var snapshotURL: URL? { supportDirectory?.appendingPathComponent("snapshot.json") }

    static func cachedSnapshot() -> VehicleCatalogSnapshot? {
        guard let url = snapshotURL, let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(VehicleCatalogSnapshot.self, from: data)
    }

    static func cachedImage(relativePath: String) -> UIImage? {
        guard let url = imageFileURL(for: relativePath) else { return nil }
        return UIImage(contentsOfFile: url.path)
    }

    static func clearImageCache() {
        guard let dir = imageDirectory else { return }
        try? FileManager.default.removeItem(at: dir)
    }

    static func imageFileURL(for relativePath: String) -> URL? {
        guard let dir = imageDirectory else { return nil }
        let name = relativePath.replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "..", with: "_")
        return dir.appendingPathComponent(name)
    }

    static func loadCatalog(forceRefresh: Bool) async throws -> VehicleCatalogSnapshot {
        if !forceRefresh, let cached = cachedSnapshot() {
            let last = UserDefaults.standard.object(forKey: lastCheckKey) as? Date
            if let last, Date().timeIntervalSince(last) < 6 * 3600 {
                return cached
            }
        }
        var lastError: Error?
        for base in baseURLs {
            do {
                let manifest: VehicleCatalogManifest = try await fetchJSON(
                    VehicleCatalogManifest.self,
                    from: base.appendingPathComponent("manifest.json")
                )
                guard manifest.schemaVersion == 1 else { throw VehicleCatalogError.unsupportedSchema }
                var brands: [VehicleCatalogBrand] = []
                for ref in manifest.brands {
                    let file: VehicleCatalogBrandFile = try await fetchJSON(
                        VehicleCatalogBrandFile.self,
                        from: base.appendingPathComponent(ref.models)
                    )
                    brands.append(VehicleCatalogBrand(id: ref.id, name: ref.name, models: file.models))
                }
                let snapshot = VehicleCatalogSnapshot(manifest: manifest, brands: brands)
                let previousUpdatedAt = cachedSnapshot()?.manifest.updatedAt
                if previousUpdatedAt != nil, previousUpdatedAt != manifest.updatedAt {
                    clearImageCache()
                }
                if let url = snapshotURL, let data = try? JSONEncoder().encode(snapshot) {
                    try? data.write(to: url, options: .atomic)
                }
                UserDefaults.standard.set(Date(), forKey: lastCheckKey)
                return snapshot
            } catch {
                lastError = error
            }
        }
        throw lastError ?? VehicleCatalogError.invalidResponse
    }

    static func downloadImage(relativePath: String) async -> UIImage? {
        if let cached = cachedImage(relativePath: relativePath) { return cached }
        for base in baseURLs {
            guard let url = URL(string: relativePath, relativeTo: base)?.absoluteURL else { continue }
            do {
                let request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 12)
                let (data, response) = try await URLSession.shared.data(for: request)
                guard let http = response as? HTTPURLResponse, http.statusCode == 200,
                      data.count > 0, data.count <= maxImageBytes,
                      let image = UIImage(data: data) else { continue }
                if let file = imageFileURL(for: relativePath) {
                    try? data.write(to: file, options: .atomic)
                }
                return image
            } catch {
                continue
            }
        }
        return nil
    }

    private static func fetchJSON<T: Decodable>(_ type: T.Type, from url: URL) async throws -> T {
        // 首选源失败要尽快回退，超时不宜过长；jsDelivr 国内实测 <1s，8s 足够覆盖慢网络。
        let request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 8)
        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse, http.statusCode == 200,
              data.count > 0, data.count <= maxJSONBytes else {
            throw VehicleCatalogError.invalidResponse
        }
        do {
            return try JSONDecoder().decode(type, from: data)
        } catch {
            throw VehicleCatalogError.invalidData
        }
    }
}
