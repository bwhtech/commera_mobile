package com.commera.mobile.core

import com.commera.mobile.core.auth.OAuthTokenResponse
import com.commera.mobile.core.metrics.HomeMetricsPayload
import com.commera.mobile.core.metrics.MetricKind
import com.commera.mobile.core.models.InventoryAvailability
import com.commera.mobile.core.models.InventorySkuRow
import com.commera.mobile.core.models.OrderFulfilmentStage
import com.commera.mobile.core.models.OrderPaymentState
import com.commera.mobile.core.models.OrderSummary
import com.commera.mobile.core.models.PricingListingRow
import com.commera.mobile.core.models.StoreHomeSummary
import com.commera.mobile.core.networking.CommeraEnvelope
import com.commera.mobile.core.networking.CommeraErrorEnvelope
import com.commera.mobile.core.push.DeviceTokenRegistration
import com.commera.mobile.core.support.CommeraJson
import com.commera.mobile.core.webbridge.WebBridgeEnvelope
import com.commera.mobile.core.webbridge.WebBridgeMessage
import com.commera.mobile.core.webbridge.WebBridgeParser
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContractFixturesTest {
    private val repoRoot: File by lazy {
        val envRoot = System.getenv("COMMERA_REPO_ROOT")?.let(::File)
        if (envRoot != null && envRoot.exists()) return@lazy envRoot
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            if (File(dir, "packages/contracts/fixtures").exists()) return@lazy dir
            dir = dir.parentFile
        }
        error("Could not locate packages/contracts/fixtures from ${System.getProperty("user.dir")}")
    }

    private fun readFixture(relativePath: String): String =
        File(repoRoot, "packages/contracts/$relativePath").readText()

    @Test
    fun `decodes home get_home fixture`() {
        val envelope = CommeraJson.codec.decodeFromString<CommeraEnvelope<StoreHomeSummary>>(
            readFixture("fixtures/home.get_home.json"),
        )
        assertTrue(envelope.data.published)
        assertEquals("Hearth & Kiln", envelope.data.storeName)
        assertEquals(3, envelope.data.tasks.size)
        assertEquals(6, envelope.data.tasks[0].count)
        assertEquals("https://hearthandkiln.commera.store", envelope.data.preview?.url)
    }

    @Test
    fun `decodes orders get_orders fixture with documented enums`() {
        val envelope = CommeraJson.codec.decodeFromString<CommeraEnvelope<List<OrderSummary>>>(
            readFixture("fixtures/orders.get_orders.json"),
        )
        assertEquals(3, envelope.data.size)
        assertEquals(OrderPaymentState.PAID, envelope.data[0].paymentState)
        assertEquals(OrderFulfilmentStage.TO_FULFIL, envelope.data[0].fulfilmentStage)
        assertEquals(OrderPaymentState.COD, envelope.data[1].paymentState)
        assertEquals(OrderFulfilmentStage.AWAITING_PAYMENT, envelope.data[1].fulfilmentStage)
        assertEquals(OrderFulfilmentStage.SHIPPED, envelope.data[2].fulfilmentStage)
    }

    @Test
    fun `decodes catalog get_pricing_rows fixture`() {
        val envelope = CommeraJson.codec.decodeFromString<CommeraEnvelope<List<PricingListingRow>>>(
            readFixture("fixtures/catalog.get_pricing_rows.json"),
        )
        assertEquals(3, envelope.data.size)
        assertTrue(envelope.data[0].isOnSale)
        assertFalse(envelope.data[1].isOnSale)
        assertEquals("SAV-DELFT-JUG-STANDARD", envelope.data[2].name)
    }

    @Test
    fun `decodes inventory get_inventory fixture`() {
        val envelope = CommeraJson.codec.decodeFromString<CommeraEnvelope<List<InventorySkuRow>>>(
            readFixture("fixtures/inventory.get_inventory.json"),
        )
        assertEquals(3, envelope.data.size)
        assertEquals(InventoryAvailability.OUT, envelope.data[0].availability)
        assertEquals(InventoryAvailability.LOW, envelope.data[1].availability)
        assertEquals(InventoryAvailability.IN_STOCK, envelope.data[2].availability)
        assertTrue(envelope.data.all { it.isPublishedBool })
    }

    @Test
    fun `decodes mobile get_metrics fixture`() {
        val envelope = CommeraJson.codec.decodeFromString<CommeraEnvelope<HomeMetricsPayload>>(
            readFixture("fixtures/mobile.get_metrics.json"),
        )
        assertEquals("Forma Home", envelope.data.storeName)
        assertEquals(
            listOf(MetricKind.TOTAL_SALES, MetricKind.ORDERS, MetricKind.SESSIONS, MetricKind.CONVERSION),
            envelope.data.metrics.map { it.kind },
        )
        assertTrue(envelope.data.metrics.all { it.series.size == 21 && it.priorSeries.size == 21 })
        assertEquals(6, envelope.data.attention.ordersToShip)
        assertEquals(2, envelope.data.attention.unpaidOrders)
        assertEquals(5, envelope.data.attention.lowStock)
    }

    @Test
    fun `decodes mobile register_device_token fixture`() {
        val envelope = CommeraJson.codec.decodeFromString<CommeraEnvelope<DeviceTokenRegistration>>(
            readFixture("fixtures/mobile.register_device_token.json"),
        )
        assertTrue(envelope.data.preferences.newOrders)
        assertTrue(envelope.data.preferences.lowStock)
        assertTrue(envelope.data.preferences.payouts)
    }

    @Test
    fun `decodes and parses mobile webview_bridge fixture`() {
        val envelope = CommeraJson.codec.decodeFromString<WebBridgeEnvelope>(
            readFixture("fixtures/mobile.webview_bridge.json"),
        )
        val parsed = envelope.messages.mapNotNull(WebBridgeParser::parse)
        assertEquals(4, parsed.size)
        assertEquals(WebBridgeMessage.SetTitle("Discounts"), parsed[0])
        assertEquals(WebBridgeMessage.ShowToast("Discount code saved"), parsed[1])
        assertEquals(WebBridgeMessage.NavigateBack, parsed[2])
        assertEquals(WebBridgeMessage.OpenScanner("scan_req_01"), parsed[3])
    }

    @Test
    fun `decodes oauth2 get_token and error envelope fixtures`() {
        val token = CommeraJson.codec.decodeFromString<OAuthTokenResponse>(
            readFixture("fixtures/oauth2.get_token.json"),
        )
        assertEquals("commera_access_token_fixture_v1", token.accessToken)
        assertEquals("Bearer", token.tokenType)
        assertEquals(3600, token.expiresIn)

        val err = CommeraJson.codec.decodeFromString<CommeraErrorEnvelope>(
            readFixture("fixtures/error.envelope.json"),
        )
        assertEquals(1, err.errors.size)
        assertEquals("PermissionError", err.errors[0].type)
    }

    @Test
    fun `design tokens match all 4 directions and 17 hex keys`() {
        val root = CommeraJson.codec.parseToJsonElement(readFixture("tokens/design-tokens.json")).jsonObject
        val directions = root["directions"]!!.jsonObject
        val requiredDirections = listOf("original", "studio", "pulse", "dispatch")
        val requiredKeys = listOf(
            "paper", "surface", "light", "ink", "sub", "line",
            "brand", "hot", "tint", "good", "mint", "warn", "yellow", "bad", "rose", "cool", "ice",
        )
        val hexRegex = Regex("^#[0-9a-fA-F]{6}$")

        for (dir in requiredDirections) {
            val dirObj = directions[dir]!!.jsonObject
            for (mode in listOf("light", "dark")) {
                val palette = dirObj[mode]!!.jsonObject
                for (key in requiredKeys) {
                    val value = palette[key]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
                    assertNotNull("Missing $dir.$mode.$key", value)
                    assertTrue("Invalid hex $dir.$mode.$key = $value", hexRegex.matches(value!!))
                }
            }
        }
    }
}
