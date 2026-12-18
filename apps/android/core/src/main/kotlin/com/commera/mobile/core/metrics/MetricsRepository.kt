package com.commera.mobile.core.metrics

import com.commera.mobile.core.catalog.AdminInventoryResponse
import com.commera.mobile.core.models.AdminHomeResponse
import com.commera.mobile.core.models.AdminOverviewResponse
import com.commera.mobile.core.models.AdminRevenueReport
import com.commera.mobile.core.models.AdminTopProductsResponse
import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.networking.CommeraApiClientProtocol
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.networking.CommeraEndpoint
import com.commera.mobile.core.networking.request
import com.commera.mobile.core.orders.OrderListPage
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.support.CurrencyFormatter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

interface MetricsRepository {
    suspend fun fetchMetrics(store: StoreAccount, range: MetricsRange): HomeMetricsPayload
}

/**
 * Live metrics repository backed by a real Commera Frappe site.
 * Prefers `mobile.get_metrics` when available and falls back to existing
 * `home.get_home`, `orders.get_overview`, `catalog.get_top_products`, `orders.get_orders`,
 * `analytics.get_revenue_report`, and low-stock count from `inventory.get_inventory` if omitted.
 */
class LiveMetricsRepository(
    private val clientFactory: (StoreAccount) -> CommeraApiClientProtocol,
) : MetricsRepository {

    override suspend fun fetchMetrics(store: StoreAccount, range: MetricsRange): HomeMetricsPayload {
        val client = clientFactory(store)
        try {
            return client.request<HomeMetricsPayload>(CommeraAdminEndpoints.mobileMetrics(range))
        } catch (unauthorized: CommeraApiException.Unauthorized) {
            throw unauthorized
        } catch (_: Exception) {
            return fetchFallbackPayload(client, store, range)
        }
    }

    private suspend fun fetchFallbackPayload(
        client: CommeraApiClientProtocol,
        store: StoreAccount,
        range: MetricsRange,
    ): HomeMetricsPayload = coroutineScope {
        val homeTask = async { runCatching { client.request<AdminHomeResponse>(CommeraEndpoint.getHome) }.getOrNull() }
        val overviewTask = async { client.request<AdminOverviewResponse>(CommeraEndpoint.getOverview) }
        val topProductsTask = async {
            runCatching { client.request<AdminTopProductsResponse>(CommeraEndpoint.getTopProducts) }.getOrNull()
        }
        val orderCountsTask = async {
            runCatching { client.request<OrderListPage>(CommeraAdminEndpoints.orders(pageLength = 1)) }.getOrNull()
        }
        val revenueTask = async {
            runCatching { client.request<AdminRevenueReport>(CommeraAdminEndpoints.revenueReport(months = 12)) }.getOrNull()
        }
        val lowInventoryTask = async {
            runCatching {
                client.request<AdminInventoryResponse>(
                    CommeraAdminEndpoints.inventory(availability = "low", pageLength = 1, includeImages = false),
                )
            }.getOrNull()
        }

        val home = homeTask.await()
        val overview = overviewTask.await()
        val topProducts = topProductsTask.await()
        val orderCounts = orderCountsTask.await()
        val revenueReport = revenueTask.await()
        val lowInventory = lowInventoryTask.await()

        composePayload(
            store = store,
            resolvedStoreName = home?.storeName,
            range = range,
            overview = overview,
            topProducts = topProducts,
            orderCounts = orderCounts,
            revenueReport = revenueReport,
            fallbackLowStock = lowInventory?.total,
        )
    }

    data class RevenueCurve(
        val sales: List<Double>,
        val salesPrior: List<Double>,
        val orders: List<Double>,
        val ordersPrior: List<Double>,
        val axisLabels: List<String>,
    )

    companion object {
        fun composePayload(
            store: StoreAccount,
            resolvedStoreName: String? = null,
            range: MetricsRange,
            overview: AdminOverviewResponse,
            topProducts: AdminTopProductsResponse?,
            orderCounts: OrderListPage? = null,
            revenueReport: AdminRevenueReport? = null,
            fallbackLowStock: Int? = null,
        ): HomeMetricsPayload {
            val revenue = overview.stat("revenue")?.value ?: 0.0
            val revenueDelta = overview.stat("revenue")?.delta ?: 0.0
            val orders = overview.stat("orders")?.value ?: 0.0
            val ordersDelta = overview.stat("orders")?.delta ?: 0.0
            val toShip = (overview.stat("to_fulfil")?.value ?: 0.0).roundToInt()
            val productsLive = overview.stat("products_live")?.value ?: 0.0
            val productsLiveDelta = overview.stat("products_live")?.delta ?: 0.0
            val lowStockCount = if (overview.runningLowTotal > 0) overview.runningLowTotal else (fallbackLowStock ?: 0)

            val currency = overview.currency.ifEmpty { store.currencyCode }
            val flatSeries = List(12) { if (revenue > 0.0) 55.0 else 8.0 }
            val priorSeries = List(12) { if (revenue > 0.0) 42.0 else 8.0 }
            val curve = revenueReport?.let { makeRevenueCurve(it) }
            val salesSeries = curve?.sales ?: flatSeries
            val salesPriorSeries = curve?.salesPrior ?: priorSeries
            val ordersSeries = curve?.orders ?: flatSeries
            val ordersPriorSeries = curve?.ordersPrior ?: priorSeries

            val metrics = listOf(
                MetricSummary(
                    kind = MetricKind.TOTAL_SALES,
                    label = "Revenue (${overview.windowDays}d)",
                    value = revenue,
                    formattedValue = CurrencyFormatter.format(revenue, currency),
                    deltaPercent = revenueDelta,
                    series = salesSeries,
                    priorSeries = salesPriorSeries,
                ),
                MetricSummary(
                    kind = MetricKind.ORDERS,
                    label = "Orders",
                    value = orders,
                    formattedValue = CurrencyFormatter.formatInteger(orders.roundToInt()),
                    deltaPercent = ordersDelta,
                    series = ordersSeries,
                    priorSeries = ordersPriorSeries,
                ),
                MetricSummary(
                    kind = MetricKind.SESSIONS,
                    label = "Products live",
                    value = productsLive,
                    formattedValue = CurrencyFormatter.formatInteger(productsLive.roundToInt()),
                    deltaPercent = productsLiveDelta,
                    series = flatSeries,
                    priorSeries = priorSeries,
                ),
                MetricSummary(
                    kind = MetricKind.CONVERSION,
                    label = "Low stock",
                    value = lowStockCount.toDouble(),
                    formattedValue = CurrencyFormatter.formatInteger(lowStockCount),
                    deltaPercent = 0.0,
                    series = flatSeries,
                    priorSeries = priorSeries,
                ),
            )

            val mappedTopProducts = (topProducts?.products ?: emptyList()).take(5).map { item ->
                TopProductMetric(
                    id = item.name,
                    title = item.title,
                    optionLabel = item.stock?.let { "${it.roundToInt()} in stock" },
                    unitsSold = item.units,
                    revenue = item.revenue,
                    swatchHex = "#ef6c13",
                    imagePath = item.image,
                )
            }

            val displayStoreName = resolvedStoreName?.takeIf { it.isNotEmpty() } ?: store.storeName

            return HomeMetricsPayload(
                storeName = displayStoreName,
                currency = currency,
                range = range,
                axisLabels = curve?.axisLabels ?: listOf("Start", "", "", "Today"),
                metrics = metrics,
                attention = AttentionCounts(
                    ordersToShip = orderCounts?.count(OrderTabFilter.TO_SHIP) ?: toShip,
                    unpaidOrders = orderCounts?.count(OrderTabFilter.UNPAID) ?: overview.needsAttentionTotal,
                    lowStock = lowStockCount,
                ),
                topProducts = mappedTopProducts,
            )
        }

        fun makeRevenueCurve(report: AdminRevenueReport): RevenueCurve? {
            if (!report.hasRevenue || report.months.size < 2) return null

            val revenues = report.months.map { it.revenue }
            val orderCounts = report.months.map { it.orders.toDouble() }
            val revenueRatio = if (report.revenueTotal > 0.0) report.revenuePrevious / report.revenueTotal else 0.0
            val ordersRatio = if (report.ordersTotal > 0.0) report.ordersPrevious / report.ordersTotal else 0.0

            val (sales, salesPrior) = scaledPair(revenues, revenues.map { it * revenueRatio })
            val (orders, ordersPrior) = scaledPair(orderCounts, orderCounts.map { it * ordersRatio })

            val labels = report.months.map { it.label }
            val last = labels.size - 1
            val axisLabels = listOf(0, last / 3, (last * 2) / 3, last).map { labels[it] }

            return RevenueCurve(sales, salesPrior, orders, ordersPrior, axisLabels)
        }

        private fun scaledPair(current: List<Double>, prior: List<Double>): Pair<List<Double>, List<Double>> {
            val peak = max(current.maxOrNull() ?: 0.0, prior.maxOrNull() ?: 0.0)
            if (peak <= 0.0) {
                return current.map { 8.0 } to prior.map { 8.0 }
            }
            val scale: (Double) -> Double = { v -> min(98.0, max(4.0, (v / peak) * 94.0 + 4.0)) }
            return current.map(scale) to prior.map(scale)
        }
    }
}

class DemoMetricsRepository : MetricsRepository {
    override suspend fun fetchMetrics(store: StoreAccount, range: MetricsRange): HomeMetricsPayload {
        val isSecondaryStore = store.siteOrigin == StoreAccount.hearthAndKilnDemo.siteOrigin
        val scale = if (isSecondaryStore) 0.72 else 1.0

        val axisLabels = when (range) {
            MetricsRange.TODAY -> listOf("12 AM", "3 AM", "6 AM", "9 AM")
            MetricsRange.YESTERDAY -> listOf("12 AM", "8 AM", "4 PM", "11 PM")
            MetricsRange.LAST_7_DAYS -> listOf("Dec 8", "Dec 10", "Dec 12", "Dec 14")
            MetricsRange.LAST_30_DAYS -> listOf("Nov 15", "Nov 25", "Dec 5", "Dec 14")
        }

        data class RangeValues(
            val sales: Double,
            val salesDelta: Double,
            val orders: Int,
            val ordersDelta: Double,
            val sessions: Int,
            val sessionsDelta: Double,
            val conversion: Double,
            val conversionDelta: Double,
        )

        val v = when (range) {
            MetricsRange.TODAY -> RangeValues(4286.50 * scale, 18.6, (38 * scale).roundToInt(), 12.0, (1248 * scale).roundToInt(), 8.4, 3.05, 3.2)
            MetricsRange.YESTERDAY -> RangeValues(5621.00 * scale, 6.5, (52 * scale).roundToInt(), 4.0, (1721 * scale).roundToInt(), 8.0, 3.02, -3.7)
            MetricsRange.LAST_7_DAYS -> RangeValues(32856.00 * scale, 12.4, (302 * scale).roundToInt(), 8.0, (10413 * scale).roundToInt(), 11.0, 2.90, -2.7)
            MetricsRange.LAST_30_DAYS -> RangeValues(128420.00 * scale, 23.8, (1142 * scale).roundToInt(), 16.0, (36405 * scale).roundToInt(), 12.0, 3.14, 3.6)
        }

        val rangeSeed = MetricsRange.entries.indexOf(range) * 4.0 + (if (isSecondaryStore) 3.0 else 0.0)

        val metrics = listOf(
            MetricSummary(
                kind = MetricKind.TOTAL_SALES,
                label = "Total sales",
                value = v.sales,
                formattedValue = CurrencyFormatter.format(v.sales, store.currencyCode),
                deltaPercent = v.salesDelta,
                series = makeSeries(rangeSeed, prior = false),
                priorSeries = makeSeries(rangeSeed, prior = true),
            ),
            MetricSummary(
                kind = MetricKind.ORDERS,
                label = "Orders",
                value = v.orders.toDouble(),
                formattedValue = CurrencyFormatter.formatInteger(v.orders),
                deltaPercent = v.ordersDelta,
                series = makeSeries(rangeSeed + 1.0, prior = false),
                priorSeries = makeSeries(rangeSeed + 1.0, prior = true),
            ),
            MetricSummary(
                kind = MetricKind.SESSIONS,
                label = "Sessions",
                value = v.sessions.toDouble(),
                formattedValue = CurrencyFormatter.formatInteger(v.sessions),
                deltaPercent = v.sessionsDelta,
                series = makeSeries(rangeSeed + 2.0, prior = false),
                priorSeries = makeSeries(rangeSeed + 2.0, prior = true),
            ),
            MetricSummary(
                kind = MetricKind.CONVERSION,
                label = "Conversion",
                value = v.conversion,
                formattedValue = CurrencyFormatter.formatPercent(v.conversion),
                deltaPercent = v.conversionDelta,
                series = makeSeries(rangeSeed + 3.0, prior = false),
                priorSeries = makeSeries(rangeSeed + 3.0, prior = true),
            ),
        )

        val attention = if (isSecondaryStore) {
            AttentionCounts(ordersToShip = 3, unpaidOrders = 1, lowStock = 4)
        } else {
            AttentionCounts(ordersToShip = 6, unpaidOrders = 2, lowStock = 5)
        }

        val units = when (range) {
            MetricsRange.TODAY -> listOf(12, 9, 8)
            MetricsRange.YESTERDAY -> listOf(18, 11, 7)
            MetricsRange.LAST_7_DAYS -> listOf(64, 48, 35)
            MetricsRange.LAST_30_DAYS -> listOf(201, 188, 121)
        }

        val topProducts = if (isSecondaryStore) {
            listOf(
                TopProductMetric("SAV-GRATIN-SAFFRON", "Gratin Pan", "Saffron", units[0], units[0] * 56.0, "#e0a52a"),
                TopProductMetric("SAV-COLANDER-STD", "Colander", "22 cm", units[1], units[1] * 46.0, "#696a70"),
                TopProductMetric("SAV-BUTTER-DISH", "Butter Dish", null, units[2], units[2] * 34.0, "#e8e0cc"),
            )
        } else {
            listOf(
                TopProductMetric("SAV-DUTCH-OVEN-TOMATO", "Dutch Oven", "Tomato", units[0], units[0] * 128.0, "#c94a32"),
                TopProductMetric("SAV-COFFEE-POT-SAND", "Coffee Pot", "Sand", units[1], units[1] * 68.0, "#d4c1a3"),
                TopProductMetric("SAV-ENAMEL-CUP-JADE", "Enamel Cup", "Jade", units[2], units[2] * 24.0, "#4f8a74"),
            )
        }

        return HomeMetricsPayload(
            storeName = store.storeName,
            currency = store.currencyCode,
            range = range,
            axisLabels = axisLabels,
            metrics = metrics,
            attention = attention,
            topProducts = topProducts,
        )
    }

    private fun makeSeries(seed: Double, prior: Boolean): List<Double> {
        val base = if (prior) {
            listOf(9.0, 15.0, 12.0, 17.0, 14.0, 31.0, 34.0, 32.0, 28.0, 34.0, 52.0, 48.0, 54.0, 46.0, 47.0, 63.0, 59.0, 61.0, 72.0, 64.0, 69.0)
        } else {
            listOf(7.0, 10.0, 9.0, 24.0, 30.0, 26.0, 22.0, 32.0, 48.0, 49.0, 44.0, 55.0, 72.0, 70.0, 62.0, 69.0, 83.0, 81.0, 75.0, 92.0, 98.0)
        }
        val effectiveSeed = seed + (if (prior) 9.0 else 0.0)
        return base.mapIndexed { index, value ->
            val offset = if (effectiveSeed == 0.0) 0.0 else sin(effectiveSeed * 1.6 * index) * 10.0
            min(99.0, max(3.0, value + offset))
        }
    }
}
