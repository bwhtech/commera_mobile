import Foundation

/// Resolves Frappe file paths (`/files/x.jpg`, `/private/files/x.jpg`, `files/x.jpg`) or absolute image
/// URLs against a store origin, and reports whether a resolved URL may carry that store's credentials.
public struct CommeraMediaURLResolver: Sendable, Equatable {
    public let baseURL: URL

    public init(baseURL: URL) {
        self.baseURL = baseURL
    }

    public func resolve(_ path: String?) -> URL? {
        guard let trimmed = path?.trimmingCharacters(in: .whitespacesAndNewlines), !trimmed.isEmpty else {
            return nil
        }

        let lowercased = trimmed.lowercased()
        if lowercased.hasPrefix("http://") || lowercased.hasPrefix("https://") {
            return URL(string: trimmed)
        }
        if trimmed.hasPrefix("//") {
            return URL(string: "\(baseURL.scheme ?? "https"):\(trimmed)")
        }

        let relative = trimmed.hasPrefix("/") ? String(trimmed.dropFirst()) : trimmed
        let root = baseURL.appending(path: "")
        if let url = URL(string: relative, relativeTo: root) {
            return url.absoluteURL
        }
        guard let encoded = relative.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) else {
            return nil
        }
        return URL(string: encoded, relativeTo: root)?.absoluteURL
    }

    /// The store's smaller copy of a public photo, or `nil` when it can't make one.
    public func resizedURL(_ url: URL, width: Double) -> URL? {
        let path = url.path(percentEncoded: false)
        guard isSameOrigin(url), path.hasPrefix("/files/"), !path.hasPrefix("/files/commera-images/"),
              ["jpg", "jpeg", "png", "webp"].contains(url.pathExtension.lowercased()),
              let width = [160, 320, 480, 640, 960, 1280, 1920].first(where: { Double($0) >= width * 0.9 }) else {
            return nil
        }
        return baseURL.appending(path: "api/v2/method/commera.api.storefront.images.get_resized_image")
            .appending(queryItems: [URLQueryItem(name: "path", value: path), URLQueryItem(name: "width", value: "\(width)")])
    }

    /// True only when `url` shares the store's exact scheme, host and port.
    public func isSameOrigin(_ url: URL) -> Bool {
        CommeraClientConfiguration(baseURL: baseURL).matchesOrigin(of: url)
    }
}
