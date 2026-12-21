package com.commera.mobile.ui.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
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
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    var isShowingPeriodSheet by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.lg)
                .padding(top = CommeraSpacing.sm, bottom = 104.dp),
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
                        selectedRangeLabel = session.selectedRange.displayLabel,
                        onOpenPeriodPicker = { isShowingPeriodSheet = true },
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

    if (isShowingPeriodSheet) {
        SalesPeriodSheet(
            selectedRange = session.selectedRange,
            onSelect = { range -> scope.launch { session.selectRange(range) } },
            onDismiss = { isShowingPeriodSheet = false },
        )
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
                    .clip(CircleShape)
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
    selectedRangeLabel: String,
    onOpenPeriodPicker: () -> Unit,
    onSelectMetric: (com.commera.mobile.core.metrics.MetricKind) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val secondaryMetrics = payload.metrics.filter { it.kind != activeMetric.kind }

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
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.light)
                        .clickable(onClick = onOpenPeriodPicker)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("salesPeriodButton"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = selectedRangeLabel,
                        color = colors.ink,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_chevron_down),
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                Text(
                    text = activeMetric.formattedValue,
                    color = colors.ink,
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TrendBadge(deltaPercent = activeMetric.deltaPercent, modifier = Modifier.padding(bottom = 5.dp))
            }

            SalesMetricChart(metric = activeMetric, axisLabels = payload.axisLabels)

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
                                .padding(horizontal = CommeraSpacing.md),
                            thickness = 0.8.dp,
                            color = colors.line,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable { onSelectMetric(metric.kind) },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = metric.label,
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = metric.formattedValue,
                            color = colors.ink,
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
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
fun TrendBadge(
    deltaPercent: Double,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    val positive = deltaPercent >= 0.0
    val arrow = if (positive) "↗" else "↘"
    val formatted = if (abs(deltaPercent - deltaPercent.toInt()) < 0.05) {
        "${abs(deltaPercent.toInt())}%"
    } else {
        String.format(Locale.US, "%.1f%%", abs(deltaPercent))
    }
    Text(
        text = "$arrow $formatted",
        color = if (positive) colors.good else colors.bad,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum",
        ),
        maxLines = 1,
        modifier = modifier,
    )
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
) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = Modifier.padding(top = CommeraSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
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
                    color = colors.brand,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }

        if (payload.topProducts.isNotEmpty()) {
            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                Column {
                    payload.topProducts.forEachIndexed { index, product ->
                        if (index > 0) MerchantHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable(onClick = onSelectProductsTab)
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
