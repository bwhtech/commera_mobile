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
import kotlinx.coroutines.delay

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
    var searchText by mutableStateOf("")
    var sortOption by mutableStateOf(OrderSortOption.NEWEST)
    var paymentFilter by mutableStateOf(OrderPaymentFilter.ALL)

    var page by mutableStateOf<OrderListPage?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var toastMessage by mutableStateOf<String?>(null)
    var reloadToken by mutableIntStateOf(0)
        private set

    private var loadedQuery by mutableStateOf<OrderListQuery?>(null)
    private var loadedStoreOrigin: String? = null
    private var loadGeneration = 0

    val query: OrderListQuery
        get() = OrderListQuery(
            tab = selectedTab,
            search = searchText.trim(),
            sort = sortOption,
            payment = paymentFilter,
        )

    val orders: List<OrderListItem> get() = page?.orders ?: emptyList()
    val hasDisplayablePage: Boolean
        get() = page != null && (orders.isNotEmpty() || loadedQuery == null || loadedQuery == query)
    val hasActiveFilters: Boolean
        get() = searchText.isNotBlank() || selectedTab != OrderTabFilter.ALL || hasPaymentFilter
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

    fun rowCaption(order: OrderListItem): String {
        if (!showsDayHeaders) return order.dayGroupLabel
        order.timeLabel?.let { return it }
        val dt = order.placedDate ?: return ""
        return if (dt.hour == 0 && dt.minute == 0 && dt.second == 0) "" else CommeraDateParser.timeLabel(dt)
    }

    suspend fun load(
        repository: OrdersRepository,
        storeOrigin: String,
        debounceSearch: Boolean = true,
    ) {
        val currentQuery = query
        if (loadedStoreOrigin != storeOrigin) {
            page = null
            errorMessage = null
        }

        if (debounceSearch && loadedQuery != null && loadedQuery?.search != currentQuery.search && page != null) {
            delay(250)
        }

        loadGeneration += 1
        val generation = loadGeneration
        isLoading = true

        try {
            val fetched = repository.fetchOrders(currentQuery)
            if (generation != loadGeneration) return
            page = fetched
            loadedQuery = currentQuery
            loadedStoreOrigin = storeOrigin
            errorMessage = null
        } catch (e: Exception) {
            if (generation != loadGeneration) return
            val msg = formatOrderError(e)
            if (hasDisplayablePage) toastMessage = msg else errorMessage = msg
        } finally {
            if (generation == loadGeneration) isLoading = false
        }
    }

    fun retry() {
        errorMessage = null
        reloadToken += 1
    }

    fun bumpReload() {
        reloadToken += 1
    }

    fun clearSearchAndFilters() {
        searchText = ""
        selectedTab = OrderTabFilter.ALL
        paymentFilter = OrderPaymentFilter.ALL
    }

    fun setPreviewPageForTesting(testPage: OrderListPage) {
        page = testPage
        errorMessage = null
    }
}

fun formatOrderError(error: Throwable): String = when (error) {
    is OrdersRepositoryException -> error.userMessage
    is CommeraApiException -> error.userMessage
    else -> error.message ?: "Something went wrong."
}
