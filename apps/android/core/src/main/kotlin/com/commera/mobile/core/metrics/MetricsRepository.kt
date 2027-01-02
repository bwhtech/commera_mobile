package com.commera.mobile.core.metrics

import com.commera.mobile.core.catalog.AdminInventoryResponse
import com.commera.mobile.core.catalog.DemoCatalogSeed
import com.commera.mobile.core.models.AdminHomeResponse
import com.commera.mobile.core.models.AdminOverviewResponse
import com.commera.mobile.core.models.AdminRevenueReport
import com.commera.mobile.core.models.AdminStorefrontReport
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
        } catch (offline: CommeraApiException.Offline) {
            throw offline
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
            runCatching { client.request<AdminRevenueReport>(CommeraAdminEndpoints.revenueReport(days = 30)) }.getOrNull()
        }
        val visitsTask = async {
            runCatching { client.request<AdminStorefrontReport>(CommeraAdminEndpoints.storefrontReport(days = 30)) }.getOrNull()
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
            visitsReport = visitsTask.await(),
            fallbackLowStock = lowInventory?.total,
        )
    }

    data class RevenueCurve(
        val sales: List<Double>,
        val orders: List<Double>,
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
            visitsReport: AdminStorefrontReport? = null,
            fallbackLowStock: Int? = null,
        ): HomeMetricsPayload {
            val revenue = overview.stat("revenue")?.value ?: 0.0
            val revenueDelta = overview.stat("revenue")?.delta
            val orders = overview.stat("orders")?.value ?: 0.0
            val ordersDelta = overview.stat("orders")?.delta
            val toShip = (overview.stat("to_fulfil")?.value ?: 0.0).roundToInt()
            val productsLive = overview.stat("products_live")?.value ?: 0.0
            val productsLiveDelta = overview.stat("products_live")?.delta
            val lowStockCount = if (overview.runningLowTotal > 0) overview.runningLowTotal else (fallbackLowStock ?: 0)

            val currency = overview.currency.ifEmpty { store.currencyCode }
            val curve = revenueReport?.let { makeRevenueCurve(it) }
            val salesSeries = curve?.sales.orEmpty()
            val ordersSeries = curve?.orders.orEmpty()

            val metrics = listOf(
                MetricSummary(
                    kind = MetricKind.TOTAL_SALES,
                    label = "Revenue",
                    value = revenue,
                    formattedValue = CurrencyFormatter.format(revenue, currency),
                    deltaPercent = revenueDelta,
                    series = salesSeries,
                    priorSeries = emptyList(),
                    days = revenueReport?.months.orEmpty().map { MetricDay(it.label, CurrencyFormatter.format(it.revenue, currency), it.revenue) },
                ),
                MetricSummary(
                    kind = MetricKind.ORDERS,
                    label = "Orders",
                    value = orders,
                    formattedValue = CurrencyFormatter.formatInteger(orders.roundToInt()),
                    deltaPercent = ordersDelta,
                    series = ordersSeries,
                    priorSeries = emptyList(),
                    days = revenueReport?.months.orEmpty().map { MetricDay(it.label, CurrencyFormatter.formatInteger(it.orders), it.orders.toDouble()) },
                ),
                makeVisits(visitsReport, revenueReport) ?: MetricSummary(
                    kind = MetricKind.SESSIONS,
                    label = "Products live",
                    value = productsLive,
                    formattedValue = CurrencyFormatter.formatInteger(productsLive.roundToInt()),
                    deltaPercent = productsLiveDelta,
                    series = emptyList(),
                    priorSeries = emptyList(),
                ),
            ).withAverageOrder(currency)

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
                    unpaidOrders = orderCounts?.count(OrderTabFilter.UNPAID) ?: 0,
                    lowStock = lowStockCount,
                ),
                topProducts = mappedTopProducts,
                salesToday = revenueReport?.months?.lastOrNull()?.revenue,
            )
        }

        fun makeRevenueCurve(report: AdminRevenueReport): RevenueCurve? {
            if (report.months.size < 2) return null

            val sales = if (report.hasRevenue) scaled(report.months.map { it.revenue }) else emptyList()
            val orders = if (report.hasRevenue) scaled(report.months.map { it.orders.toDouble() }) else emptyList()

            val labels = report.months.map { it.label }
            val last = labels.size - 1
            val axisLabels = listOf(0, last / 3, (last * 2) / 3, last).map { labels[it] }

            return RevenueCurve(sales, orders, axisLabels)
        }

        /** Null when the store has no visits recorded or its server can't send them per day. */
        private fun makeVisits(report: AdminStorefrontReport?, revenue: AdminRevenueReport?): MetricSummary? {
            if (report == null || report.stats.sessions.value <= 0 || report.days.map { it.label } != revenue?.months?.map { it.label }) return null
            val (value, previous) = report.stats.sessions
            return MetricSummary(
                kind = MetricKind.SESSIONS,
                label = "Visits",
                value = value,
                formattedValue = CurrencyFormatter.formatInteger(value.roundToInt()),
                deltaPercent = if (previous > 0) (value - previous) / previous * 100 else null,
                series = scaled(report.days.map { it.sessions.toDouble() }),
                priorSeries = emptyList(),
                days = report.days.map { MetricDay(it.label, CurrencyFormatter.formatInteger(it.sessions), it.sessions.toDouble()) },
            )
        }

        internal fun scaled(values: List<Double>): List<Double> {
            val peak = values.maxOrNull() ?: 0.0
            if (peak <= 0.0) return values.map { 8.0 }
            return values.map { v -> min(98.0, max(4.0, (v / peak) * 94.0 + 4.0)) }
        }
    }
}

class DemoMetricsRepository : MetricsRepository {
    override suspend fun fetchMetrics(store: StoreAccount, range: MetricsRange): HomeMetricsPayload {
        val isSecondaryStore = store.siteOrigin == StoreAccount.hearthAndKilnDemo.siteOrigin
        val scale = if (isSecondaryStore) 0.72 else 1.0
        val sales = 48260.0 * scale
        val orders = (312 * scale).roundToInt()
        val listings = DemoCatalogSeed.makeListings()
        val visits = 9860 * scale
        val lowStockCount = listings.sumOf { it.lowStockSizes.size }

        val firstDay = LocalDate.now().minusDays(29)
        val dayFormat = DateTimeFormatter.ofPattern("d MMM", Locale.US)

        fun makeDays(series: List<Double>, total: Double, format: (Double) -> String) = series.mapIndexed { index, value ->
            MetricDay(firstDay.plusDays(index.toLong()).format(dayFormat), format(total * value / series.sum()), total * value / series.sum())
        }

        val metrics = listOf(
            MetricSummary(
                kind = MetricKind.TOTAL_SALES,
                label = "Revenue",
                value = sales,
                formattedValue = CurrencyFormatter.format(sales, store.currencyCode),
                deltaPercent = 18.4,
                series = salesSeries,
                priorSeries = emptyList(),
                days = makeDays(salesSeries, sales) { CurrencyFormatter.format(it, store.currencyCode) },
            ),
            MetricSummary(
                kind = MetricKind.ORDERS,
                label = "Orders",
                value = orders.toDouble(),
                formattedValue = CurrencyFormatter.formatInteger(orders),
                deltaPercent = 12.0,
                series = ordersSeries,
                priorSeries = emptyList(),
                days = makeDays(ordersSeries, orders.toDouble()) { CurrencyFormatter.formatInteger(it.roundToInt()) },
            ),
            MetricSummary(
                kind = MetricKind.SESSIONS,
                label = "Visits",
                value = visits,
                formattedValue = CurrencyFormatter.formatInteger(visits.roundToInt()),
                deltaPercent = 9.1,
                series = visitsSeries,
                priorSeries = emptyList(),
                days = makeDays(visitsSeries, visits) { CurrencyFormatter.formatInteger(it.roundToInt()) },
            ),
        ).withAverageOrder(store.currencyCode)

        val topIds = if (isSecondaryStore) {
            listOf("SAV-TASK-LAMP-GRAPHITE" to 52, "SAV-WOOD-STOOL-GREY" to 41, "SAV-STONEWARE-CUPS-SAND" to 67)
        } else {
            listOf("SAV-STUDIO-CHAIR-BLACK" to 58, "SAV-DOME-PENDANT-BRASS" to 47, "SAV-ROUND-VASE-IVORY" to 96)
        }
        val topProducts = topIds.map { (id, units) ->
            val listing = listings.first { it.id == id }
            TopProductMetric(
                id = id,
                title = listing.title,
                optionLabel = listing.optionLabel,
                unitsSold = units,
                revenue = units * listing.price,
                swatchHex = listing.swatchHex,
                imagePath = listing.imagePath,
            )
        }

        return HomeMetricsPayload(
            storeName = store.storeName,
            currency = store.currencyCode,
            range = MetricsRange.LAST_30_DAYS,
            axisLabels = listOf(0L, 9L, 19L, 29L).map { firstDay.plusDays(it).format(dayFormat) },
            metrics = metrics,
            attention = AttentionCounts(ordersToShip = 6, unpaidOrders = 2, lowStock = lowStockCount),
            topProducts = topProducts,
            salesToday = sales * salesSeries.last() / salesSeries.sum(),
        )
    }

    private val salesSeries = listOf(
        22.0, 30.0, 27.0, 38.0, 46.0, 35.0, 29.0, 34.0, 42.0, 40.0, 51.0, 58.0, 45.0, 38.0, 44.0,
        52.0, 49.0, 61.0, 70.0, 57.0, 48.0, 55.0, 66.0, 63.0, 74.0, 86.0, 72.0, 65.0, 78.0, 94.0,
    )

    private val visitsSeries = listOf(
        41.0, 38.0, 44.0, 52.0, 49.0, 42.0, 45.0, 50.0, 58.0, 54.0, 47.0, 55.0, 61.0, 57.0, 50.0,
        53.0, 64.0, 68.0, 60.0, 56.0, 63.0, 71.0, 75.0, 66.0, 62.0, 73.0, 81.0, 77.0, 72.0, 88.0,
    )

    private val ordersSeries = listOf(
        28.0, 26.0, 33.0, 41.0, 39.0, 30.0, 34.0, 45.0, 43.0, 36.0, 48.0, 55.0, 50.0, 41.0, 47.0,
        58.0, 54.0, 49.0, 63.0, 67.0, 52.0, 59.0, 71.0, 64.0, 69.0, 80.0, 76.0, 68.0, 83.0, 90.0,
    )
}
