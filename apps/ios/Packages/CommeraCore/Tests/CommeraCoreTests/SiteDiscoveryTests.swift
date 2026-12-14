import CommeraCore
import Foundation
import Testing

@Suite("Frappe Site URL Normalization & Credentials")
struct SiteDiscoveryTests {
    @Test("Normalizes bare Tailscale domain, strips paths, and preserves explicit http ports")
    func normalizesSiteURLs() throws {
        let httpsURL = try FrappeSiteDiscoveryClient.normalizeSiteURL(from: "my-mac.tail1234.ts.net/dashboard/orders/")
        #expect(httpsURL.absoluteString == "https://my-mac.tail1234.ts.net")

        let httpPortURL = try FrappeSiteDiscoveryClient.normalizeSiteURL(from: "http://100.64.0.12:8004/app")
        #expect(httpPortURL.absoluteString == "http://100.64.0.12:8004")

        #expect(throws: SiteDiscoveryError.invalidURL) {
            try FrappeSiteDiscoveryClient.normalizeSiteURL(from: "   ")
        }
    }

    @Test("Formats Authorization header for OAuth Bearer and Frappe API Key/Secret credentials")
    func formatsAuthorizationHeaders() {
        let tokens = StoredOAuthTokens(
            accessToken: "oauth_abc",
            refreshToken: "refresh_xyz",
            issuedAt: .now,
            expiresAt: Date.now.addingTimeInterval(3600)
        )
        let oauthCred = SiteCredential.oauth(tokens)
        let apiCred = SiteCredential.apiToken(apiKey: "key123", apiSecret: "sec456")

        #expect(oauthCred.authorizationHeaderValue == "Bearer oauth_abc")
        #expect(apiCred.authorizationHeaderValue == "token key123:sec456")
    }
}
