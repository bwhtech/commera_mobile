package com.commera.mobile.core

import com.commera.mobile.core.auth.FrappeSiteDiscoveryClient
import com.commera.mobile.core.auth.SiteDiscoveryException
import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.orders.OrderNumberFormatter
import com.commera.mobile.core.push.PushRegistrationFormatter
import com.commera.mobile.core.support.CommeraDateParser
import com.commera.mobile.core.support.CommeraMediaUrlResolver
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.core.webbridge.DashboardRequests
import com.commera.mobile.core.webbridge.WebBridgeMessage
import com.commera.mobile.core.webbridge.WebBridgeParser
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Base64

class WebBridgeAndSupportTest {
    @Test
    fun `dashboard requests enforce same-origin paths, traversal protection, and header filtering`() {
        val origin = "https://shop.example.com:8444"
        val requests = DashboardRequests(origin)
        val page = "$origin/commera/discounts"

        listOf(
            "customers",
            "discounts",
            "discounts/WELCOME15",
            "analytics/revenue",
            "settings/general",
        ).forEach { subPath ->
            assertTrue(requests.isDashboard("$origin/commera/$subPath"))
        }

        listOf("/flow", "/flow/", "/flow/s/chat-1", "/flow/agents/new").forEach { flowPath ->
            val flowUrl = "$origin$flowPath"
            assertTrue(requests.isDashboard(flowUrl))
            assertTrue(requests.isFlowPage(flowUrl))
            val req = requests.apiRequest(
                flowUrl,
                JsonObject(
                    mapOf(
                        "url" to JsonPrimitive("$origin/api/method/frappe.flow.api.list_sessions"),
                        "method" to JsonPrimitive("POST"),
                    ),
                ),
            )
            assertNotNull(req)
            assertEquals("$origin/api/method/frappe.flow.api.list_sessions", req!!.url)
            assertNull(req.bodyBytes)

            assertNull(
                requests.apiRequest(
                    flowUrl,
                    JsonObject(
                        mapOf(
                            "url" to JsonPrimitive("https://other.example.com/api/method/frappe.flow.api.boot"),
                            "method" to JsonPrimitive("GET"),
                        ),
                    ),
                ),
            )
        }

        listOf(
            "$origin/flow-other",
            "$origin/flow/%2e%2e/login",
            "https://shop.example.com:8445/flow",
            "https://other.example.com:8444/flow/s/chat-1",
            "$origin/dashboard/discounts",
            "$origin/commera-other",
            "$origin/commera/../login",
            "$origin/commera/%2e%2e/login",
            "https://shop.example.com/commera/discounts",
            "http://shop.example.com:8444/commera",
            "https://other.example.com:8444/commera",
            "https://user:pass@shop.example.com:8444/commera",
        ).forEach { untrustedSource ->
            assertFalse("Expected untrusted source rejected: $untrustedSource", requests.isDashboard(untrustedSource))
            assertNull(
                requests.apiRequest(
                    untrustedSource,
                    JsonObject(
                        mapOf(
                            "url" to JsonPrimitive("$origin/api/method/example"),
                            "method" to JsonPrimitive("GET"),
                        ),
                    ),
                ),
            )
        }

        listOf(
            "$origin/api/../private/file",
            "$origin/api/%2e%2e%2fprivate/file",
            "$origin/login",
            "$origin/api2/method/test",
            "https://shop.example.com:8445/api/method/test",
            "http://shop.example.com:8444/api/method/test",
            "https://shop.example.com.evil.example:8444/api/method/test",
            "https://user:password@shop.example.com:8444/api/method/test",
            "//shop.example.com:8444/api/method/test",
        ).forEach { untrustedTarget ->
            assertNull(
                "Expected untrusted target rejected: $untrustedTarget",
                requests.apiRequest(
                    page,
                    JsonObject(
                        mapOf(
                            "url" to JsonPrimitive(untrustedTarget),
                            "method" to JsonPrimitive("GET"),
                        ),
                    ),
                ),
            )
        }

        val queryUrl = "$origin/api/v2/method/commera.api.admin.discounts.get_discounts?tab=active&search=a%2Bb"
        val getReq = requests.apiRequest(
            page,
            JsonObject(
                mapOf(
                    "url" to JsonPrimitive(queryUrl),
                    "method" to JsonPrimitive("GET"),
                    "Accept" to JsonPrimitive("application/json"),
                    "Authorization" to JsonPrimitive("untrusted"),
                    "Cookie" to JsonPrimitive("untrusted"),
                    "Host" to JsonPrimitive("other.example"),
                ),
            ),
        )
        assertNotNull(getReq)
        assertEquals(queryUrl, getReq!!.url)
        assertEquals("GET", getReq.method)
        assertEquals("application/json", getReq.acceptHeader)
        assertNull(getReq.contentTypeHeader)

        val bodyBytes = """{"name":"Summer sale"}""".toByteArray()
        val encoded = Base64.getEncoder().encodeToString(bodyBytes)
        val postReq = requests.apiRequest(
            page,
            JsonObject(
                mapOf(
                    "url" to JsonPrimitive("$origin/api/v2/method/example"),
                    "method" to JsonPrimitive("POST"),
                    "Content-Type" to JsonPrimitive("application/json"),
                    "body" to JsonPrimitive(encoded),
                ),
            ),
        )
        assertNotNull(postReq)
        assertEquals("POST", postReq!!.method)
        assertArrayEquals(bodyBytes, postReq.bodyBytes)
        assertEquals("application/json", postReq.contentTypeHeader)

        // POST with empty or null body is accepted cleanly
        assertNotNull(
            requests.apiRequest(
                page,
                JsonObject(
                    mapOf(
                        "url" to JsonPrimitive("$origin/api/v2/method/example"),
                        "method" to JsonPrimitive("POST"),
                        "body" to JsonNull,
                    ),
                ),
            ),
        )

        // Invalid base64, GET with string body (even empty), and unsupported methods are rejected
        assertNull(
            requests.apiRequest(
                page,
                JsonObject(
                    mapOf(
                        "url" to JsonPrimitive("$origin/api/v2/method/example"),
                        "method" to JsonPrimitive("POST"),
                        "body" to JsonPrimitive("?"),
                    ),
                ),
            ),
        )
        assertNull(
            requests.apiRequest(
                page,
                JsonObject(
                    mapOf(
                        "url" to JsonPrimitive("$origin/api/v2/method/example"),
                        "method" to JsonPrimitive("GET"),
                        "body" to JsonPrimitive(""),
                    ),
                ),
            ),
        )
        assertNull(
            requests.apiRequest(
                page,
                JsonObject(
                    mapOf(
                        "url" to JsonPrimitive("$origin/api/v2/method/example"),
                        "method" to JsonPrimitive("CONNECT"),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `flow handshake verifies same-origin, alternate port boot config, and blocks untrusted targets`() {
        val siteNoPort = "https://shop.example.com"
        val realtime = "https://shop.example.com:9443"
        val boot = """
            <script type="module">
                const boot = {"site_name":"shop.localhost","socketio_port":9443,"flow_boot":{"socketio_port":1234}};
            </script>
        """.trimIndent()

        val sameOriginRequests = DashboardRequests(siteNoPort)
        val sameOriginHandshake = sameOriginRequests.flowHandshake(siteNoPort)
        assertNotNull(sameOriginHandshake)
        assertEquals("$siteNoPort/socket.io/?EIO=4&transport=polling&b64=1", sameOriginHandshake!!.url)
        assertEquals(siteNoPort, sameOriginHandshake.originHeader)
        assertNull(sameOriginHandshake.siteNameHeader)
        // Site without explicit base port must reject alternate port even with boot HTML
        assertNull(sameOriginRequests.flowHandshake(realtime, boot))

        val originWithPort = "https://shop.example.com:8444"
        val portRequests = DashboardRequests(originWithPort)
        assertEquals("$originWithPort/flow", portRequests.flowBootUrl)
        assertFalse(portRequests.isFlowPage("$originWithPort/commera"))
        assertFalse(portRequests.isFlowPage("$originWithPort/flow-fake"))
        assertFalse(portRequests.isFlowPage("$realtime/flow"))
        assertFalse(portRequests.isFlowPage("$originWithPort/flow/%2e%2e/login"))

        assertNull(portRequests.flowHandshake(realtime))
        val altHandshake = portRequests.flowHandshake(realtime, boot)
        assertNotNull(altHandshake)
        assertEquals("$realtime/socket.io/?EIO=4&transport=polling&b64=1", altHandshake!!.url)
        assertEquals("shop.localhost", altHandshake.siteNameHeader)
        assertEquals(originWithPort, altHandshake.originHeader)

        val stringPortBoot = boot.replace("9443", "\"9443\"")
        assertNotNull(portRequests.flowHandshake(realtime, stringPortBoot))

        listOf(
            "https://other.example.com:9443",
            "http://shop.example.com:9443",
            "https://shop.example.com:1234",
            "https://shop.example.com:9443/api/",
            "https://user@shop.example.com:9443",
            "https://shop.example.com:9443?sid=old",
        ).forEach { target ->
            assertNull("Expected target rejected: $target", portRequests.flowHandshake(target, boot))
        }

        listOf("", "socketio_port:9443", "const boot = {};", "const boot = invalid;").forEach { badHtml ->
            assertNull(portRequests.flowHandshake(realtime, badHtml))
        }
    }

    @Test
    fun `web bridge parser parses valid calls and rejects malformed messages`() {
        assertNull(WebBridgeParser.parseJson("""{"type":"unknown"}"""))
        assertNull(WebBridgeParser.parseJson("""{"type":"title","payload":{"text":""}}"""))
        assertNull(WebBridgeParser.parseJson("""{"type":"toast","payload":{}}"""))
        assertNull(WebBridgeParser.parseJson("not-json"))

        assertEquals(
            WebBridgeMessage.SetTitle("Summer Sale"),
            WebBridgeParser.parseJson("""{"type":"title","payload":{"text":"Summer Sale"}}"""),
        )
        assertEquals(
            WebBridgeMessage.ShowToast("Saved"),
            WebBridgeParser.parseJson("""{"type":"toast","payload":{"message":"Saved"}}"""),
        )
        assertEquals(
            WebBridgeMessage.NavigateBack,
            WebBridgeParser.parseJson("""{"type":"back","payload":{}}"""),
        )
        assertEquals(
            WebBridgeMessage.OpenScanner(callbackId = null),
            WebBridgeParser.parseJson("""{"type":"scanner"}"""),
        )
        assertEquals(
            WebBridgeMessage.OpenScanner(callbackId = "cb_42"),
            WebBridgeParser.parseJson("""{"type":"scanner","payload":{"callback_id":"cb_42"}}"""),
        )
    }

    @Test
    fun `site discovery normalizes URLs and probes discovery or ping`() = runTest {
        assertEquals("https://my-shop.ts.net", FrappeSiteDiscoveryClient.normalizeSiteUrl("my-shop.ts.net/commera/"))
        assertEquals("http://127.0.0.1:8100", FrappeSiteDiscoveryClient.normalizeSiteUrl("http://127.0.0.1:8100/"))
        assertTrue(runCatching { FrappeSiteDiscoveryClient.normalizeSiteUrl("   ") }.exceptionOrNull() is SiteDiscoveryException.InvalidUrl)

        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"client_id":"cid_9","store_name":"Forma"}}"""))
        server.start()
        try {
            val client = FrappeSiteDiscoveryClient()
            val result = client.discover(server.url("").toString())
            assertEquals("cid_9", result.discoveredClientId)
            assertEquals("Forma", result.discoveredStoreName)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `date parser, media resolver, currency formatter, and push hex formatter`() {
        val today = LocalDate.of(2026, 12, 18)
        val dt = CommeraDateParser.parse("2026-12-18 10:15:00")
        assertEquals("Today", CommeraDateParser.dayGroupLabel(dt, today))
        assertEquals("Today, 10:15 AM", CommeraDateParser.placedDateLabel(dt, today))

        val resolver = CommeraMediaUrlResolver("http://127.0.0.1:8100")
        assertEquals("http://127.0.0.1:8100/files/jug.jpg", resolver.resolve("/files/jug.jpg"))
        assertTrue(resolver.isSameOrigin("http://127.0.0.1:8100/files/jug.jpg"))
        assertFalse(resolver.isSameOrigin("https://cdn.example.com/jug.jpg"))

        assertEquals("₹1,07,100.00", CurrencyFormatter.format(107100.0, "INR"))
        assertEquals("$128", CurrencyFormatter.formatCompactPrice(128.0, "USD"))
        assertEquals("#1018", OrderNumberFormatter.displayNumber("ORD-01018"))
        assertTrue(CommeraAdminEndpoints.orders(search = "#1018").queryItems.contains("search" to "1018"))
        assertEquals("01abff", PushRegistrationFormatter.hexToken(byteArrayOf(0x01, 0xAB.toByte(), 0xFF.toByte())))
    }
}
