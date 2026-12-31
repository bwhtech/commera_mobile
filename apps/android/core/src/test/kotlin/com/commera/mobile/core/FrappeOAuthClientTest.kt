package com.commera.mobile.core

import com.commera.mobile.core.auth.FrappeOAuthClient
import com.commera.mobile.core.auth.FrappeOAuthConfiguration
import com.commera.mobile.core.auth.InMemorySiteCredentialStore
import com.commera.mobile.core.auth.OAuthCallbackResult
import com.commera.mobile.core.auth.OAuthExchangeException
import com.commera.mobile.core.auth.OAuthHttpResponse
import com.commera.mobile.core.auth.OAuthHttpTransport
import com.commera.mobile.core.auth.PkceChallenge
import com.commera.mobile.core.auth.StoredOAuthTokens
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private class FakeOAuthTransport(
    private val responder: (url: String, fields: List<Pair<String, String>>) -> OAuthHttpResponse,
) : OAuthHttpTransport {
    val calls = mutableListOf<Pair<String, List<Pair<String, String>>>>()

    override suspend fun postForm(url: String, fields: List<Pair<String, String>>): OAuthHttpResponse {
        calls += url to fields
        return responder(url, fields)
    }
}

class FrappeOAuthClientTest {
    private val config = FrappeOAuthConfiguration(
        siteUrl = "https://store.example.com",
        clientId = "client_123",
    )

    @Test
    fun `pkce generates RFC 7636 S256 challenge`() {
        // Known vector from RFC 7636 Appendix B
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val pkce = PkceChallenge.fromVerifier(verifier)
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", pkce.codeChallenge)

        val generated = PkceChallenge.generate()
        assertTrue(generated.codeVerifier.length >= 43)
        assertFalseBase64Padding(generated.codeVerifier)
        assertFalseBase64Padding(generated.codeChallenge)
    }

    @Test
    fun `authorize URL contains PKCE params and host-based redirect uri`() {
        val pkce = PkceChallenge.fromVerifier("test_verifier_123")
        val url = config.authorizeUrl(state = "state_xyz", challenge = pkce)!!
        assertTrue(url.startsWith("https://store.example.com/api/method/frappe.integrations.oauth2.authorize?"))
        assertTrue(url.contains("client_id=client_123"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("redirect_uri=commera.mobile%3A%2F%2Foauth"))
        assertTrue(url.contains("state=state_xyz"))
        assertTrue(url.contains("code_challenge_method=S256"))
    }

    @Test
    fun `callback parsing handles authorized, fragment, trailing slash, and Frappe deny without state`() {
        assertEquals(
            OAuthCallbackResult.Authorized("auth_code_1"),
            OAuthCallbackResult.parse(
                "commera.mobile://oauth/?code=auth_code_1&state=abc#_",
                expectedRedirectUri = "commera.mobile://oauth",
                expectedState = "abc",
            ),
        )
        assertEquals(
            OAuthCallbackResult.Denied("access_denied", "User cancelled"),
            OAuthCallbackResult.parse(
                "commera.mobile://oauth?error=access_denied&error_description=User+cancelled",
                expectedRedirectUri = "commera.mobile://oauth",
                expectedState = "abc",
            ),
        )
        assertEquals(
            OAuthCallbackResult.StateMismatch,
            OAuthCallbackResult.parse(
                "commera.mobile://oauth?code=x&state=wrong",
                expectedRedirectUri = "commera.mobile://oauth",
                expectedState = "abc",
            ),
        )
        assertEquals(
            OAuthCallbackResult.InvalidCallback,
            OAuthCallbackResult.parse(
                "https://evil.example/oauth?code=x&state=abc",
                expectedRedirectUri = "commera.mobile://oauth",
                expectedState = "abc",
            ),
        )
    }

    @Test
    fun `proactive 80 percent refresh preserves refresh token on omission and keeps unexpired token on 5xx`() = runTest {
        var clock = 1_000_000L
        val store = InMemorySiteCredentialStore()
        val transport = FakeOAuthTransport { _, fields ->
            val grant = fields.toMap()["grant_type"]
            when (grant) {
                "authorization_code" -> OAuthHttpResponse(
                    200,
                    """{"access_token":"tok1","refresh_token":"ref1","token_type":"Bearer","expires_in":100}""",
                )
                "refresh_token" -> if (clock < 1_095_000L) {
                    OAuthHttpResponse(503, "Maintenance")
                } else {
                    // Rotation response omits refresh_token; previous must be retained
                    OAuthHttpResponse(
                        200,
                        """{"access_token":"tok2","token_type":"Bearer","expires_in":100}""",
                    )
                }
                else -> OAuthHttpResponse(400, "{}")
            }
        }
        val client = FrappeOAuthClient(transport = transport, tokenStore = store, nowEpochMs = { clock })
        client.exchangeAuthorizationCode("c1", "v1", config)

        // Before 80% (at +50s): no refresh call
        clock = 1_050_000L
        assertEquals("tok1", client.validAccessToken(config))
        assertEquals(1, transport.calls.size)

        // At 85% (+85s): transient 503 keeps unexpired tok1
        clock = 1_085_000L
        assertEquals("tok1", client.validAccessToken(config))
        assertEquals(2, transport.calls.size)

        // Succeeds once server recovers, preserving ref1
        clock = 1_096_000L
        assertEquals("tok2", client.validAccessToken(config))
        val saved = store.tokens("https://store.example.com")!!
        assertEquals("tok2", saved.accessToken)
        assertEquals("ref1", saved.refreshToken)
    }

    @Test
    fun `4xx refresh rejection clears local tokens and sign out revokes best-effort after wiping local`() = runTest {
        val store = InMemorySiteCredentialStore()
        store.save(
            StoredOAuthTokens("tok_old", "ref_old", issuedAtEpochMs = 0L, expiresAtEpochMs = 10L),
            "https://store.example.com",
        )
        val failingTransport = FakeOAuthTransport { _, _ ->
            OAuthHttpResponse(400, """{"error":"invalid_grant"}""")
        }
        val client = FrappeOAuthClient(transport = failingTransport, tokenStore = store, nowEpochMs = { 100L })

        val rejected = runCatching { client.refreshTokens(config) }.exceptionOrNull()
        assertTrue(rejected is OAuthExchangeException.Rejected)
        assertNull(store.tokens("https://store.example.com"))

        // Sign-out wipes locally even if revoke throws IOException
        store.save(
            StoredOAuthTokens("tok_a", "ref_a", issuedAtEpochMs = 0L, expiresAtEpochMs = 10_000L),
            "https://store.example.com",
        )
        val throwingTransport = object : OAuthHttpTransport {
            val urls = mutableListOf<String>()
            override suspend fun postForm(url: String, fields: List<Pair<String, String>>): OAuthHttpResponse {
                urls += url
                throw IOException("Offline")
            }
        }
        val signOutClient = FrappeOAuthClient(transport = throwingTransport, tokenStore = store)
        signOutClient.signOut(config)
        assertNull(store.tokens("https://store.example.com"))
        assertEquals(2, throwingTransport.urls.size)
        assertNotNull(throwingTransport.urls.firstOrNull())
    }

    @Test
    fun `signing out during a refresh does not bring the tokens back`() = runTest {
        val store = InMemorySiteCredentialStore()
        val origin = "https://store.example.com"
        store.save(StoredOAuthTokens("old", "refresh", issuedAtEpochMs = 0, expiresAtEpochMs = 1), origin)
        val transport = object : OAuthHttpTransport {
            override suspend fun postForm(url: String, fields: List<Pair<String, String>>): OAuthHttpResponse {
                store.removeTokens(origin)
                return OAuthHttpResponse(200, """{"access_token":"new","refresh_token":"next","expires_in":3600}""")
            }
        }

        val result = runCatching { FrappeOAuthClient(transport, store).refreshTokens(config) }

        assertTrue(result.exceptionOrNull() is OAuthExchangeException.Rejected)
        assertNull(store.tokens(origin))
    }

    private fun assertFalseBase64Padding(value: String) {
        assertTrue(!value.contains('=') && !value.contains('+') && !value.contains('/'))
    }
}
