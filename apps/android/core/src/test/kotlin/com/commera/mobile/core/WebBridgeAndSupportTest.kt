package com.commera.mobile.core

import com.commera.mobile.core.auth.FrappeSiteDiscoveryClient
import com.commera.mobile.core.auth.SiteDiscoveryException
import com.commera.mobile.core.orders.OrderNumberFormatter
import com.commera.mobile.core.push.PushRegistrationFormatter
import com.commera.mobile.core.support.CommeraDateParser
import com.commera.mobile.core.support.CommeraMediaUrlResolver
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.core.webbridge.DashboardRequests
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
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
    fun `dashboard requests enforce same-origin paths and Flow boot verification`() {
        val requests = DashboardRequests("https://store.example.com:8444")
        assertTrue(requests.isDashboard("https://store.example.com:8444/commera/orders"))
        assertTrue(requests.isDashboard("https://store.example.com:8444/flow"))
        assertTrue(requests.isFlowPage("https://store.example.com:8444/flow/room"))
        assertFalse(requests.isDashboard("https://store.example.com:8444/commera/../admin"))
        assertFalse(requests.isDashboard("https://other.example.com:8444/commera"))
        assertFalse(requests.isDashboard("https://user:pass@store.example.com:8444/commera"))

        val postPayload = JsonObject(
            mapOf(
                "url" to JsonPrimitive("https://store.example.com:8444/api/v2/method/test"),
                "method" to JsonPrimitive("POST"),
                "body" to JsonPrimitive(Base64.getEncoder().encodeToString("{\"a\":1}".toByteArray())),
                "Content-Type" to JsonPrimitive("application/json"),
            ),
        )
        assertNotNull(requests.apiRequest("https://store.example.com:8444/flow", postPayload))

        // GET with body rejected
        val invalidGet = JsonObject(
            mapOf(
                "url" to JsonPrimitive("https://store.example.com:8444/api/v2/method/test"),
                "method" to JsonPrimitive("GET"),
                "body" to JsonPrimitive("e30="),
            ),
        )
        assertNull(requests.apiRequest("https://store.example.com:8444/flow", invalidGet))

        // Alternate socket port verification via const boot = ...;
        val html = """
            <html><script>
            const boot = {"site_name":"commera.localhost","socketio_port":9000};
            </script></html>
        """.trimIndent()
        val handshake = requests.flowHandshake("https://store.example.com:9000", html)
        assertNotNull(handshake)
        assertEquals("https://store.example.com:9000/socket.io/?EIO=4&transport=polling&b64=1", handshake!!.url)
        assertEquals("https://store.example.com:8444", handshake.originHeader)
        assertEquals("commera.localhost", handshake.siteNameHeader)

        // Unverified port rejected
        assertNull(requests.flowHandshake("https://store.example.com:9999", html))
    }

    @Test
    fun `site discovery normalizes URLs and probes discovery or ping`() = runTest {
        assertEquals("https://my-shop.ts.net", FrappeSiteDiscoveryClient.normalizeSiteUrl("my-shop.ts.net/commera/"))
        assertEquals("http://127.0.0.1:8100", FrappeSiteDiscoveryClient.normalizeSiteUrl("http://127.0.0.1:8100/"))
        assertTrue(runCatching { FrappeSiteDiscoveryClient.normalizeSiteUrl("   ") }.exceptionOrNull() is SiteDiscoveryException.InvalidUrl)

        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":{"client_id":"cid_9","store_name":"Forma"}}"""))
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
        assertEquals("01abff", PushRegistrationFormatter.hexToken(byteArrayOf(0x01, 0xAB.toByte(), 0xFF.toByte())))
    }
}
