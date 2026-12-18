package com.commera.mobile.core

import com.commera.mobile.core.auth.FrappeSiteDiscoveryClient
import com.commera.mobile.core.auth.InMemorySiteCredentialStore
import com.commera.mobile.core.auth.SiteCredential
import com.commera.mobile.core.catalog.LiveCatalogRepository
import com.commera.mobile.core.metrics.LiveMetricsRepository
import com.commera.mobile.core.metrics.MetricsRange
import com.commera.mobile.core.models.AdminHomeResponse
import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.networking.CommeraEndpoint
import com.commera.mobile.core.networking.request
import com.commera.mobile.core.orders.LiveOrdersRepository
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.settings.LiveSettingsRepository
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.stores.StoreAuthMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Live Frappe / Commera backend integration suite.
 * Skipped during regular offline tests; executes when `COMMERA_LIVE_BASE_URL`,
 * `COMMERA_LIVE_API_KEY`, and `COMMERA_LIVE_API_SECRET` are set in the environment.
 */
class LiveBackendIntegrationTest {
    @Test
    fun `exercises all Commera Admin v2 endpoints cleanly against live backend`() = runTest {
        val baseUrl = System.getenv("COMMERA_LIVE_BASE_URL")?.trim().orEmpty()
        val apiKey = System.getenv("COMMERA_LIVE_API_KEY")?.trim().orEmpty()
        val apiSecret = System.getenv("COMMERA_LIVE_API_SECRET")?.trim().orEmpty()

        assumeTrue(
            "Skipping live backend test; COMMERA_LIVE_* env vars not configured",
            baseUrl.isNotEmpty() && apiKey.isNotEmpty() && apiSecret.isNotEmpty(),
        )

        val discovery = FrappeSiteDiscoveryClient().discover(baseUrl)
        val config = CommeraClientConfiguration(discovery.siteUrl)
        val storeCredentials = InMemorySiteCredentialStore(
            mapOf(config.siteOrigin to SiteCredential.ApiToken(apiKey, apiSecret)),
        )
        val client = CommeraApiClient(
            configuration = config,
            credentialStore = storeCredentials,
        )

        val home = client.request<AdminHomeResponse>(CommeraEndpoint.getHome)
        assertTrue(home.storeName.isNotEmpty())

        val settingsRepo = LiveSettingsRepository(client)
        val storeSettings = settingsRepo.fetchStoreSettings()
        assertTrue(storeSettings.storeName.isNotEmpty())
        val profile = settingsRepo.fetchProfile()
        assertTrue(profile.name.isNotEmpty())
        val locations = settingsRepo.fetchLocations()
        assertFalse(locations.warehouses.isEmpty())

        val account = StoreAccount(
            siteOrigin = config.siteOrigin,
            storeName = home.storeName,
            hostDisplay = discovery.hostDisplay,
            clientId = "api_token",
            currencyCode = "INR",
            locationName = locations.primaryWarehouse?.warehouseName ?: "Main warehouse",
            authMode = StoreAuthMode.API_TOKEN,
        )

        val metricsRepo = LiveMetricsRepository {
            CommeraApiClient(configuration = CommeraClientConfiguration(it.siteOrigin), credentialStore = storeCredentials)
        }
        val metrics = metricsRepo.fetchMetrics(account, MetricsRange.LAST_30_DAYS)
        assertTrue(metrics.metrics.size == 4)

        val ordersRepo = LiveOrdersRepository(client)
        val page = ordersRepo.fetchOrders(OrderListQuery(pageLength = 10))
        assertFalse(page.orders.isEmpty())
        val firstOrder = ordersRepo.fetchOrder(page.orders.first().name)
        assertFalse(firstOrder.items.isEmpty())

        // Verify a partly shipped or multi-package order if present
        page.orders.firstOrNull { it.deliveryNotes.isNotEmpty() }?.let { shippedSummary ->
            val shippedDetail = ordersRepo.fetchOrder(shippedSummary.name)
            assertFalse(shippedDetail.packages.isEmpty())
        }

        val catalogRepo = LiveCatalogRepository(client, metrics.currency)
        val listings = catalogRepo.fetchListings()
        assertFalse(listings.isEmpty())
        val template = listings.first().productTemplate
        val productFamily = catalogRepo.fetchProductListings(template)
        assertFalse(productFamily.isEmpty())

        // Verify barcode/item lookup does not crash
        val firstSku = listings.first().sizes.first()
        val matched = catalogRepo.lookupSKU(firstSku.itemCode)
        assertNotNull(matched)

        // Verify storefront report endpoint parses cleanly
        val storefront = client.request<kotlinx.serialization.json.JsonElement>(
            CommeraAdminEndpoints.storefrontReport(months = 1),
        )
        assertNotNull(storefront)
    }
}
