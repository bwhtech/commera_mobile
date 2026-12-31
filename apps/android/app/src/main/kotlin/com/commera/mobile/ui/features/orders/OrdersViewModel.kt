package com.commera.mobile.ui.features.orders

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderListPage
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderPaymentFilter
import com.commera.mobile.core.orders.OrderSortOption
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.orders.OrdersRepository
import com.commera.mobile.core.orders.OrdersRepositoryException
import com.commera.mobile.core.support.CommeraDateParser
import com.commera.mobile.ui.components.ToastMessage
import kotlinx.coroutines.CancellationException

data class OrderDayGroup(
    val id: String,
    val label: String?,
    val orders: List<OrderListItem>,
)

@Stable
class OrdersState(
    initialTab: OrderTabFilter = OrderTabFilter.ALL,
) {
    var selectedTab by mutableStateOf(initialTab)
    var sortOption by mutableStateOf(OrderSortOption.NEWEST)
    var paymentFilter by mutableStateOf(OrderPaymentFilter.ALL)

    var page by mutableStateOf<OrderListPage?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var toast by mutableStateOf<ToastMessage?>(null)
    var reloadToken by mutableIntStateOf(0)
        private set

    private var loadedQuery by mutableStateOf<OrderListQuery?>(null)
    private var loadedStoreOrigin: String? = null
    private var loadGeneration = 0
    private var nextStart by mutableIntStateOf(0)

    var hasLoadMoreFailed by mutableStateOf(false)
        private set

    val query: OrderListQuery
        get() = OrderListQuery(
            tab = selectedTab,
            sort = sortOption,
            payment = paymentFilter,
            pageLength = if (hasPaymentFilter) OrderListQuery.LARGEST_PAGE else OrderListQuery.PAGE,
        )

    val orders: List<OrderListItem> get() = page?.orders ?: emptyList()
    val hasAllOrders: Boolean get() = page?.let { nextStart >= it.total } ?: false
    val hasDisplayablePage: Boolean
        get() = page != null && (orders.isNotEmpty() || loadedQuery == null || loadedQuery == query)
    val hasActiveFilters: Boolean
        get() = selectedTab != OrderTabFilter.ALL || hasPaymentFilter
    val hasCustomSort: Boolean get() = sortOption != OrderSortOption.NEWEST
    val hasPaymentFilter: Boolean get() = paymentFilter != OrderPaymentFilter.ALL
    val showsDayHeaders: Boolean get() = sortOption.groupsByDay

    val dayGroups: List<OrderDayGroup>
        get() {
            if (orders.isEmpty()) return emptyList()
            if (!showsDayHeaders) {
                return listOf(OrderDayGroup(id = "all", label = null, orders = orders))
            }
            val groups = mutableListOf<OrderDayGroup>()
            for (order in orders) {
                val last = groups.lastOrNull()
                if (last != null && last.label == order.dayGroupLabel) {
                    groups[groups.lastIndex] = last.copy(orders = last.orders + order)
                } else {
                    groups.add(
                        OrderDayGroup(
                            id = "${groups.size}-${order.dayGroupLabel}",
                            label = order.dayGroupLabel,
                            orders = listOf(order),
                        ),
                    )
                }
            }
            return groups
        }

    fun rowCaption(order: OrderListItem): String = if (showsDayHeaders) order.clockCaption else order.dayGroupLabel

    suspend fun load(
        repository: OrdersRepository,
        storeOrigin: String,
        saved: OrdersRepository? = null,
    ) {
        val currentQuery = query
        if (loadedStoreOrigin != storeOrigin) {
            page = null
            errorMessage = null
        }
        val isRefresh = page != null && loadedQuery == currentQuery

        loadGeneration += 1
        val generation = loadGeneration
        isLoading = true

        try {
            if (!isRefresh && saved != null) {
                val copy = runCatching { saved.fetchOrders(currentQuery) }.getOrNull()
                if (generation != loadGeneration) return
                if (copy != null) show(copy, currentQuery, storeOrigin, currentQuery.pageLength)
            }
            val wanted = if (isRefresh) nextStart else 0
            var fetched = repository.fetchOrders(currentQuery)
            var start = currentQuery.pageLength
            while (start < minOf(wanted, fetched.total)) {
                fetched = fetched.adding(repository.fetchOrders(currentQuery.copy(start = start)))
                start += currentQuery.pageLength
            }
            if (generation != loadGeneration) return
            show(fetched, currentQuery, storeOrigin, start)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (generation != loadGeneration) return
            val msg = formatOrderError(e)
            when {
                page == null || loadedQuery != currentQuery -> {
                    page = null
                    errorMessage = msg
                }
                e !is CommeraApiException.Offline -> toast = ToastMessage(msg)
            }
        } finally {
            if (generation == loadGeneration) isLoading = false
        }
    }

    suspend fun loadMore(repository: OrdersRepository) {
        val current = page ?: return
        val currentQuery = loadedQuery ?: return
        val generation = loadGeneration
        hasLoadMoreFailed = false
        try {
            val next = repository.fetchOrders(currentQuery.copy(start = nextStart))
            if (generation != loadGeneration) return
            nextStart += currentQuery.pageLength
            page = current.adding(next)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            hasLoadMoreFailed = true
        }
    }

    private fun show(fetched: OrderListPage, fetchedQuery: OrderListQuery, storeOrigin: String, fetchedCount: Int) {
        page = fetched
        nextStart = fetchedCount
        loadedQuery = fetchedQuery
        loadedStoreOrigin = storeOrigin
        errorMessage = null
        hasLoadMoreFailed = false
    }

    fun retry() {
        errorMessage = null
        reloadToken += 1
    }

    fun bumpReload() {
        reloadToken += 1
    }

    fun clearFilters() {
        selectedTab = OrderTabFilter.ALL
        paymentFilter = OrderPaymentFilter.ALL
    }

    fun setPreviewPageForTesting(testPage: OrderListPage) {
        page = testPage
        nextStart = testPage.total
        errorMessage = null
    }
}

private fun OrderListPage.adding(next: OrderListPage) = next.copy(orders = (orders + next.orders).distinctBy { it.id })

val OrderListItem.clockCaption: String
    get() {
        timeLabel?.let { return it }
        val dt = placedDate ?: return ""
        return if (dt.hour == 0 && dt.minute == 0 && dt.second == 0) "" else CommeraDateParser.timeLabel(dt)
    }

fun formatOrderError(error: Throwable): String = when (error) {
    is OrdersRepositoryException -> error.userMessage
    is CommeraApiException -> error.userMessage
    else -> error.message ?: "Something went wrong."
}
