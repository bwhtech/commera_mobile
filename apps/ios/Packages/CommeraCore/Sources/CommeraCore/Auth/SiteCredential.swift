import Foundation

/// Per-store authentication credential stored exclusively in the device Keychain.
public enum SiteCredential: Codable, Sendable, Equatable {
    case oauth(StoredOAuthTokens)
    case apiToken(apiKey: String, apiSecret: String)

    /// Value for the HTTP `Authorization` header (only ever sent to the matching store origin).
    public var authorizationHeaderValue: String {
        switch self {
        case .oauth(let tokens):
            "Bearer \(tokens.accessToken)"
        case .apiToken(let apiKey, let apiSecret):
            "token \(apiKey):\(apiSecret)"
        }
    }
}
