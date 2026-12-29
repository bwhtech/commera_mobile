package com.commera.mobile.ui.features.orders

import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.orders.DemoOrdersRepository
import com.commera.mobile.core.orders.OrderListPage
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.orders.OrdersRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STORE = "https://shop.example.com"

private class ManyOrders(var isOffline: Boolean = false) : OrdersRepository by DemoOrdersRepository() {
    private val demo = DemoOrdersRepository()

    override suspend fun fetchOrders(query: OrderListQuery): OrderListPage {
        if (isOffline) throw CommeraApiException.Offline
        val sample = demo.fetchOrders(OrderListQuery()).orders.first()
        val all = (1..120).map { sample.copy(name = "SO-$it") }
        return OrderListPage(orders = all.drop(query.start).take(query.pageLength), total = all.size)
    }
}

class OrdersStateTest {
    private val state = OrdersState()

    @Test
    fun loadsMoreUntilAllOrdersAreShownAndKeepsThemOnRefresh() = runBlocking {
        val store = ManyOrders()
        state.load(store, STORE)
        assertEquals(50, state.orders.size)
        state.loadMore(store)
        assertFalse(state.hasAllOrders)
        state.loadMore(store)
        assertEquals(120, state.orders.size)
        assertTrue(state.hasAllOrders)
        state.load(store, STORE)
        assertEquals(120, state.orders.size)
    }

    @Test
    fun showsSavedOrdersWhenOffline() = runBlocking {
        state.load(ManyOrders(isOffline = true), STORE, saved = ManyOrders())
        assertEquals(50, state.orders.size)
        assertNull(state.errorMessage)
    }

    @Test
    fun offlineWithNothingSavedDoesNotKeepAnotherTabsOrders() = runBlocking {
        val store = ManyOrders()
        state.load(store, STORE)
        store.isOffline = true
        state.selectedTab = OrderTabFilter.UNPAID
        state.load(store, STORE, saved = store)
        assertTrue(state.orders.isEmpty())
        assertNotNull(state.errorMessage)
    }

    @Test
    fun failedLoadMoreCanBeRetried() = runBlocking {
        val store = ManyOrders()
        state.load(store, STORE)
        store.isOffline = true
        state.loadMore(store)
        assertTrue(state.hasLoadMoreFailed)
        store.isOffline = false
        state.loadMore(store)
        assertEquals(100, state.orders.size)
    }
}
