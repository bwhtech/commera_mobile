import CommeraCore
import Foundation
import Testing

@Suite("Frappe OAuth 2 + PKCE Contract")
struct FrappeOAuthTests {
    @Test("Computes RFC 7636 S256 code challenge from known verifier")
    func computesKnownPKCEChallenge() {
        // RFC 7636 Appendix B test vector
        let verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        let challenge = PKCEChallenge(codeVerifier: verifier)

        #expect(challenge.codeChallenge == "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
    }

    @Test("Builds Frappe authorize URL with host-qualified redirect URI")
    func buildsAuthorizeURL() throws {
        let siteURL = try #require(URL(string: "https://hearth.commera.store"))
        let config = FrappeOAuthConfiguration(siteURL: siteURL, clientID: "client_123")
        let challenge = PKCEChallenge(codeVerifier: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")

        let url = try #require(config.authorizeURL(state: "state_xyz", challenge: challenge))
        let components = try #require(URLComponents(url: url, resolvingAgainstBaseURL: false))
        let query = Dictionary(uniqueKeysWithValues: (components.queryItems ?? []).compactMap { item in
            item.value.map { (item.name, $0) }
        })

        #expect(components.path == "/api/method/frappe.integrations.oauth2.authorize")
        #expect(query["client_id"] == "client_123")
        #expect(query["response_type"] == "code")
        #expect(query["scope"] == "all openid")
        #expect(query["redirect_uri"] == "commera.mobile://oauth")
        #expect(query["state"] == "state_xyz")
        #expect(query["code_challenge_method"] == "S256")
        #expect(query["code_challenge"] == "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
    }

    @Test("Parses valid authorization code callback")
    func parsesAuthorizedCallback() throws {
        let callbackURL = try #require(URL(string: "commera.mobile://oauth?code=auth_code_1&state=csrf_ok"))
        let result = OAuthCallbackResult.parse(
            callbackURL: callbackURL,
            expectedRedirectURI: "commera.mobile://oauth",
            expectedState: "csrf_ok"
        )

        #expect(result == .authorized(code: "auth_code_1"))
    }

    @Test("Accepts Frappe deny callback even when state is omitted")
    func parsesFrappeDenyWithoutState() throws {
        let callbackURL = try #require(URL(string: "commera.mobile://oauth?error=access_denied"))
        let result = OAuthCallbackResult.parse(
            callbackURL: callbackURL,
            expectedRedirectURI: "commera.mobile://oauth",
            expectedState: "csrf_ok"
        )

        #expect(result == .denied(error: "access_denied", description: nil))
    }

    @Test("Rejects authorization callback with mismatched CSRF state")
    func rejectsMismatchedState() throws {
        let callbackURL = try #require(URL(string: "commera.mobile://oauth?code=auth_code_1&state=wrong"))
        let result = OAuthCallbackResult.parse(
            callbackURL: callbackURL,
            expectedRedirectURI: "commera.mobile://oauth",
            expectedState: "csrf_ok"
        )

        #expect(result == .stateMismatch)
    }

    @Test("Triggers proactive refresh at 80% of token lifetime and preserves prior refresh token")
    func checksProactiveRefreshWindow() {
        let issuedAt = Date(timeIntervalSince1970: 1_000)
        let previous = StoredOAuthTokens(
            accessToken: "old_access",
            refreshToken: "persisted_refresh",
            issuedAt: issuedAt,
            expiresAt: issuedAt.addingTimeInterval(3_600)
        )
        let rotatedWithoutRefresh = OAuthTokenResponse(
            accessToken: "new_access",
            refreshToken: nil,
            tokenType: "Bearer",
            expiresIn: 1_000,
            scope: "all openid"
        )

        let updated = StoredOAuthTokens(response: rotatedWithoutRefresh, previous: previous, now: issuedAt)

        #expect(updated.refreshToken == "persisted_refresh")
        #expect(updated.shouldProactivelyRefresh(at: issuedAt.addingTimeInterval(799)) == false)
        #expect(updated.shouldProactivelyRefresh(at: issuedAt.addingTimeInterval(800)) == true)
        #expect(updated.isExpired(at: issuedAt.addingTimeInterval(999)) == false)
        #expect(updated.isExpired(at: issuedAt.addingTimeInterval(1_000)) == true)
    }
}
