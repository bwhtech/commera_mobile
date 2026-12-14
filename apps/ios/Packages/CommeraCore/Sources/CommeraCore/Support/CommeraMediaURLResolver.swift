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

    /// True only when `url` shares the store's exact scheme, host and port.
    public func isSameOrigin(_ url: URL) -> Bool {
        CommeraClientConfiguration(baseURL: baseURL).matchesOrigin(of: url)
    }
}
