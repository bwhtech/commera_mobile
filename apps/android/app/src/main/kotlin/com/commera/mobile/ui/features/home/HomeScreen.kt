package com.commera.mobile.ui.features.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.metrics.HomeMetricsPayload
import com.commera.mobile.core.metrics.MetricKind
import com.commera.mobile.core.metrics.MetricSummary
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AttentionRow
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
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

    val payload = session.homeMetrics
    val activeMetric = payload?.metric(session.selectedMetricKind) ?: payload?.metrics?.firstOrNull()

    PullToRefreshBox(
        isRefreshing = session.isLoadingMetrics && payload != null,
        onRefresh = { scope.launch { session.loadMetrics() } },
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = CommeraSpacing.lg)
                .padding(top = CommeraSpacing.sm, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            HomeHeader(
                storeName = session.activeStore?.storeName ?: "Commera",
                hasUnreadNotifications = hasUnreadNotifications,
                onOpenStoreSwitcher = onOpenStoreSwitcher,
                onOpenNotifications = onOpenNotifications,
            )

            when {
                payload != null && activeMetric != null -> {
                    SalesCard(
                        payload = payload,
                        activeMetric = activeMetric,
                        onSelectMetric = { kind -> session.selectedMetricKind = kind },
                    )
                    AttentionSection(
                        payload = payload,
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
                    HomeErrorCard(
                        message = session.metricsErrorMessage.orEmpty(),
                        onRetry = { scope.launch { session.loadMetrics() } },
                        onSwitchStore = onOpenStoreSwitcher,
                    )
                }
                else -> {
                    CommeraLoadingView(title = "Loading store", modifier = Modifier.padding(top = 40.dp))
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    storeName: String,
    hasUnreadNotifications: Boolean,
    onOpenStoreSwitcher: () -> Unit,
    onOpenNotifications: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenStoreSwitcher)
                    .padding(end = 8.dp)
                    .testTag("homeStoreSwitcherButton"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                CommeraMark(size = 32.dp)
                Text(
                    text = storeName,
                    color = colors.ink,
                    style = MaterialTheme.typography.headlineMedium,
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
            contentDescription = "Notifications",
            iconRes = R.drawable.ic_commera_bell,
            showsDot = hasUnreadNotifications,
            isOnGroupedBackground = true,
            onClick = onOpenNotifications,
            modifier = Modifier.testTag("homeNotificationsButton"),
        )
    }
}

@Composable
private fun SalesCard(
    payload: HomeMetricsPayload,
    activeMetric: MetricSummary,
    onSelectMetric: (MetricKind) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val secondaryMetrics = payload.metrics.filter { it.kind != activeMetric.kind && it.label != "Low stock" }

    MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = 14.dp)) {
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
                if (activeMetric.series.isNotEmpty()) {
                    Text(
                        text = payload.range.displayLabel,
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                BasicText(
                    text = activeMetric.formattedValue,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.displaySmall.copy(color = colors.ink, fontFeatureSettings = "tnum"),
                    autoSize = TextAutoSize.StepBased(18.sp, MaterialTheme.typography.displaySmall.fontSize),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TrendBadge(activeMetric.deltaPercent)
            }

            if (activeMetric.series.isNotEmpty()) {
                SalesMetricChart(metric = activeMetric, axisLabels = payload.axisLabels)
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
                                .padding(horizontal = 6.dp),
                            thickness = 0.8.dp,
                            color = colors.line,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(enabled = metric.series.isNotEmpty()) { onSelectMetric(metric.kind) },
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
                            style = MaterialTheme.typography.headlineMedium.copy(color = colors.ink, fontFeatureSettings = "tnum"),
                            autoSize = TextAutoSize.StepBased(14.sp, MaterialTheme.typography.headlineMedium.fontSize),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TrendBadge(deltaPercent = metric.deltaPercent)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendBadge(deltaPercent: Double) {
    val rounded = String.format(Locale.US, "%.1f", deltaPercent).removeSuffix(".0")
    when {
        abs(deltaPercent) < 0.05 -> StatusPill("0%", StatusPillTone.GRAY, showsDot = false)
        deltaPercent > 0 -> StatusPill("+$rounded%", StatusPillTone.GREEN, showsDot = false)
        else -> StatusPill("$rounded%", StatusPillTone.RED, showsDot = false)
    }
}

@Composable
private fun AttentionSection(
    payload: HomeMetricsPayload,
    onOpenOrders: (OrderTabFilter) -> Unit,
    onOpenLowStock: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = Modifier.padding(top = CommeraSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Text(
            text = "Needs attention",
            color = colors.ink,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
        )
        MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
            Column {
                AttentionRow(
                    title = "Orders to ship",
                    iconRes = R.drawable.ic_commera_truck,
                    iconColor = colors.brand,
                    badgeFill = colors.tint,
                    trailingValue = payload.attention.ordersToShip.toString(),
                    onClick = { onOpenOrders(OrderTabFilter.TO_SHIP) },
                )
                MerchantHairlineDivider()
                AttentionRow(
                    title = "Unpaid orders",
                    iconRes = R.drawable.ic_commera_credit_card,
                    iconColor = colors.cool,
                    badgeFill = colors.ice,
                    trailingValue = payload.attention.unpaidOrders.toString(),
                    onClick = { onOpenOrders(OrderTabFilter.UNPAID) },
                )
                MerchantHairlineDivider()
                AttentionRow(
                    title = "Low stock",
                    iconRes = R.drawable.ic_commera_package,
                    iconColor = colors.warn,
                    badgeFill = colors.yellow,
                    trailingValue = payload.attention.lowStock.toString(),
                    onClick = onOpenLowStock,
                )
            }
        }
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
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = CommeraSpacing.xs),
            )
            TextButton(onClick = onSelectProductsTab) {
                Text(
                    text = "View all",
                    color = colors.hot,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }

        MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
            Column {
                payload.topProducts.forEachIndexed { index, product ->
                    if (index > 0) MerchantHairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable { onSelectTopProduct(product.title) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                    ) {
                        AuthenticatedProductImage(
                            path = product.imagePath,
                            swatchHex = product.swatchHex,
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 12.dp,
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

@Composable
private fun HomeErrorCard(
    message: String,
    onRetry: () -> Unit,
    onSwitchStore: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    MerchantCard(modifier = Modifier.padding(top = 24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            Text(
                text = "Unable to reach store",
                color = colors.bad,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = message,
                color = colors.sub,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.paper),
                ) {
                    Text("Retry")
                }
                OutlinedButton(onClick = onSwitchStore) {
                    Text("Switch store", color = colors.ink)
                }
            }
        }
    }
}
