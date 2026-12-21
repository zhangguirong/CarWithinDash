import Foundation

final class UpdateStub: URLProtocol {
    static var responses: [String: (Int, Data)] = [:]
    static var requests: [String] = []
    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func startLoading() {
        let url = request.url!
        Self.requests.append(url.absoluteString)
        let (status, data) = Self.responses[url.absoluteString] ?? (404, Data())
        client?.urlProtocol(self, didReceive: HTTPURLResponse(url: url, statusCode: status, httpVersion: nil, headerFields: nil)!, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: data)
        client?.urlProtocolDidFinishLoading(self)
    }
    override func stopLoading() {}
}

@main
struct UpdateSmoke {
    static func main() async throws {
        let base = "https://github.com/zhangguirong/CarWithinDash/releases/download/v1.0.1/"
        let api = "https://api.github.com/repos/zhangguirong/CarWithinDash/releases/latest"
        let checksum = String(repeating: "a", count: 64)
        var manifest: [String: Any] = ["schemaVersion": 1, "product": "CarWithin", "platform": "ios",
            "version": "1.0.1", "build": 13, "minimumOSVersion": "16.4", "releaseTag": "v1.0.1",
            "ipaName": "CarWithin.ipa", "size": 100, "sha256": checksum, "notes": "Short summary"]
        var release: [String: Any] = ["id": 1, "tag_name": "v1.0.1", "body": "Full release notes",
            "draft": false, "prerelease": false, "assets": [
                ["id": 2, "name": "CarWithin.ipa", "size": 100, "browser_download_url": base + "CarWithin.ipa"],
                ["id": 3, "name": "ios-update.json", "size": 800, "browser_download_url": base + "ios-update.json"]]]
        func publish() throws {
            UpdateStub.responses[api] = (200, try JSONSerialization.data(withJSONObject: release))
            UpdateStub.responses[base + "ios-update.json"] = (200, try JSONSerialization.data(withJSONObject: manifest))
        }
        try publish()
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [UpdateStub.self]
        let service = AppReleaseService(session: URLSession(configuration: configuration))
        let latest = try await service.latest()
        assert(latest.update?.notes == "Short summary" && latest.body == "Full release notes")
        assert(latest.ipa?.sha256 == checksum)
        assert(latest.update?.localizedNotes(english: true) == "Short summary")
        manifest["notesEn"] = "English summary"
        try publish()
        let bilingual = try await service.latest()
        assert(bilingual.update?.localizedNotes(english: true) == "English summary")
        assert(bilingual.update?.localizedNotes(english: false) == "Short summary")
        manifest["notesEn"] = "  \n "
        try publish()
        let blankEnglish = try await service.latest()
        assert(blankEnglish.update?.localizedNotes(english: true) == "Short summary")
        manifest.removeValue(forKey: "notesEn")
        try publish()
        UpdateStub.requests.removeAll()
        _ = try await service.latest()
        let suite = "CarWithin.UpdateSmoke." + UUID().uuidString
        let defaults = UserDefaults(suiteName: suite)!
        defer { defaults.removePersistentDomain(forName: suite) }
        let policy = AppUpdatePolicy(defaults: defaults)
        assert(policy.shouldOffer(latest, installedBuild: 12))
        assert(!policy.shouldOffer(latest, installedBuild: 13))
        assert(!policy.shouldOffer(latest, installedBuild: 14))
        var lowerVersion = latest
        lowerVersion.update = IOSUpdateMetadata(schemaVersion: 1, product: "CarWithin", platform: "ios", version: "0.1.0",
            build: 14, minimumOSVersion: "16.4", releaseTag: "v0.1.0", ipaName: "CarWithin.ipa", size: 100, sha256: checksum, notes: "Test")
        assert(policy.shouldOffer(lowerVersion, installedBuild: 13), "Only build controls ordering")
        policy.ignore(latest)
        assert(!policy.shouldOffer(latest, installedBuild: 12))
        assert(policy.shouldOffer(lowerVersion, installedBuild: 12), "Ignoring build 13 must not hide build 14")
        policy.succeeded(now: 100_000)
        assert(!policy.shouldCheck(now: 100_001))
        assert(policy.shouldCheck(now: 100_000 + 86400))
        _ = try await service.latest()
        assert(UpdateStub.requests.filter { $0 == base + "ios-update.json" }.count == 2)
        _ = try await service.latestTag()
        assert(UpdateStub.requests.filter { $0 == base + "ios-update.json" }.count == 2, "Browsing history must not count as checking")
        manifest["product"] = "OtherApp"
        try publish()
        do { _ = try await service.latest(); fatalError("Foreign product accepted") }
        catch ReleaseError.invalid {}
        manifest["product"] = "CarWithin"
        manifest["size"] = 101
        try publish()
        do { _ = try await service.latest(); fatalError("Mismatched IPA size accepted") }
        catch ReleaseError.invalid {}
        release["assets"] = [["id": 2, "name": "CarWithin.ipa", "size": 100, "browser_download_url": base + "CarWithin.ipa"]]
        try publish()
        do { _ = try await service.latest(); fatalError("Missing manifest accepted") }
        catch ReleaseError.missingMetadata {}

        // Static-manifest fallback: API failure falls back to the main-branch manifest, same schema.
        manifest["size"] = 100
        release["assets"] = [["id": 2, "name": "CarWithin.ipa", "size": 100, "browser_download_url": base + "CarWithin.ipa"],
                             ["id": 3, "name": "ios-update.json", "size": 800, "browser_download_url": base + "ios-update.json"]]
        try publish()
        UpdateStub.responses[api] = (500, Data())
        let staticURL = "https://cdn.jsdelivr.net/gh/\(AppRelease.repoSlug)@main/updates/ios-update.json"
        UpdateStub.responses[staticURL] = (200, try JSONSerialization.data(withJSONObject: manifest))
        let fallback = try await service.latest()
        assert(fallback.update?.build == 13 && fallback.body.isEmpty, "Static manifest fallback works")

        // Download candidates: canonical first, then mirror prefixes; custom https prefixes override defaults.
        let mirrorSuite = "CarWithin.UpdateSmoke.Mirror." + UUID().uuidString
        let mirrorDefaults = UserDefaults(suiteName: mirrorSuite)!
        defer { mirrorDefaults.removePersistentDomain(forName: mirrorSuite) }
        let canonical = URL(string: "https://github.com/\(AppRelease.repoSlug)/releases/download/v1.0.1/CarWithin.ipa")!
        let defaultCandidates = AppReleaseService.downloadCandidates(for: canonical, defaults: mirrorDefaults)
        assert(defaultCandidates.first == canonical && defaultCandidates.count == 3, "Canonical URL stays first")
        mirrorDefaults.set("https://mirror.example/, not-a-scheme", forKey: "releaseMirrorPrefixes")
        let customCandidates = AppReleaseService.downloadCandidates(for: canonical, defaults: mirrorDefaults)
        assert(customCandidates == [canonical, URL(string: "https://mirror.example/" + canonical.absoluteString)!],
               "Custom mirror prefixes override defaults and reject non-https entries")
        print("JSON discovery, strict validation, build-only ordering, ignore and fetch-count checks passed")
        print("Static-manifest fallback and mirror download candidates passed")
    }
}
