import Foundation

/// Frappe authenticates the Engine.IO session from its first HTTP request. The page
/// can request a handshake, but cannot choose where we send the store credential.
extension DashboardRequests {
    public var flowBootURL: URL { configuration.baseURL.appending(path: "flow") }

    /// On a separate socket port, verify the port against the store's authenticated
    /// /flow response, independently of any URL or script supplied by WebKit.
    public func flowHandshake(origin: String, bootHTML: String? = nil) -> URLRequest? {
        guard var endpoint = URLComponents(string: configuration.siteOrigin) else { return nil }
        var siteName: String?
        if origin != configuration.siteOrigin {
            guard configuration.baseURL.port != nil, let bootHTML,
                  let boot = Boot(html: bootHTML), (1...65535).contains(boot.port) else { return nil }
            endpoint.port = boot.port
            siteName = boot.siteName
        }
        guard endpoint.string == origin else { return nil }
        endpoint.path = "/socket.io/"
        endpoint.query = "EIO=4&transport=polling&b64=1"
        guard let url = endpoint.url else { return nil }
        var request = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData)
        request.httpShouldHandleCookies = false
        request.setValue(configuration.siteOrigin, forHTTPHeaderField: "Origin")
        request.setValue(siteName, forHTTPHeaderField: "X-Frappe-Site-Name")
        return request
    }

    private struct Boot: Decodable {
        let siteName: String
        let port: Int

        enum CodingKeys: String, CodingKey {
            case siteName = "site_name"
            case port = "socketio_port"
        }

        init(from decoder: Decoder) throws {
            let values = try decoder.container(keyedBy: CodingKeys.self)
            siteName = try values.decode(String.self, forKey: .siteName)
            if let number = try? values.decode(Int.self, forKey: .port) {
                port = number
            } else {
                port = Int(try values.decode(String.self, forKey: .port)) ?? 0
            }
        }

        init?(html: String) {
            let prefix = "const boot = "
            guard let line = html.split(whereSeparator: \.isNewline).lazy
                .map({ $0.trimmingCharacters(in: .whitespaces) })
                .first(where: { $0.hasPrefix(prefix) && $0.hasSuffix(";") }),
                let boot = try? JSONDecoder().decode(Self.self, from: Data(line.dropFirst(prefix.count).dropLast().utf8))
            else { return nil }
            self = boot
        }
    }
}
