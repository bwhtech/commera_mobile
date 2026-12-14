import Foundation

/// Store connection configuration for a single Commera Frappe site.
public struct CommeraClientConfiguration: Sendable, Equatable {
    public let baseURL: URL

    public init(baseURL: URL) {
        self.baseURL = baseURL
    }

    /// Canonical `scheme://host[:port]` origin used to scope Keychain tokens and Bearer headers.
    public var siteOrigin: String {
        let scheme = (baseURL.scheme ?? "https").lowercased()
        let host = (baseURL.host() ?? "").lowercased()
        if let port = baseURL.port {
            return "\(scheme)://\(host):\(port)"
        }
        return "\(scheme)://\(host)"
    }

    /// Returns true only when `targetURL` matches this store's exact scheme, host, and port.
    public func matchesOrigin(of targetURL: URL) -> Bool {
        let targetConfig = CommeraClientConfiguration(baseURL: targetURL)
        return targetConfig.siteOrigin == siteOrigin
    }
}
