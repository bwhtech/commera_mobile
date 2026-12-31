package com.commera.mobile.ui.features.home

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.orders.OrdersRepository
import com.commera.mobile.R
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.metrics.HomeMetricsPayload
import com.commera.mobile.core.metrics.MetricKind
import com.commera.mobile.core.metrics.MetricSummary
import com.commera.mobile.core.metrics.MetricsRange
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.fadesInAfter
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.LoadingLayout
import com.commera.mobile.ui.components.MerchantSection
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.ScrollEdge
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.StrongEaseOut
import com.commera.mobile.ui.components.ToastMessage
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.state.AppSessionController
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenStoreSwitcher: () -> Unit,
    onOpenNotifications: () -> Unit,
    hasUnreadNotifications: Boolean,
    onSelectOrdersFilter: (OrderTabFilter) -> Unit,
    onSelectLowStock: () -> Unit,
    onSelectProductsTab: () -> Unit,
    onSelectTopProduct: (String) -> Unit,
    scrollToTop: Flow<Unit> = emptyFlow(),
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollToTop) { scrollToTop.collect { scrollState.animateScrollTo(0) } }
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()

    val prefs = LocalContext.current.getSharedPreferences("commera_ui_prefs", Context.MODE_PRIVATE)
    var range by remember { mutableStateOf(MetricsRange.homeChoices.find { it.wireValue == prefs.getString("home_range", null) } ?: MetricsRange.LAST_30_DAYS) }
    val storeMetrics = session.homeMetrics
    val payload = remember(storeMetrics, range) { storeMetrics?.showing(range) }
    val attentionPreview by produceState(AttentionPreview(), session.activeStore, storeMetrics, session.isLoadingMetrics) {
        if (payload == null) return@produceState
        val savedOrders = session.savedOrdersRepository()
        val savedCatalog = session.savedCatalogRepository()
        if (session.isLoadingMetrics && savedOrders != null && savedCatalog != null) {
            value = loadAttentionPreview(savedOrders, savedCatalog, value)
        } else {
            value = loadAttentionPreview(session.makeOrdersRepository(), session.makeCatalogRepository(), value)
        }
    }
    val activeMetric = payload?.metric(session.selectedMetricKind) ?: payload?.metrics?.firstOrNull()

    val refreshError = session.metricsErrorMessage.takeIf { payload != null }
    LaunchedEffect(refreshError) {
        if (refreshError != null) {
            delay(2400)
            session.metricsErrorMessage = null
        }
    }

    PullToRefreshBox(
        isRefreshing = session.isLoadingMetrics && payload != null,
        onRefresh = { scope.launch { session.loadMetrics() } },
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .statusBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            HomeHeader(
                storeName = session.activeStore?.storeName ?: "Commera",
                hasUnreadNotifications = hasUnreadNotifications,
                onOpenSearch = onOpenSearch,
                onOpenStoreSwitcher = onOpenStoreSwitcher,
                onOpenNotifications = onOpenNotifications,
                modifier = Modifier.padding(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.sm),
            )
            ScrollEdge(scrollState, colors.paper) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .fadesInAfter(payload == null && session.metricsErrorMessage == null)
                        .verticalScroll(scrollState)
                        .padding(horizontal = CommeraSpacing.lg)
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xl),
                ) {
                    when {
                        payload != null && activeMetric != null -> {
                            SalesCard(
                                payload = payload,
                                activeMetric = activeMetric,
                                onSelectMetric = { kind -> session.selectedMetricKind = kind },
                                onSelectRange = {
                                    range = it
                                    prefs.edit().putString("home_range", it.wireValue).apply()
                                },
                            )
                            AttentionSection(
                                payload = payload,
                                preview = attentionPreview,
                                onOpenOrders = onSelectOrdersFilter,
                                onOpenLowStock = onSelectLowStock,
                            )
                            TopProductsSection(
                                payload = payload,
                                onSelectProductsTab = onSelectProductsTab,
                                onSelectTopProduct = onSelectTopProduct,
                            )
                        }
                        session.metricsErrorMessage != null -> {
                            StateNotice(
                                title = "Couldn't load your store",
                                message = session.metricsErrorMessage.orEmpty(),
                                actionTitle = "Try again",
                                onAction = { scope.launch { session.loadMetrics() } },
                                secondaryTitle = "Switch store",
                                onSecondary = onOpenStoreSwitcher,
                            )
                        }
                        else -> {
                            CommeraLoadingView(title = "Loading store", layout = LoadingLayout.HOME)
                        }
                    }
                }
            }
        }
        ToastBanner(
            toast = refreshError?.let { ToastMessage(it) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun HomeHeader(
    storeName: String,
    hasUnreadNotifications: Boolean,
    onOpenSearch: () -> Unit,
    onOpenStoreSwitcher: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(CommeraRadii.control))
                    .clickable(role = Role.Button, onClick = onOpenStoreSwitcher)
                    .padding(end = 8.dp)
                    .testTag("homeStoreSwitcherButton"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                CommeraMark(size = 32.dp)
                BasicText(
                    text = storeName,
                    style = MaterialTheme.typography.headlineMedium.copy(color = colors.ink),
                    autoSize = TextAutoSize.StepBased(13.sp, MaterialTheme.typography.headlineMedium.fontSize),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_commera_chevron_down),
                    contentDescription = "Switch store",
                    tint = colors.ink,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        IconCircleButton(
            contentDescription = "Search store",
            iconRes = R.drawable.ic_commera_search,
            onClick = onOpenSearch,
            modifier = Modifier.offset(x = 4.dp),
        )
        IconCircleButton(
            contentDescription = "Notifications",
            iconRes = R.drawable.ic_commera_bell,
            dotDescription = "Unread".takeIf { hasUnreadNotifications },
            onClick = onOpenNotifications,
            modifier = Modifier.offset(x = 4.dp).testTag("homeNotificationsButton"),
        )
    }
}

@Composable
private fun SalesCard(
    payload: HomeMetricsPayload,
    activeMetric: MetricSummary,
    onSelectMetric: (MetricKind) -> Unit,
    onSelectRange: (MetricsRange) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    var selectedDayIndex by remember(activeMetric) { mutableStateOf<Int?>(null) }
    val selectedDay = selectedDayIndex?.let(activeMetric.days::getOrNull)
    val secondaryMetrics = payload.metrics.filter { it.kind != activeMetric.kind }

    MerchantSection {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = activeMetric.label,
                    color = colors.sub,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (activeMetric.series.isNotEmpty() || activeMetric.days.isNotEmpty()) {
                    RangeMenu(payload.range, selectedDay?.label, enabled = activeMetric.days.isNotEmpty(), onSelectRange)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                AnimatedContent(
                    targetState = activeMetric.formattedValue,
                    modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                    transitionSpec = {
                        fadeIn(tween(160, delayMillis = 70, easing = StrongEaseOut)) togetherWith fadeOut(tween(80)) using SizeTransform(clip = false)
                    },
                    label = "salesValue",
                ) { value ->
                    BasicText(
                        text = selectedDay?.formattedValue ?: value,
                        style = MaterialTheme.typography.displaySmall.copy(color = colors.ink, fontSize = 44.sp, letterSpacing = (-1).sp, fontFeatureSettings = "tnum"),
                        autoSize = TextAutoSize.StepBased(18.sp, 44.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(Modifier.alignByBaseline().alpha(if (selectedDay == null && payload.range != MetricsRange.TODAY) 1f else 0f)) { TrendBadge(activeMetric.deltaPercent) }
            }

            if (activeMetric.series.isNotEmpty()) {
                SalesMetricChart(activeMetric, payload.axisLabels, selectedDayIndex, onSelectIndex = { selectedDayIndex = it })
            }

            MerchantHairlineDivider(modifier = Modifier.padding(top = CommeraSpacing.xs))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(top = CommeraSpacing.xs),
            ) {
                secondaryMetrics.forEachIndexed { index, metric ->
                    if (index > 0) {
                        VerticalDivider(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(start = 6.dp, end = CommeraSpacing.lg),
                            thickness = 0.8.dp,
                            color = colors.line,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Button, enabled = metric.series.isNotEmpty()) { onSelectMetric(metric.kind) },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = metric.label,
                            modifier = Modifier.weight(1f),
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        BasicText(
                            text = if (metric.kind == MetricKind.TOTAL_SALES) {
                                CurrencyFormatter.formatCompactPrice(metric.value, payload.currency)
                            } else metric.formattedValue,
                            style = MaterialTheme.typography.titleLarge.copy(color = colors.ink, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            autoSize = TextAutoSize.StepBased(14.sp, MaterialTheme.typography.titleLarge.fontSize),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val showsTrend = payload.range == MetricsRange.LAST_30_DAYS || payload.range == MetricsRange.LAST_7_DAYS && metric.days.isNotEmpty()
                        Box(Modifier.alpha(if (showsTrend) 1f else 0f)) { TrendBadge(metric.deltaPercent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeMenu(range: MetricsRange, dayLabel: String?, enabled: Boolean, onSelect: (MetricsRange) -> Unit) {
    val colors = CommeraThemeTokens.colors
    var isOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(CommeraRadii.control))
                .clickable(enabled = enabled, role = Role.DropdownList) { isOpen = true }
                .testTag("homeRangeButton"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
        ) {
            Text(dayLabel ?: range.displayLabel, color = colors.sub, style = MaterialTheme.typography.bodyMedium)
            Icon(
                painter = painterResource(R.drawable.ic_commera_chevron_down),
                contentDescription = null,
                modifier = Modifier.size(14.dp).alpha(if (enabled && dayLabel == null) 1f else 0f),
                tint = colors.sub,
            )
        }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            shape = RoundedCornerShape(CommeraRadii.card),
            containerColor = colors.paper,
            border = BorderStroke(1.dp, colors.line),
        ) {
            MetricsRange.homeChoices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice.displayLabel, style = MaterialTheme.typography.bodyLarge) },
                    trailingIcon = {
                        if (choice == range) Icon(painterResource(R.drawable.ic_commera_check), null, Modifier.size(18.dp), tint = colors.ink)
                    },
                    onClick = {
                        isOpen = false
                        onSelect(choice)
                    },
                    modifier = Modifier.semantics { selected = choice == range },
                )
            }
        }
    }
}

@Composable
private fun TrendBadge(change: Double?) {
    val deltaPercent = change ?: 0.0
    val rounded = String.format(Locale.US, "%.1f", deltaPercent).removeSuffix(".0")
    val colors = CommeraThemeTokens.colors
    val (text, color) = when {
        change == null -> "" to colors.sub
        abs(deltaPercent) < 0.05 -> "0%" to colors.sub
        deltaPercent > 0 -> "+$rounded%" to colors.good
        else -> "$rounded%" to colors.bad
    }
    Text(text, color = color, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
}

private data class AttentionPreview(
    val toShip: List<OrderListItem> = emptyList(),
    val unpaid: List<OrderListItem> = emptyList(),
    val lowStock: List<FlatInventorySku> = emptyList(),
)

private suspend fun loadAttentionPreview(
    orders: OrdersRepository,
    catalog: CatalogRepository,
    previous: AttentionPreview,
): AttentionPreview = coroutineScope {
    suspend fun firstOrders(tab: OrderTabFilter, known: List<OrderListItem>) = try {
        orders.fetchOrders(OrderListQuery(tab = tab, pageLength = 3)).orders.take(3)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        known
    }
    val toShip = async { firstOrders(OrderTabFilter.TO_SHIP, previous.toShip) }
    val unpaid = async { firstOrders(OrderTabFilter.UNPAID, previous.unpaid) }
    val lowStock = async {
        try {
            catalog.fetchLowStockSKUs().sortedBy { it.stock }.distinctBy { it.variantName }.take(3)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            previous.lowStock
        }
    }
    AttentionPreview(toShip.await(), unpaid.await(), lowStock.await())
}

@Composable
private fun AttentionSection(
    payload: HomeMetricsPayload,
    preview: AttentionPreview,
    onOpenOrders: (OrderTabFilter) -> Unit,
    onOpenLowStock: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val (toShip, unpaid, lowStock) = payload.attention
    val pileSize = if (LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale >= 1.3f) 1 else 3
    val pileWidth = if (pileSize == 1) 56.dp else 72.dp
    val rows = buildList<@Composable () -> Unit> {
        if (toShip > 0) add {
            AttentionPreviewRow(
                title = if (toShip == 1) "1 order to ship" else "$toShip orders to ship",
                names = preview.toShip.take(pileSize).map { it.customerName.substringBefore(' ') },
                total = toShip,
                onClick = { onOpenOrders(OrderTabFilter.TO_SHIP) },
                photos = preview.toShip.take(pileSize).map { order -> { AttentionOrderTile(order, colors.tint) } },
                pileWidth = pileWidth,
            )
        }
        if (unpaid > 0) add {
            AttentionPreviewRow(
                title = if (unpaid == 1) "1 unpaid order" else "$unpaid unpaid orders",
                names = preview.unpaid.take(pileSize).map { it.customerName.substringBefore(' ') },
                total = unpaid,
                onClick = { onOpenOrders(OrderTabFilter.UNPAID) },
                photos = preview.unpaid.take(pileSize).map { order -> { AttentionOrderTile(order, colors.rose) } },
                pileWidth = pileWidth,
            )
        }
        if (lowStock > 0) add {
            AttentionPreviewRow(
                title = if (lowStock == 1) "1 item low on stock" else "$lowStock items low on stock",
                names = preview.lowStock.take(1).map { it.productTitle },
                total = lowStock,
                onClick = onOpenLowStock,
                photos = preview.lowStock.take(pileSize).map { sku -> { AttentionPhoto(sku.imagePath, sku.swatchHex) } },
                pileWidth = pileWidth,
            )
        }
    }
    Column(
        modifier = Modifier.padding(top = CommeraSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Text(
            text = "Needs attention",
            color = colors.ink,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.asHeading(),
        )
        MerchantSection {
            if (rows.isEmpty()) {
                Text(
                    text = "All caught up. New orders and low stock will show here.",
                    color = colors.sub,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = CommeraSpacing.md),
                )
            }
            rows.forEach { it() }
        }
    }
}

@Composable
private fun AttentionPreviewRow(
    title: String,
    names: List<String>,
    total: Int,
    onClick: () -> Unit,
    photos: List<@Composable () -> Unit>,
    pileWidth: Dp,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = CommeraSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        AttentionPile(photos, Modifier.width(pileWidth))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = colors.ink, style = MaterialTheme.typography.titleMedium)
            if (names.isNotEmpty()) {
                Text(text = namesSummary(names, total), color = colors.sub, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_commera_chevron_right),
            contentDescription = null,
            tint = colors.sub,
            modifier = Modifier.size(15.dp),
        )
    }
}

private fun namesSummary(names: List<String>, total: Int): String {
    val shown = names.distinct().take(2)
    val more = total - shown.size
    return if (more > 0) "${shown.joinToString(", ")} and $more more" else shown.joinToString(" and ")
}

@Composable
private fun AttentionPile(photos: List<@Composable () -> Unit>, modifier: Modifier) {
    val colors = CommeraThemeTokens.colors
    Box(modifier = modifier.clearAndSetSemantics {}) {
        if (photos.isEmpty()) {
            Box(Modifier.size(52.dp).background(colors.light, RoundedCornerShape(CommeraRadii.control)))
        }
        photos.withIndex().reversed().forEach { (depth, photo) ->
            Box(
                Modifier
                    .offset(x = 13.dp * depth - 2.dp)
                    .scale(1f - 0.14f * depth)
                    .background(colors.paper, RoundedCornerShape(CommeraRadii.control + 2.dp))
                    .padding(2.dp),
            ) { photo() }
        }
    }
}

@Composable
private fun AttentionPhoto(path: String?, swatchHex: String?) {
    AuthenticatedProductImage(
        path = path,
        swatchHex = swatchHex,
        modifier = Modifier.size(52.dp),
        cornerRadius = CommeraRadii.control,
    )
}

@Composable
private fun AttentionOrderTile(order: OrderListItem, fill: Color) {
    if (order.imagePath != null) return AttentionPhoto(order.imagePath, null)
    Box(
        modifier = Modifier.size(52.dp).background(fill, RoundedCornerShape(CommeraRadii.control)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = order.customerName.split(' ').filter { it.isNotEmpty() }.let { listOfNotNull(it.firstOrNull(), it.drop(1).lastOrNull()) }
                .joinToString("") { it.take(1).uppercase() },
            color = CommeraThemeTokens.colors.ink,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = with(LocalDensity.current) { 17.dp.toSp() }),
        )
    }
}

@Composable
private fun TopProductsSection(
    payload: HomeMetricsPayload,
    onSelectProductsTab: () -> Unit,
    onSelectTopProduct: (String) -> Unit,
) {
    if (payload.topProducts.isEmpty()) return
    val colors = CommeraThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Top products",
                color = colors.ink,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier
                    .asHeading()
                    .weight(1f),
            )
            TextButton(onClick = onSelectProductsTab, contentPadding = PaddingValues(start = 12.dp)) {
                Text(
                    text = "View all",
                    color = colors.hot,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }

        MerchantSection {
            Column {
                payload.topProducts.forEachIndexed { index, product ->
                    if (index > 0) MerchantHairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(role = Role.Button) { onSelectTopProduct(product.title) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                    ) {
                        AuthenticatedProductImage(
                            path = product.imagePath,
                            swatchHex = product.swatchHex,
                            modifier = Modifier.size(48.dp),
                            cornerRadius = CommeraRadii.control,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.title,
                                color = colors.ink,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = product.optionLabel?.let { "$it · ${product.unitsSold} sold" }
                                ?: "${product.unitsSold} sold"
                            Text(
                                text = sub,
                                color = colors.sub,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = CurrencyFormatter.format(product.revenue, payload.currency, fractionDigits = 0),
                            color = colors.ink,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }
        }
    }
}
