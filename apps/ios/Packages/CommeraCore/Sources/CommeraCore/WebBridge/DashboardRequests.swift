import Foundation

/// Only the store's dashboard and Flow can ask native code to authenticate Frappe API requests.
public struct DashboardRequests: Sendable {
    private let configuration: CommeraClientConfiguration

    public init(siteURL: URL) {
        configuration = CommeraClientConfiguration(baseURL: siteURL)
    }

    public func isDashboard(_ url: URL) -> Bool {
        guard isStoreURL(url) else { return false }
        return url.path == "/commera" || url.path.hasPrefix("/commera/")
            || url.path == "/flow" || url.path.hasPrefix("/flow/")
    }

    public func apiRequest(from page: URL, message: [String: Any]) -> URLRequest? {
        guard isDashboard(page),
              let target = message["url"] as? String, let url = URL(string: target),
              isStoreURL(url), url.path.hasPrefix("/api/"),
              let method = message["method"] as? String,
              ["GET", "POST", "PUT", "PATCH", "DELETE", "HEAD"].contains(method) else { return nil }

        var request = URLRequest(url: url)
        request.httpMethod = method
        request.httpShouldHandleCookies = false
        if let encoded = message["body"] as? String {
            guard method != "GET", method != "HEAD", let data = Data(base64Encoded: encoded) else { return nil }
            request.httpBody = data
        }
        for field in ["Accept", "Content-Type"] {
            request.setValue(message[field] as? String, forHTTPHeaderField: field)
        }
        return request
    }

    private func isStoreURL(_ url: URL) -> Bool {
        guard let scheme = url.scheme, ["https", "http"].contains(scheme.lowercased()),
              url.user == nil, url.password == nil, configuration.matchesOrigin(of: url) else { return false }
        let path = url.path(percentEncoded: false)
        return !path.contains("\\") && !path.split(separator: "/").contains("..")
    }
}
