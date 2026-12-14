import Foundation

/// Injectable HTTP transport for OAuth token exchange, refresh, and revocation.
public protocol OAuthHTTPTransportProtocol: Sendable {
    func postForm(to url: URL, fields: [(String, String)]) async throws -> (statusCode: Int, data: Data)
}
