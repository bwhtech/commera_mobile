package com.commera.mobile.ui.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderPaymentFilter
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.BottomFade
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.FilterTabStrip
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.QuickActionsBox
import com.commera.mobile.ui.components.ScrollEdge
import com.commera.mobile.ui.components.SearchFieldBar
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.stockLine
import com.commera.mobile.ui.features.orders.OrderRow
import com.commera.mobile.ui.features.orders.clockCaption
import com.commera.mobile.ui.features.products.LowStockSkuRow
import com.commera.mobile.ui.features.products.ProductsState
import com.commera.mobile.ui.features.products.StockAdjustSheet
import com.commera.mobile.ui.features.products.restockActions
import com.commera.mobile.ui.navigation.DashboardDestination
import com.commera.mobile.ui.navigation.NavOverlayRoute
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

enum class SearchScope(val placeholder: String, val hint: String, val emptyHint: String) {
    STORE("Orders, customers, products", "Try an order number, customer or product name.", "Orders and products will appear here."),
    ORDERS("Order number or customer", "Try another order number or customer.", "New orders will appear here."),
    PRODUCTS("Products, colors, sizes", "Try another name, color or size.", "Products you add to your store will appear here."),
}

@Stable
class SearchState(
    val scope: SearchScope,
    initialQuery: String = "",
    orderFilters: OrderListQuery = OrderListQuery(),
    productTab: ProductTabFilter = ProductTabFilter.ALL,
) {
    var query by mutableStateOf(initialQuery)
    var orders by mutableStateOf<List<OrderListItem>>(emptyList())
    var recentOrders by mutableStateOf<List<OrderListItem>>(emptyList())
    var orderFilters by mutableStateOf(orderFilters)
        private set
    var productTab by mutableStateOf(productTab)
        private set
    var isLoadingOrders by mutableStateOf(scope != SearchScope.PRODUCTS)
    var ordersFailed by mutableStateOf(false)
    var shouldFocusField = initialQuery.isEmpty()
    val listState = LazyListState()

    val trimmedQuery: String get() = query.trim()
    val limit: Int
        get() = when {
            scope != SearchScope.STORE -> 50
            else -> if (trimmedQuery.isEmpty()) 3 else 8
        }
    val filterTitle: String?
        get() = listOfNotNull(
            orderFilters.tab.title.takeIf { orderFilters.tab != OrderTabFilter.ALL },
            orderFilters.payment.title.takeIf { orderFilters.payment != OrderPaymentFilter.ALL },
            productTab.title.takeIf { productTab != ProductTabFilter.ALL },
        ).joinToString(" · ").ifEmpty { null }

    fun filterOrders(filters: OrderListQuery) {
        if (filters == orderFilters) return
        orderFilters = filters
        orders = emptyList()
        recentOrders = emptyList()
        isLoadingOrders = true
        listState.requestScrollToItem(0)
    }

    fun filterProducts(tab: ProductTabFilter) {
        productTab = tab
        listState.requestScrollToItem(0)
    }

    fun clearFilters() {
        filterOrders(orderFilters.copy(tab = OrderTabFilter.ALL, payment = OrderPaymentFilter.ALL))
        filterProducts(ProductTabFilter.ALL)
    }
}

@Composable
fun SearchScreen(
    state: SearchState,
    productsState: ProductsState,
    isSettled: Boolean,
    onBack: () -> Unit,
    onOpen: (NavOverlayRoute) -> Unit,
    onSelectProduct: (listingId: String, focusSku: String?) -> Unit,
    onOpenDestination: (DashboardDestination) -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    var restockSku by remember { mutableStateOf<FlatInventorySku?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val fieldFocus = remember { FocusRequester() }
    val query = state.trimmedQuery

    LaunchedEffect(isSettled) {
        if (!isSettled) return@LaunchedEffect
        if (state.shouldFocusField) fieldFocus.requestFocus()
        state.shouldFocusField = false
    }
    LaunchedEffect(session.activeStore?.siteOrigin, attempt) {
        if (state.scope != SearchScope.ORDERS) productsState.load(session.makeCatalogRepository(), session.activeStore?.siteOrigin)
    }
    LaunchedEffect(productsState.toast) {
        if (productsState.toast != null) {
            delay(2400)
            productsState.toast = null
        }
    }
    LaunchedEffect(session.activeStore?.siteOrigin, query, state.orderFilters, attempt) {
        if (state.scope == SearchScope.PRODUCTS) return@LaunchedEffect
        state.isLoadingOrders = true
        state.orders = if (query.isEmpty()) {
            state.recentOrders
        } else {
            state.orders.filter { it.searchableText.contains(query, ignoreCase = true) }
        }
        if (query.isNotEmpty()) delay(250)
        val pageLength = if (state.orderFilters.payment == OrderPaymentFilter.ALL) state.limit else OrderListQuery.LARGEST_PAGE
        val found = runCatching {
            session.makeOrdersRepository().fetchOrders(state.orderFilters.copy(search = query, pageLength = pageLength)).orders.take(state.limit)
        }
        ensureActive()
        state.orders = found.getOrDefault(emptyList())
        if (query.isEmpty()) state.recentOrders = state.orders
        state.ordersFailed = found.isFailure
        state.isLoadingOrders = false
    }

    val searchesProducts = state.scope != SearchScope.ORDERS
    val showsSkuRows = searchesProducts && state.productTab.showsSkuRows
    val listings = remember(productsState.listings, state.productTab, query) {
        if (!searchesProducts || showsSkuRows) emptyList()
        else productsState.listingsIn(state.productTab).filter { it.matches(query) }.take(state.limit)
    }
    val lowStockSkus = remember(productsState.listings, showsSkuRows, query) {
        if (showsSkuRows) productsState.lowStockSkus.filter { it.matchesQuery(query) } else emptyList()
    }
    val destinations = remember(query) {
        DashboardDestination.allDestinations.filter {
            state.scope == SearchScope.STORE && query.isNotEmpty() && it.title.contains(query, ignoreCase = true)
        }
    }
    val hasResults = state.orders.isNotEmpty() || listings.isNotEmpty() || lowStockSkus.isNotEmpty() || destinations.isNotEmpty()
    val listingsFailed = searchesProducts && productsState.errorMessage != null
    val hasFailed = state.ordersFailed || listingsFailed
    val isLoadingListings = searchesProducts && !productsState.hasLoaded && (productsState.isLoading || !listingsFailed)
    val isLoading = state.isLoadingOrders || isLoadingListings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier.padding(start = CommeraSpacing.lg, end = CommeraSpacing.lg, top = CommeraSpacing.sm, bottom = CommeraSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            IconCircleButton(
                contentDescription = "Back",
                iconRes = R.drawable.ic_commera_chevron_left,
                onClick = onBack,
                modifier = Modifier.testTag("navBackButton"),
            )
            SearchFieldBar(
                query = state.query,
                onQueryChange = {
                    state.query = it
                    state.listState.requestScrollToItem(0)
                },
                placeholder = state.scope.placeholder,
                modifier = Modifier.focusRequester(fieldFocus),
            )
        }
        val filterModifier = Modifier.padding(vertical = 4.dp)
        when (state.scope) {
            SearchScope.STORE -> Unit
            SearchScope.ORDERS -> FilterTabStrip(
                tabs = OrderTabFilter.entries,
                selectedTab = state.orderFilters.tab,
                titleFor = { it.title },
                onSelect = { state.filterOrders(state.orderFilters.copy(tab = it)) },
                modifier = filterModifier,
            )
            SearchScope.PRODUCTS -> FilterTabStrip(
                tabs = ProductTabFilter.entries,
                selectedTab = state.productTab,
                titleFor = { it.title },
                onSelect = state::filterProducts,
                modifier = filterModifier,
            )
        }
        ScrollEdge(state.listState, colors.paper, Modifier.weight(1f)) {
            LazyColumn(
                state = state.listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = CommeraSpacing.lg, end = CommeraSpacing.lg, bottom = CommeraSpacing.xl),
            ) {
                item(key = "top") { Spacer(Modifier.height(1.dp)) }
                if (state.orders.isNotEmpty()) {
                    if (query.isEmpty() || state.scope == SearchScope.STORE || state.orderFilters.payment != OrderPaymentFilter.ALL) {
                        item(key = "orders") {
                            val payment = state.orderFilters.payment
                            SearchSectionTitle(
                                when {
                                    payment != OrderPaymentFilter.ALL -> "Orders · ${payment.title}"
                                    query.isEmpty() && state.filterTitle == null -> "Recent orders"
                                    else -> "Orders"
                                },
                            )
                        }
                    }
                    items(state.orders, key = { "order-${it.id}" }) { order ->
                        OrderRow(
                            order = order,
                            caption = when {
                                order.itemSummary != null && !order.searchableText.contains(query, ignoreCase = true) -> "Contains \"$query\""
                                order.dayGroupLabel == "Today" -> order.clockCaption.ifEmpty { "Today" }
                                else -> order.dayGroupLabel
                            },
                            onOpen = onOpen,
                        )
                    }
                }
                if (listings.isNotEmpty()) {
                    if (query.isEmpty() || state.scope == SearchScope.STORE) item(key = "products") { SearchSectionTitle("Products") }
                    items(listings, key = { "product-${it.id}" }) { listing ->
                        ProductResultRow(listing, onClick = { onSelectProduct(listing.id, null) }, onRestock = { restockSku = it })
                    }
                }
                if (lowStockSkus.isNotEmpty()) {
                    item(key = "low-stock") { SearchSectionTitle("Tap + to restock") }
                    items(lowStockSkus, key = { "sku-${it.id}" }) { sku ->
                        LowStockSkuRow(
                            sku = sku,
                            onOpenEditor = { onSelectProduct(sku.variantName, sku.itemCode) },
                            onRestock = { restockSku = sku },
                        )
                    }
                }
                if (destinations.isNotEmpty()) {
                    item(key = "dashboard") { SearchSectionTitle("Store dashboard") }
                    items(destinations, key = { "dashboard-${it.id}" }) { destination ->
                        Text(
                            text = destination.title,
                            color = colors.ink,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onOpenDestination(destination) }
                                .padding(vertical = CommeraSpacing.md),
                        )
                    }
                }
                when {
                    hasFailed && !isLoading -> item(key = "failed") {
                        StateNotice(
                            title = when {
                                !listingsFailed -> "Couldn't search orders"
                                !state.ordersFailed -> "Couldn't search products"
                                else -> "Couldn't search your store"
                            },
                            message = "Check your connection and try again.",
                            actionTitle = "Try again",
                            onAction = { attempt += 1 },
                        )
                    }
                    hasResults -> Unit
                    isLoading && query.isEmpty() -> item(key = "loading") { CommeraLoadingView(title = "Loading your store") }
                    isLoading -> item(key = "searching") {
                        Text(
                            text = "Searching...",
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = CommeraSpacing.xxl),
                        )
                    }
                    state.filterTitle != null -> item(key = "none-in-filter") {
                        StateNotice(
                            title = if (query.isEmpty()) "Nothing in ${state.filterTitle}" else "No results for \"$query\" in ${state.filterTitle}",
                            message = "Look through everything instead.",
                            actionTitle = if (state.scope == SearchScope.ORDERS) "Search all orders" else "Search all products",
                            onAction = state::clearFilters,
                        )
                    }
                    query.isEmpty() -> item(key = "empty") { StateNotice("Nothing here yet", state.scope.emptyHint) }
                    else -> item(key = "none") {
                        StateNotice("No results for \"$query\"", state.scope.hint, "Clear search", { state.query = "" })
                    }
                }
            }
            BottomFade(colors.paper, Modifier.align(Alignment.BottomCenter))
        }
    }

    Box(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(bottom = CommeraSpacing.lg), Alignment.BottomCenter) {
        ToastBanner(toast = productsState.toast)
    }

    restockSku?.let { sku ->
        StockAdjustSheet(
            sku = sku,
            onSubmit = { mode, quantity -> productsState.adjustStock(sku, mode, quantity) },
            onDismiss = { restockSku = null },
        )
    }
}

@Composable
private fun ProductResultRow(listing: ProductListing, onClick: () -> Unit, onRestock: (FlatInventorySku) -> Unit) {
    val colors = CommeraThemeTokens.colors
    QuickActionsBox(listing.title, listing.restockActions(onRestock), onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(vertical = CommeraSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            AuthenticatedProductImage(
                path = listing.imagePath,
                swatchHex = listing.swatchHex,
                modifier = Modifier.size(64.dp),
                cornerRadius = CommeraRadii.control,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = listing.title,
                    color = colors.ink,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stockLine(listing.subtitle, listing),
                    color = colors.sub,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = listing.priceText,
                color = colors.ink,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
private fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        color = CommeraThemeTokens.colors.ink,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.asHeading().padding(top = 14.dp, bottom = 2.dp),
    )
}
