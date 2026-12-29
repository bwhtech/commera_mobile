package com.commera.mobile.core

import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.networking.StoreHttp
import com.commera.mobile.core.orders.LiveOrdersRepository
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.support.CommeraMediaUrlResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.TimeUnit

class StoreHttpTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private val http by lazy { StoreHttp(folder.newFolder()) }
    private val configuration by lazy { CommeraClientConfiguration(server.url("/").toString()) }
    private val live by lazy { LiveOrdersRepository(CommeraApiClient(configuration, http.client)) }
    private val saved by lazy { LiveOrdersRepository(CommeraApiClient(configuration, http.savedOnlyClient)) }

    private fun orders(count: Int) = MockResponse()
        .setHeader("Cache-Control", "no-store,no-cache,must-revalidate,max-age=0")
        .setHeader("Vary", "Authorization")
        .setBody("""{"data":{"orders":[],"total":$count}}""")

    @Test
    fun savedOnlyReadsTheLastReplyAfterTheStoreGoesAway() = runBlocking {
        server.enqueue(orders(7))
        live.fetchOrders(OrderListQuery())
        server.shutdown()

        assertThrows(CommeraApiException.Offline::class.java) {
            runBlocking { live.fetchOrders(OrderListQuery()) }
        }
        assertTrue(http.isUnreachable.value)
        assertEquals(7, saved.fetchOrders(OrderListQuery()).total)
    }

    @Test
    fun liveAlwaysAsksTheStore() = runBlocking {
        server.enqueue(orders(1))
        server.enqueue(orders(2))
        live.fetchOrders(OrderListQuery())
        assertEquals(2, live.fetchOrders(OrderListQuery()).total)
        assertFalse(http.isUnreachable.value)
    }

    @Test
    fun removeSavedForgetsOnlyThatStore() = runBlocking {
        server.enqueue(orders(3))
        live.fetchOrders(OrderListQuery())
        http.removeSaved("https://other.example.com")
        assertEquals(3, saved.fetchOrders(OrderListQuery()).total)
        http.removeSaved(configuration.siteOrigin)
        assertTrue(runCatching { saved.fetchOrders(OrderListQuery()) }.isFailure)
    }

    @Test
    fun forgetsTheStoreWhenAccessIsRevoked() = runBlocking {
        server.enqueue(orders(3))
        server.enqueue(orders(4))
        server.enqueue(MockResponse().setResponseCode(403))
        server.enqueue(MockResponse().setResponseCode(401))
        val older = OrderListQuery(start = 50)
        live.fetchOrders(OrderListQuery())
        live.fetchOrders(older)

        runCatching { live.fetchOrders(OrderListQuery()) }
        assertTrue(runCatching { saved.fetchOrders(OrderListQuery()) }.isFailure)
        assertEquals(4, saved.fetchOrders(older).total)

        runCatching { live.fetchOrders(OrderListQuery()) }
        assertTrue(runCatching { saved.fetchOrders(older) }.isFailure)
    }

    @Test
    fun doesNotKeepAReplyThatLandsAfterSignOut() = runBlocking {
        server.enqueue(orders(3).throttleBody(8, 100, TimeUnit.MILLISECONDS))
        val reply = async(Dispatchers.IO) { runCatching { live.fetchOrders(OrderListQuery()) } }
        server.takeRequest()
        delay(150)
        http.removeSaved(configuration.siteOrigin)

        assertTrue(reply.await().isFailure)
        assertTrue(runCatching { saved.fetchOrders(OrderListQuery()) }.isFailure)
        assertFalse(http.isUnreachable.value)
    }

    @Test
    fun resizesOnlyPublicStorePhotos() {
        val resolver = CommeraMediaUrlResolver("https://shop.example.com")
        assertEquals(
            "https://shop.example.com/api/v2/method/commera.api.storefront.images.get_resized_image?path=%2Ffiles%2Fred%20shirt.jpg&width=320",
            resolver.resizedUrl("https://shop.example.com/files/red%20shirt.jpg", 200),
        )
        assertNull(resolver.resizedUrl("https://shop.example.com/private/files/a.jpg", 168))
        assertNull(resolver.resizedUrl("https://shop.example.com/files/a.gif", 168))
        assertNull(resolver.resizedUrl("https://cdn.example.com/files/a.jpg", 168))
        assertNull(resolver.resizedUrl("https://shop.example.com/files/a.jpg", 5000))
    }
}
