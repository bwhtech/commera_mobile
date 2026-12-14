import CommeraCore
import Foundation
import Testing

@Suite("Frappe OAuth Client Lifecycle")
struct FrappeOAuthClientTests {
    @Test("Exchanges authorization code and stores tokens scoped by store origin")
    func exchangesAuthorizationCode() async throws {
        let fixtureData = try FixtureLoader.loadData(named: "oauth2.get_token.json")
        let store = InMemoryTokenStore()
        let transport = MockOAuthTransport(responses: [(200, fixtureData)])
        let fixedNow = Date(timeIntervalSince1970: 10_000)
        let client = FrappeOAuthClient(transport: transport, tokenStore: store, now: { fixedNow })

        let siteURL = try #require(URL(string: "https://forma.example.com"))
        let config = FrappeOAuthConfiguration(siteURL: siteURL, clientID: "commera_ios")

        let tokens = try await client.exchangeAuthorizationCode("code_abc", codeVerifier: "verifier_xyz", configuration: config)
        let stored = try await store.tokens(for: "https://forma.example.com")

        #expect(tokens.accessToken == "commera_access_token_fixture_v1")
        #expect(stored == tokens)
    }

    @Test("Preserves stored tokens when refresh receives 503 maintenance")
    func preservesTokensOnTransientRefreshFailure() async throws {
        let store = InMemoryTokenStore()
        let initial = StoredOAuthTokens(
            accessToken: "existing_access",
            refreshToken: "existing_refresh",
            issuedAt: Date(timeIntervalSince1970: 1_000),
            expiresAt: Date(timeIntervalSince1970: 2_000)
        )
        try await store.save(initial, for: "https://forma.example.com")

        let transport = MockOAuthTransport(responses: [(503, Data())])
        let client = FrappeOAuthClient(transport: transport, tokenStore: store, now: { Date(timeIntervalSince1970: 1_900) })
        let siteURL = try #require(URL(string: "https://forma.example.com"))
        let config = FrappeOAuthConfiguration(siteURL: siteURL, clientID: "commera_ios")

        let token = try await client.validAccessToken(for: config)
        #expect(token == "existing_access")
        #expect(try await store.tokens(for: "https://forma.example.com") == initial)
    }

    @Test("Classifies HTTP 400 invalid_grant refresh as rejected")
    func classifiesInvalidGrantAsRejected() async throws {
        let store = InMemoryTokenStore()
        let initial = StoredOAuthTokens(
            accessToken: "existing_access",
            refreshToken: "revoked_refresh",
            issuedAt: Date(timeIntervalSince1970: 1_000),
            expiresAt: Date(timeIntervalSince1970: 2_000)
        )
        try await store.save(initial, for: "https://forma.example.com")

        let errorBody = Data(#"{"error":"invalid_grant"}"#.utf8)
        let transport = MockOAuthTransport(responses: [(400, errorBody)])
        let client = FrappeOAuthClient(transport: transport, tokenStore: store)
        let siteURL = try #require(URL(string: "https://forma.example.com"))
        let config = FrappeOAuthConfiguration(siteURL: siteURL, clientID: "commera_ios")

        await #expect(throws: OAuthExchangeError.rejected(reason: "invalid_grant")) {
            try await client.refreshTokens(for: config)
        }
    }

    @Test("Wipes local tokens before sending best-effort revoke requests on sign-out")
    func signOutWipesLocalTokensAndRevokes() async throws {
        let store = InMemoryTokenStore()
        let initial = StoredOAuthTokens(
            accessToken: "access_1",
            refreshToken: "refresh_1",
            issuedAt: Date(timeIntervalSince1970: 1_000),
            expiresAt: Date(timeIntervalSince1970: 4_600)
        )
        try await store.save(initial, for: "https://forma.example.com")

        let transport = MockOAuthTransport(responses: [(200, Data()), (200, Data())])
        let client = FrappeOAuthClient(transport: transport, tokenStore: store)
        let siteURL = try #require(URL(string: "https://forma.example.com"))
        let config = FrappeOAuthConfiguration(siteURL: siteURL, clientID: "commera_ios")

        await client.signOut(from: config)

        #expect(try await store.tokens(for: "https://forma.example.com") == nil)
        let recorded = await transport.recordedRequests
        #expect(recorded.count == 2)
        #expect(recorded[0].url.path() == "/api/method/frappe.integrations.oauth2.revoke_token")
    }
}
