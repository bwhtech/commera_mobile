package com.commera.mobile.ui.features.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.FilterTabStrip
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.LoaderIllustration
import com.commera.mobile.ui.components.SearchFieldBar
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.state.LocalAppSession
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
    onSelectOrder: (String) -> Unit,
    scrollToTop: Flow<Unit> = emptyFlow(),
) {
    val listState = rememberLazyListState()
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    val storeOrigin = session.activeStore?.siteOrigin ?: ""

    var isShowingSortSheet by remember { mutableStateOf(false) }
    var isShowingPaymentSheet by remember { mutableStateOf(false) }

    LaunchedEffect(storeOrigin, state.query, state.reloadToken) {
        if (session.activeStore != null) {
            state.load(session.makeOrdersRepository(), storeOrigin, debounceSearch = true)
        }
    }

    LaunchedEffect(scrollToTop) { scrollToTop.collect { listState.animateScrollToItem(0) } }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2400)
            state.toastMessage = null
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
                scope.launch { state.load(session.makeOrdersRepository(), storeOrigin, debounceSearch = false) }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CommeraSpacing.xl)
                            .padding(top = 10.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Orders",
                            color = colors.ink,
                            style = MaterialTheme.typography.displaySmall.copy(letterSpacing = (-1.1).sp),
                            modifier = Modifier.weight(1f),
                        )
                        Box {
                            IconCircleButton(
                                contentDescription = "Sort orders",
                                iconRes = R.drawable.ic_commera_arrow_down_up,
                                onClick = { isShowingSortSheet = true },
                                modifier = Modifier.testTag("sortOrdersButton"),
                            )
                            if (state.hasCustomSort) {
                                ActiveDot(Modifier.align(Alignment.TopEnd))
                            }
                        }
                        Box {
                            IconCircleButton(
                                contentDescription = "Filter orders",
                                iconRes = R.drawable.ic_commera_list_filter,
                                onClick = { isShowingPaymentSheet = true },
                                modifier = Modifier.testTag("filterOrdersButton"),
                            )
                            if (state.hasPaymentFilter) {
                                ActiveDot(Modifier.align(Alignment.TopEnd))
                            }
                        }
                    }
                }

                item(key = "search") {
                    SearchFieldBar(
                        query = state.searchText,
                        onQueryChange = { state.searchText = it },
                        placeholder = "Search orders",
                        modifier = Modifier
                            .padding(horizontal = CommeraSpacing.xl)
                            .testTag("ordersSearchField"),
                    )
                }

                stickyHeader(key = "tabs") {
                    FilterTabStrip(
                        tabs = OrderTabFilter.entries,
                        selectedTab = state.selectedTab,
                        titleFor = { it.title },
                        onSelect = {
                            state.selectedTab = it
                            if (listState.firstVisibleItemIndex > 2) scope.launch { listState.scrollToItem(2) }
                        },
                        modifier = Modifier.background(colors.paper).padding(vertical = 6.dp),
                    )
                }

                when {
                    state.errorMessage != null && !state.hasDisplayablePage -> {
                        item(key = "error") {
                            OrdersStateNotice(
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
                                illustration = LoaderIllustration.ON_THE_MOVE,
                                modifier = Modifier.padding(top = 40.dp),
                            )
                        }
                    }
                    state.orders.isEmpty() -> {
                        item(key = "empty") {
                            if (state.hasActiveFilters) {
                                OrdersStateNotice(
                                    title = "No matching orders",
                                    message = "Try another search or change your filters.",
                                    actionTitle = "Clear search and filters",
                                    onAction = state::clearSearchAndFilters,
                                )
                            } else {
                                OrdersStateNotice("No orders yet", "New orders will appear here.")
                            }
                        }
                    }
                    else -> {
                        state.dayGroups.forEach { group ->
                            group.label?.let { dayLabel ->
                                item(key = "group-hdr-${group.id}") {
                                    Text(
                                        text = dayLabel,
                                        color = colors.sub,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier
                                            .padding(horizontal = CommeraSpacing.xl)
                                            .padding(top = 14.dp, bottom = 2.dp),
                                    )
                                }
                            }
                            items(
                                items = group.orders,
                                key = { o -> "${group.id}-${o.id}" },
                            ) { order ->
                                Column(modifier = Modifier.padding(horizontal = CommeraSpacing.xl)) {
                                    OrderRow(
                                        order = order,
                                        caption = state.rowCaption(order),
                                        onClick = { onSelectOrder(order.name) },
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        ToastBanner(
            message = state.toastMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
        )
    }

    if (isShowingSortSheet) {
        OrderSortSheet(
            selected = state.sortOption,
            onSelect = { state.sortOption = it },
            onDismiss = { isShowingSortSheet = false },
        )
    }

    if (isShowingPaymentSheet) {
        OrderPaymentFilterSheet(
            selected = state.paymentFilter,
            onSelect = { state.paymentFilter = it },
            onDismiss = { isShowingPaymentSheet = false },
        )
    }
}

@Composable
private fun ActiveDot(modifier: Modifier = Modifier) {
    val colors = CommeraThemeTokens.colors
    Box(
        modifier = modifier
            .offset(x = (-6).dp, y = 6.dp)
            .size(9.dp)
            .clip(CircleShape)
            .background(colors.brand)
            .border(1.5.dp, colors.paper, CircleShape),
    )
}

@Composable
private fun OrderRow(
    order: OrderListItem,
    caption: String,
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val (status, statusColor) = when {
        order.tabStatus == OrderTabFilter.UNPAID -> order.paymentLabel to colors.bad
        order.fulfilmentStateKey == "to_fulfil" -> "To ship" to colors.hot
        order.tabStatus == OrderTabFilter.TO_SHIP -> order.fulfilmentLabel to colors.hot
        else -> order.fulfilmentLabel to colors.sub
    }
    val owesPayment = !order.isPaid && order.tabStatus != OrderTabFilter.UNPAID && order.fulfilmentStateKey != "cancelled"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = CommeraSpacing.md),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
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
                text = CurrencyFormatter.format(order.grandTotal, order.currency),
                color = colors.ink,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
        }
        Text(
            text = if (order.itemCount == 1) "1 item" else "${order.itemCount} items",
            color = colors.sub,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
            Text(
                text = listOf(order.displayNumber, caption).filter { it.isNotEmpty() }.joinToString(" · "),
                color = colors.sub,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (owesPayment) "${order.paymentLabel} · $status" else status,
                color = statusColor,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            )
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
        "returned" -> StatusPillTone.GRAY
        else -> StatusPillTone.GOLD
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StatusPill(text = paymentLabel, tone = paymentTone)
        StatusPill(text = fulfilmentLabel, tone = fulfilmentTone)
    }
}

@Composable
private fun OrdersStateNotice(
    title: String,
    message: String,
    actionTitle: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CommeraSpacing.xl, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = title, color = colors.ink, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(text = message, color = colors.sub, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (actionTitle != null && onAction != null) {
            OutlinedButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(text = actionTitle, color = colors.hot, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
