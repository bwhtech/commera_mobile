package com.commera.mobile.ui.features.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.FilterTabStrip
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.QuickAction
import com.commera.mobile.ui.components.QuickActionsBox
import com.commera.mobile.ui.components.ScrollEdge
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.fadesInAfter
import com.commera.mobile.ui.navigation.NavOverlayRoute
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    state: OrdersState,
    onOpen: (NavOverlayRoute) -> Unit,
    onOpenSearch: () -> Unit = {},
    scrollToTop: Flow<Unit> = emptyFlow(),
) {
    val listState = rememberLazyListState()
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    val storeOrigin = session.activeStore?.siteOrigin ?: ""

    var isShowingFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(storeOrigin, state.query, state.reloadToken, session.reconnects) {
        if (session.activeStore != null) {
            state.load(session.makeOrdersRepository(), storeOrigin, session.savedOrdersRepository())
        }
    }

    val isNearEnd by remember {
        derivedStateOf { listState.layoutInfo.run { (visibleItemsInfo.lastOrNull()?.index ?: 0) >= totalItemsCount - 10 } }
    }
    val canLoadMore = state.page != null && !state.isLoading && !state.hasAllOrders && !state.hasLoadMoreFailed
    LaunchedEffect(isNearEnd, state.page, canLoadMore) {
        if (isNearEnd && canLoadMore) state.loadMore(session.makeOrdersRepository())
    }

    LaunchedEffect(scrollToTop) { scrollToTop.collect { listState.animateScrollToItem(0) } }

    LaunchedEffect(state.toast) {
        if (state.toast != null) {
            delay(2400)
            state.toast = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .statusBarsPadding(),
    ) {
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.hasDisplayablePage,
            onRefresh = {
                scope.launch { state.load(session.makeOrdersRepository(), storeOrigin, session.savedOrdersRepository()) }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = CommeraSpacing.lg, end = 16.dp)
                        .padding(top = 10.dp, bottom = CommeraSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
                ) {
                    Text(
                        text = "Orders",
                        color = colors.ink,
                        style = MaterialTheme.typography.displaySmall.copy(letterSpacing = (-0.6).sp),
                        modifier = Modifier.weight(1f).asHeading(),
                    )
                    IconCircleButton(
                        contentDescription = "Search orders",
                        iconRes = R.drawable.ic_commera_search,
                        onClick = onOpenSearch,
                    )
                    IconCircleButton(
                        contentDescription = "Sort and filter orders",
                        iconRes = R.drawable.ic_commera_list_filter,
                        dotDescription = "On".takeIf { state.hasCustomSort || state.hasPaymentFilter },
                        onClick = { isShowingFilterSheet = true },
                        modifier = Modifier.testTag("filterOrdersButton"),
                    )
                }
                FilterTabStrip(
                    tabs = OrderTabFilter.entries,
                    selectedTab = state.selectedTab,
                    titleFor = { it.title },
                    onSelect = {
                        state.selectedTab = it
                        scope.launch { listState.scrollToItem(0) }
                    },
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                ScrollEdge(listState, colors.paper) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().fadesInAfter(!state.hasDisplayablePage && state.errorMessage == null),
                    ) {
                        item(key = "top") { Spacer(Modifier.height(1.dp)) }
                        when {
                            state.errorMessage != null && !state.hasDisplayablePage -> {
                                item(key = "error") {
                                    StateNotice(
                                        title = "Couldn't load orders",
                                        message = state.errorMessage.orEmpty(),
                                        actionTitle = "Try again",
                                        onAction = state::retry,
                                    )
                                }
                            }
                            !state.hasDisplayablePage -> {
                                item(key = "loading") {
                                    CommeraLoadingView(
                                        title = "Loading orders",
                                        modifier = Modifier.padding(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.md),
                                    )
                                }
                            }
                            state.orders.isEmpty() && state.hasAllOrders -> {
                                item(key = "empty") {
                                    if (state.hasActiveFilters) {
                                        StateNotice(
                                            title = "No matching orders",
                                            message = "Try changing your filters.",
                                            actionTitle = "Clear filters",
                                            onAction = state::clearFilters,
                                        )
                                    } else {
                                        StateNotice("No orders yet", "New orders will appear here.")
                                    }
                                }
                            }
                            else -> {
                                state.dayGroups.forEach { group ->
                                    group.label?.let { dayLabel ->
                                        item(key = "group-hdr-${group.id}") {
                                            Row(
                                                modifier = Modifier
                                                    .padding(horizontal = CommeraSpacing.lg)
                                                    .padding(top = 14.dp, bottom = 2.dp),
                                            ) {
                                                Text(
                                                    text = dayLabel,
                                                    color = colors.ink,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    modifier = Modifier.weight(1f).alignByBaseline().asHeading(),
                                                )
                                                if (group != state.dayGroups.last() || state.hasAllOrders) {
                                                    Text(
                                                        text = if (group.orders.size == 1) "1 order" else "${group.orders.size} orders",
                                                        color = colors.sub,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        modifier = Modifier.alignByBaseline(),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    items(
                                        items = group.orders,
                                        key = { o -> "${group.id}-${o.id}" },
                                    ) { order ->
                                        Column(modifier = Modifier.padding(horizontal = CommeraSpacing.lg)) {
                                            OrderRow(
                                                order = order,
                                                caption = state.rowCaption(order),
                                                onOpen = onOpen,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.hasDisplayablePage && !state.hasAllOrders) {
                            item(key = "more") {
                                if (state.hasLoadMoreFailed) {
                                    TextButton(
                                        onClick = { scope.launch { state.loadMore(session.makeOrdersRepository()) } },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Load more orders", color = colors.hot) }
                                } else {
                                    CommeraLoadingView(
                                        title = "Loading more orders",
                                        rows = 1,
                                        modifier = Modifier.padding(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.md),
                                    )
                                }
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }
        }

        ToastBanner(
            toast = state.toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        )
    }

    if (isShowingFilterSheet) {
        OrderFilterSheet(state = state, onDismiss = { isShowingFilterSheet = false })
    }
}

@Composable
fun OrderRow(
    order: OrderListItem,
    caption: String,
    onOpen: (NavOverlayRoute) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val (status, statusColor) = when {
        order.tabStatus == OrderTabFilter.UNPAID -> order.paymentLabel to colors.bad
        order.fulfilmentStateKey == "to_fulfil" || order.tabStatus == OrderTabFilter.TO_SHIP -> order.fulfilmentLabel to colors.hot
        else -> order.fulfilmentLabel to colors.sub
    }
    val owesPayment = !order.isPaid && order.tabStatus != OrderTabFilter.UNPAID && order.fulfilmentStateKey != "cancelled"
    val context = LocalContext.current
    val actions = listOfNotNull(
        QuickAction("Ship order", R.drawable.ic_commera_truck) { onOpen(NavOverlayRoute.ShipOrder(order.name)) }.takeIf { order.isReadyToShip },
        QuickAction("Mark as paid", R.drawable.ic_commera_banknote) {
            onOpen(NavOverlayRoute.OrderDetail(order.name, isRecordingPayment = true))
        }.takeIf { order.tabStatus == OrderTabFilter.UNPAID },
        QuickAction("Copy order number", R.drawable.ic_commera_receipt_text) { context.copyText("order number", order.displayNumber) },
    )
    QuickActionsBox(order.displayNumber, actions, onClick = { onOpen(NavOverlayRoute.OrderDetail(order.name)) }) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = CommeraSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            order.imagePath?.let { AuthenticatedProductImage(path = it, swatchHex = null, modifier = Modifier.size(64.dp), cornerRadius = CommeraRadii.control) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                    Text(
                        text = order.customerName,
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = CurrencyFormatter.formatCompactPrice(order.grandTotal, order.currency),
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    )
                }
                Text(
                    text = order.itemSummary ?: if (order.itemCount == 1) "1 item" else "${order.itemCount} items",
                    color = colors.sub,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                    Text(
                        text = listOf(order.displayNumber, caption.replace(' ', '\u00A0')).filter { it.isNotEmpty() }.joinToString(" · "),
                        color = colors.sub,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (owesPayment) "${order.paymentLabel} · $status" else status,
                        color = statusColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (statusColor == colors.sub) FontWeight.Normal else FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
fun OrderStatusPills(
    isPaid: Boolean,
    paymentLabel: String,
    fulfilmentStateKey: String,
    fulfilmentLabel: String,
) {
    val paymentTone = if (isPaid) StatusPillTone.GREEN else StatusPillTone.GRAY
    val fulfilmentTone = when (fulfilmentStateKey) {
        "delivered", "closed" -> StatusPillTone.GREEN
        "shipped", "fulfilled", "processing", "in_progress" -> StatusPillTone.BLUE
        "cancelled" -> StatusPillTone.RED
        "returned", "partially_returned", "Closed" -> StatusPillTone.GRAY
        "to_fulfil" -> StatusPillTone.PEACH
        else -> StatusPillTone.GOLD
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StatusPill(text = paymentLabel, tone = paymentTone)
        StatusPill(text = fulfilmentLabel, tone = fulfilmentTone)
    }
}
