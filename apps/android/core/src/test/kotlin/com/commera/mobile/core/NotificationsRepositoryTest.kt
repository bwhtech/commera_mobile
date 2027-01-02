package com.commera.mobile.core

import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.catalog.DemoCatalogRepository
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.notifications.DefaultNotificationsRepository
import com.commera.mobile.core.notifications.MerchantNotificationKind
import com.commera.mobile.core.orders.DemoOrdersRepository
import com.commera.mobile.core.orders.OrderListPage
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.orders.OrdersRepository
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NotificationsRepositoryTest {
    private val failingOrders = object : OrdersRepository by DemoOrdersRepository() {
        override suspend fun fetchOrders(query: OrderListQuery): OrderListPage = throw IOException("offline")
    }
    private val failingCatalog = object : CatalogRepository by DemoCatalogRepository() {
        override suspend fun fetchLowStockSKUs(): List<FlatInventorySku> = throw IOException("offline")
    }

    @Test
    fun fetchNotifications_failsInsteadOfLookingEmpty() {
        assertThrows(IOException::class.java) {
            runBlocking { DefaultNotificationsRepository().fetchNotifications(failingOrders, failingCatalog) }
        }
    }

    @Test
    fun fetchNotifications_keepsWhatLoadedWhenOneSourceFails() = runBlocking {
        val loaded = DefaultNotificationsRepository().fetchNotifications(failingOrders, DemoCatalogRepository())
        assertEquals(listOf(MerchantNotificationKind.LOW_STOCK), loaded.map { it.kind })
    }

    @Test
    fun fetchNotifications_skipsACancelledOrderAsTheNewOrder() = runBlocking {
        val closedFirst = object : OrdersRepository by DemoOrdersRepository() {
            override suspend fun fetchOrders(query: OrderListQuery): OrderListPage {
                val page = DemoOrdersRepository().fetchOrders(query.copy(pageLength = 50))
                return page.copy(orders = page.orders.sortedByDescending { it.tabStatus == OrderTabFilter.CLOSED })
            }
        }
        val newest = closedFirst.fetchOrders(OrderListQuery()).orders.first { it.tabStatus != OrderTabFilter.CLOSED }
        val loaded = DefaultNotificationsRepository().fetchNotifications(closedFirst, failingCatalog)
        assertEquals(listOf<String?>(newest.name), loaded.map { it.targetOrderId })
    }
}
