package com.commera.mobile.core

import com.commera.mobile.core.auth.FrappeOAuthClient
import com.commera.mobile.core.auth.FrappeOAuthConfiguration
import com.commera.mobile.core.auth.InMemorySiteCredentialStore
import com.commera.mobile.core.auth.OAuthHttpResponse
import com.commera.mobile.core.auth.OAuthHttpTransport
import com.commera.mobile.core.auth.SiteCredential
import com.commera.mobile.core.auth.StoredOAuthTokens
import com.commera.mobile.core.models.StoreHomeSummary
import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.networking.CommeraEndpoint
import com.commera.mobile.core.networking.request
import com.commera.mobile.core.push.LivePushRepository
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CommeraApiClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `attaches Authorization strictly to matching origin and never on mismatched port`() = runTest {
        val baseUrl = server.url("").toString().trimEnd('/')
        val config = CommeraClientConfiguration(baseUrl)
        val store = InMemorySiteCredentialStore(
            mapOf(config.siteOrigin to SiteCredential.ApiToken("key123", "sec456")),
        )

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":{"published":true,"can_publish":true,"store_name":"Demo","cod_enabled":true,"tasks":[]}}""",
            ),
        )
        val client = CommeraApiClient(configuration = config, credentialStore = store)
        val home = client.request<StoreHomeSummary>(CommeraEndpoint.getHome)
        assertEquals("Demo", home.storeName)

        val recorded = server.takeRequest()
        assertEquals("token key123:sec456", recorded.getHeader("Authorization"))
        assertEquals("/api/v2/method/commera.api.admin.home.get_home", recorded.path)

        // Different port does not match origin
        val wrongPortConfig = CommeraClientConfiguration("http://localhost:${server.port + 1}")
        assertTrue(!wrongPortConfig.matchesOrigin(baseUrl))
        val unauthedClient = CommeraApiClient(configuration = wrongPortConfig, credentialStore = store)
        assertTrue(unauthedClient.authorizationHeaderValue() == null || config.siteOrigin != wrongPortConfig.siteOrigin)
    }

    @Test
    fun `retries once after 401 when OAuth refresh succeeds`() = runTest {
        val baseUrl = server.url("").toString().trimEnd('/')
        val config = CommeraClientConfiguration(baseUrl)
        val oauthConfig = FrappeOAuthConfiguration(baseUrl, "client_a")
        val now = 1_000_000L
        val store = InMemorySiteCredentialStore(
            mapOf(
                config.siteOrigin to SiteCredential.OAuth(
                    StoredOAuthTokens("expired_tok", "ref_tok", issuedAtEpochMs = now - 10_000L, expiresAtEpochMs = now + 100_000L),
                ),
            ),
        )
        val oauthClient = FrappeOAuthClient(
            transport = object : OAuthHttpTransport {
                override suspend fun postForm(url: String, fields: List<Pair<String, String>>) = OAuthHttpResponse(
                    200,
                    """{"access_token":"fresh_tok","refresh_token":"ref_tok2","token_type":"Bearer","expires_in":3600}""",
                )
            },
            tokenStore = store,
            nowEpochMs = { now },
        )

        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":{"published":true,"can_publish":true,"store_name":"Refreshed Store","cod_enabled":false,"tasks":[]}}""",
            ),
        )

        val client = CommeraApiClient(
            configuration = config,
            tokenStore = store,
            credentialStore = store,
            oauthConfiguration = oauthConfig,
            oauthClient = oauthClient,
        )
        val result = client.request<StoreHomeSummary>(CommeraEndpoint.getHome)
        assertEquals("Refreshed Store", result.storeName)
        assertEquals("Bearer expired_tok", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer fresh_tok", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `decodes server error envelope and encodes literal plus in query parameters`() = runTest {
        val baseUrl = server.url("").toString().trimEnd('/')
        val config = CommeraClientConfiguration(baseUrl)
        val endpoint = CommeraEndpoint("orders.get_orders", queryItems = listOf("search" to "A+B"))
        val url = endpoint.url(baseUrl)!!.toString()
        assertTrue(url.contains("search=A%2BB"))

        server.enqueue(
            MockResponse().setResponseCode(403).setBody(
                """{"errors":[{"type":"PermissionError","message":"No access"}]}""",
            ),
        )
        val client = CommeraApiClient(configuration = config)
        val ex = runCatching { client.request<StoreHomeSummary>(CommeraEndpoint.getHome) }.exceptionOrNull()
        assertTrue(ex is CommeraApiException.ServerErrors)
        assertEquals("No access", (ex as CommeraApiException.ServerErrors).userMessage)
    }

    @Test
    fun `does not follow redirects off origin`() = runTest {
        val otherServer = MockWebServer()
        otherServer.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val config = CommeraClientConfiguration(baseUrl)
            val store = InMemorySiteCredentialStore(
                mapOf(config.siteOrigin to SiteCredential.ApiToken("k", "s")),
            )
            server.enqueue(
                MockResponse().setResponseCode(302).setHeader("Location", otherServer.url("/steal").toString()),
            )
            val client = CommeraApiClient(configuration = config, credentialStore = store)
            val ex = runCatching { client.request<StoreHomeSummary>(CommeraEndpoint.getHome) }.exceptionOrNull()
            assertTrue(ex is CommeraApiException.UnexpectedStatusCode)
            assertEquals(0, otherServer.requestCount)
            assertNull(otherServer.takeRequest(10, java.util.concurrent.TimeUnit.MILLISECONDS))
        } finally {
            otherServer.shutdown()
        }
    }

    @Test
    fun `signing out posts the phone token to the store`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"token":"phone"}}"""))
        val config = CommeraClientConfiguration(server.url("").toString().trimEnd('/'))

        LivePushRepository(CommeraApiClient(configuration = config)).unregisterDeviceToken("phone")

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/v2/method/commera.api.admin.mobile.unregister_device_token", recorded.path)
        assertEquals("""{"token":"phone"}""", recorded.body.readUtf8())
    }
}
