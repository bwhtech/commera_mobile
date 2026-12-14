import Foundation

/// Headless Frappe OAuth 2 + PKCE client supporting authorization code exchange,
/// proactive refresh, single-401 refresh, and local-first sign-out with best-effort revoke.
public actor FrappeOAuthClient {
    private let transport: any OAuthHTTPTransportProtocol
    private let tokenStore: any TokenStoreProtocol
    private let decoder: JSONDecoder
    private let now: @Sendable () -> Date

    public init(
        transport: any OAuthHTTPTransportProtocol = URLSessionOAuthTransport(),
        tokenStore: any TokenStoreProtocol,
        now: @escaping @Sendable () -> Date = { .now }
    ) {
        self.transport = transport
        self.tokenStore = tokenStore
        self.decoder = JSONDecoder()
        self.now = now
    }

    public func exchangeAuthorizationCode(
        _ code: String,
        codeVerifier: String,
        configuration: FrappeOAuthConfiguration
    ) async throws -> StoredOAuthTokens {
        let fields = [
            ("grant_type", "authorization_code"),
            ("code", code),
            ("client_id", configuration.clientID),
            ("redirect_uri", configuration.redirectURI),
            ("code_verifier", codeVerifier)
        ]

        let tokens = try await performTokenExchange(
            fields: fields,
            previous: nil,
            configuration: configuration
        )
        let origin = CommeraClientConfiguration(baseURL: configuration.siteURL).siteOrigin
        try await tokenStore.save(tokens, for: origin)
        return tokens
    }

    /// Refreshes stored tokens for `configuration`. Preserves stored tokens on transient 5xx/network failures.
    public func refreshTokens(
        for configuration: FrappeOAuthConfiguration
    ) async throws -> StoredOAuthTokens {
        let origin = CommeraClientConfiguration(baseURL: configuration.siteURL).siteOrigin
        guard let existing = try await tokenStore.tokens(for: origin),
              let refreshToken = existing.refreshToken,
              !refreshToken.isEmpty else {
            throw OAuthExchangeError.rejected(reason: "Missing refresh token")
        }

        let fields = [
            ("grant_type", "refresh_token"),
            ("refresh_token", refreshToken),
            ("client_id", configuration.clientID)
        ]

        let updated = try await performTokenExchange(
            fields: fields,
            previous: existing,
            configuration: configuration
        )
        try await tokenStore.save(updated, for: origin)
        return updated
    }

    /// Returns a valid access token, proactively refreshing once 80% of lifetime has elapsed.
    public func validAccessToken(for configuration: FrappeOAuthConfiguration) async throws -> String {
        let origin = CommeraClientConfiguration(baseURL: configuration.siteURL).siteOrigin
        guard let current = try await tokenStore.tokens(for: origin) else {
            throw OAuthExchangeError.rejected(reason: "Not signed in")
        }

        if current.shouldProactivelyRefresh(at: now()) {
            do {
                let refreshed = try await refreshTokens(for: configuration)
                return refreshed.accessToken
            } catch let error as OAuthExchangeError {
                // Keep using an unexpired token if the server is transiently unavailable.
                if case .transient = error, !current.isExpired(at: now()) {
                    return current.accessToken
                }
                throw error
            }
        }

        return current.accessToken
    }

    /// Clears local Keychain tokens first so an unreachable site never blocks sign-out,
    /// then revokes refresh and access tokens best-effort.
    public func signOut(from configuration: FrappeOAuthConfiguration) async {
        let origin = CommeraClientConfiguration(baseURL: configuration.siteURL).siteOrigin
        let existing = try? await tokenStore.tokens(for: origin)
        try? await tokenStore.removeTokens(for: origin)

        guard let existing else { return }

        if let refreshToken = existing.refreshToken {
            _ = try? await transport.postForm(
                to: configuration.revokeEndpointURL,
                fields: [
                    ("token", refreshToken),
                    ("token_type_hint", "refresh_token")
                ]
            )
        }

        _ = try? await transport.postForm(
            to: configuration.revokeEndpointURL,
            fields: [
                ("token", existing.accessToken),
                ("token_type_hint", "access_token")
            ]
        )
    }

    private func performTokenExchange(
        fields: [(String, String)],
        previous: StoredOAuthTokens?,
        configuration: FrappeOAuthConfiguration
    ) async throws -> StoredOAuthTokens {
        let statusCode: Int
        let data: Data

        do {
            let result = try await transport.postForm(to: configuration.tokenEndpointURL, fields: fields)
            statusCode = result.statusCode
            data = result.data
        } catch let error as OAuthExchangeError {
            throw error
        } catch {
            throw OAuthExchangeError.transient(statusCode: nil)
        }

        if statusCode >= 500 {
            throw OAuthExchangeError.transient(statusCode: statusCode)
        }

        guard (200 ..< 300).contains(statusCode) else {
            let reason = (try? decoder.decode([String: String].self, from: data))?["error"] ?? "Token exchange failed"
            throw OAuthExchangeError.rejected(reason: reason)
        }

        guard let response = try? decoder.decode(OAuthTokenResponse.self, from: data),
              !response.accessToken.isEmpty else {
            throw OAuthExchangeError.rejected(reason: "Malformed token response")
        }

        return StoredOAuthTokens(response: response, previous: previous, now: now())
    }
}
