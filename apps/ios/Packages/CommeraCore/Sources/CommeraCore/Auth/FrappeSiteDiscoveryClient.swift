import Foundation

/// Normalizes user-entered store URLs (including Tailscale MagicDNS / Funnel / local IP URLs)
/// and probes the site for reachability and optional OAuth client auto-discovery.
public struct FrappeSiteDiscoveryClient: Sendable {
    private let session: URLSession
    private let timeoutInterval: TimeInterval

    public init(session: URLSession = .shared, timeoutInterval: TimeInterval = 8) {
        self.session = session
        self.timeoutInterval = timeoutInterval
    }

    /// Normalizes raw input like `my-shop.ts.net/dashboard/` into a clean origin URL (`https://my-shop.ts.net`).
    public static func normalizeSiteURL(from rawInput: String) throws -> URL {
        let trimmed = rawInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw SiteDiscoveryError.invalidURL }

        let withScheme: String
        if trimmed.hasPrefix("https://") || trimmed.hasPrefix("http://") {
            withScheme = trimmed
        } else {
            withScheme = "https://\(trimmed)"
        }

        guard let parsed = URLComponents(string: withScheme),
              let scheme = parsed.scheme?.lowercased(),
              scheme == "https" || scheme == "http",
              let host = parsed.host,
              !host.isEmpty else {
            throw SiteDiscoveryError.invalidURL
        }

        var origin = URLComponents()
        origin.scheme = scheme
        origin.host = host.lowercased()
        origin.port = parsed.port

        guard let url = origin.url else {
            throw SiteDiscoveryError.invalidURL
        }
        return url
    }

    /// Probes the normalized site to confirm reachability and discover a mobile OAuth `client_id` if exposed.
    public func discover(rawInput: String) async throws -> SiteDiscoveryResult {
        let siteURL = try Self.normalizeSiteURL(from: rawInput)
        let config = CommeraClientConfiguration(baseURL: siteURL)
        let hostDisplay = siteURL.port.map { "\(siteURL.host() ?? ""):\($0)" } ?? (siteURL.host() ?? siteURL.absoluteString)

        // Probe optional guest OAuth discovery endpoints first (Commera mobile or Raven-style).
        let discoveryPaths = [
            "api/v2/method/commera.api.admin.mobile.get_client_id",
            "api/method/commera.api.mobile.get_client_id"
        ]

        var sawReachableResponse = false
        for path in discoveryPaths {
            let url = siteURL.appending(path: path)
            var request = URLRequest(url: url)
            request.httpMethod = "GET"
            request.timeoutInterval = timeoutInterval
            request.setValue("application/json", forHTTPHeaderField: "Accept")

            do {
                let (data, response) = try await session.data(for: request)
                guard let httpResponse = response as? HTTPURLResponse else { continue }

                if (200 ..< 300).contains(httpResponse.statusCode) {
                    let parsed = Self.extractDiscoveryFields(from: data)
                    return SiteDiscoveryResult(
                        siteURL: siteURL,
                        siteOrigin: config.siteOrigin,
                        hostDisplay: hostDisplay,
                        discoveredClientID: parsed.clientID,
                        discoveredStoreName: parsed.storeName
                    )
                }

                if httpResponse.statusCode >= 500 {
                    throw SiteDiscoveryError.serverError(httpResponse.statusCode)
                }

                // 401/403/404 confirms the Frappe host is reachable even if mobile discovery isn't installed yet.
                sawReachableResponse = true
            } catch let error as SiteDiscoveryError {
                throw error
            } catch {
                throw SiteDiscoveryError.unreachable(error.localizedDescription)
            }
        }

        if sawReachableResponse {
            return SiteDiscoveryResult(
                siteURL: siteURL,
                siteOrigin: config.siteOrigin,
                hostDisplay: hostDisplay,
                discoveredClientID: nil,
                discoveredStoreName: nil
            )
        }

        // Fallback reachability ping against Frappe's built-in ping endpoint.
        var pingRequest = URLRequest(url: siteURL.appending(path: "api/method/ping"))
        pingRequest.httpMethod = "GET"
        pingRequest.timeoutInterval = timeoutInterval

        do {
            let (_, response) = try await session.data(for: pingRequest)
            guard let httpResponse = response as? HTTPURLResponse else {
                throw SiteDiscoveryError.unreachable("No HTTP response from \(hostDisplay)")
            }
            if httpResponse.statusCode >= 500 {
                throw SiteDiscoveryError.serverError(httpResponse.statusCode)
            }
            return SiteDiscoveryResult(
                siteURL: siteURL,
                siteOrigin: config.siteOrigin,
                hostDisplay: hostDisplay,
                discoveredClientID: nil,
                discoveredStoreName: nil
            )
        } catch let error as SiteDiscoveryError {
            throw error
        } catch {
            throw SiteDiscoveryError.unreachable(error.localizedDescription)
        }
    }

    static func extractDiscoveryFields(from data: Data) -> (clientID: String?, storeName: String?) {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return (nil, nil)
        }
        let body = (root["data"] as? [String: Any])
            ?? (root["message"] as? [String: Any])
            ?? root

        let clientID = (body["client_id"] as? String).flatMap { $0.isEmpty ? nil : $0 }
        let storeName = ((body["store_name"] as? String) ?? (body["app_name"] as? String))
            .flatMap { $0.isEmpty ? nil : $0 }
        return (clientID, storeName)
    }
}
