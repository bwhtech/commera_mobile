import Foundation

/// Authentication mode used to sign in to a saved Commera store.
public enum StoreAuthMode: String, Codable, Sendable, Equatable {
    case demo
    case oauthPKCE = "oauth_pkce"
    case apiToken = "api_token"

    public var displayLabel: String {
        switch self {
        case .demo: "Demo session"
        case .oauthPKCE: "Frappe OAuth 2 PKCE"
        case .apiToken: "Frappe API Key"
        }
    }
}
