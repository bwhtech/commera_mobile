import CryptoKit
import Foundation

/// The last good reply for each store address, kept in Caches so the app can open without a connection.
public struct SavedResponses: Sendable {
    private let directory: URL

    public init(directory: URL = .cachesDirectory.appending(path: "StoreResponses")) {
        self.directory = directory
    }

    public func data(for url: URL) -> Data? {
        try? Data(contentsOf: file(for: url))
    }

    public func save(_ data: Data, for url: URL) {
        let file = file(for: url)
        try? FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        #if os(iOS)
        try? data.write(to: file, options: [.atomic, .completeFileProtection])
        #else
        try? data.write(to: file, options: .atomic)
        #endif
    }

    public func removeAll(for siteOrigin: String) {
        try? FileManager.default.removeItem(at: folder(for: siteOrigin))
    }

    private func file(for url: URL) -> URL {
        folder(for: CommeraClientConfiguration(baseURL: url).siteOrigin).appending(path: Self.name(for: url.absoluteString))
    }

    private func folder(for siteOrigin: String) -> URL {
        directory.appending(path: Self.name(for: siteOrigin))
    }

    private static func name(for text: String) -> String {
        SHA256.hash(data: Data(text.utf8)).map { String(format: "%02x", $0) }.joined()
    }
}
