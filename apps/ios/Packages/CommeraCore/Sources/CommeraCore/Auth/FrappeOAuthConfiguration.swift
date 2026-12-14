import Foundation

/// OAuth 2 + PKCE configuration for a single Commera Frappe site.
public struct FrappeOAuthConfiguration: Sendable, Equatable {
    public static let defaultScope = "all openid"
    public static let defaultRedirectScheme = "commera.mobile"

    public let siteURL: URL
    public let clientID: String
    public let redirectScheme: String
    public let scope: String

    public init(
        siteURL: URL,
        clientID: String,
        redirectScheme: String = Self.defaultRedirectScheme,
        scope: String = Self.defaultScope
    ) {
        self.siteURL = siteURL
        self.clientID = clientID
        self.redirectScheme = redirectScheme
        self.scope = scope
    }

    /// Host segment (`//oauth`) is required because Foundation parses `scheme:?code=...` with a nil query.
    public var redirectURI: String {
        "\(redirectScheme)://oauth"
    }

    public var tokenEndpointURL: URL {
        siteURL.appending(path: "api/method/frappe.integrations.oauth2.get_token")
    }

    public var revokeEndpointURL: URL {
        siteURL.appending(path: "api/method/frappe.integrations.oauth2.revoke_token")
    }

    public func authorizeURL(state: String, challenge: PKCEChallenge) -> URL? {
        var components = URLComponents(
            url: siteURL.appending(path: "api/method/frappe.integrations.oauth2.authorize"),
            resolvingAgainstBaseURL: false
        )
        components?.queryItems = [
            URLQueryItem(name: "client_id", value: clientID),
            URLQueryItem(name: "response_type", value: "code"),
            URLQueryItem(name: "scope", value: scope),
            URLQueryItem(name: "redirect_uri", value: redirectURI),
            URLQueryItem(name: "state", value: state),
            URLQueryItem(name: "code_challenge", value: challenge.codeChallenge),
            URLQueryItem(name: "code_challenge_method", value: "S256")
        ]
        return components?.url
    }
}
