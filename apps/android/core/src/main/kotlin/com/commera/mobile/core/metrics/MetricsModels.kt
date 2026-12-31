package com.commera.mobile.core.metrics

import com.commera.mobile.core.support.CurrencyFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class MetricsRange(val wireValue: String, val displayLabel: String) {
    @SerialName("today")
    TODAY("today", "Today"),

    @SerialName("yesterday")
    YESTERDAY("yesterday", "Yesterday"),

    @SerialName("7d")
    LAST_7_DAYS("7d", "Last 7 days"),

    @SerialName("30d")
    LAST_30_DAYS("30d", "Last 30 days");

    companion object {
        val homeChoices = listOf(TODAY, LAST_7_DAYS, LAST_30_DAYS)
    }
}

@Serializable
enum class MetricKind(val wireValue: String) {
    @SerialName("total_sales")
    TOTAL_SALES("total_sales"),

    @SerialName("orders")
    ORDERS("orders"),

    @SerialName("sessions")
    SESSIONS("sessions"),

    @SerialName("conversion")
    CONVERSION("conversion"),
}

@Serializable
data class MetricDay(
    val label: String,
    @SerialName("formatted_value") val formattedValue: String,
    val value: Double? = null,
)

@Serializable
data class MetricSummary(
    val kind: MetricKind,
    val label: String,
    val value: Double,
    @SerialName("formatted_value") val formattedValue: String,
    @SerialName("delta_percent") val deltaPercent: Double,
    val series: List<Double>,
    @SerialName("prior_series") val priorSeries: List<Double>,
    val days: List<MetricDay> = emptyList(),
) {
    val isPositiveDelta: Boolean get() = deltaPercent >= 0.0

    internal fun showing(lastDays: Int, currency: String): MetricSummary {
        if (days.isEmpty()) return this
        val values = days.map { it.value ?: 0.0 }
        val current = values.takeLast(lastDays).sum()
        val previous = values.dropLast(lastDays).takeLast(lastDays).sum()
        return copy(
            value = current,
            formattedValue = if (kind == MetricKind.TOTAL_SALES) CurrencyFormatter.format(current, currency) else CurrencyFormatter.formatInteger(current.roundToInt()),
            deltaPercent = if (previous > 0) (current - previous) / previous * 100 else 0.0,
            series = if (series.isEmpty()) series else LiveMetricsRepository.scaled(values.takeLast(7)),
            days = days.takeLast(7),
        )
    }
}

/** Adds revenue per order after Orders, with its change worked out from the other two changes. */
internal fun List<MetricSummary>.withAverageOrder(currency: String): List<MetricSummary> {
    val sales = first { it.kind == MetricKind.TOTAL_SALES }
    val orders = first { it.kind == MetricKind.ORDERS }
    val average = if (orders.value > 0) sales.value / orders.value else 0.0
    val days = sales.days.zip(orders.days) { sale, order ->
        val value = if ((order.value ?: 0.0) > 0) (sale.value ?: 0.0) / order.value!! else 0.0
        MetricDay(sale.label, if (value > 0) CurrencyFormatter.format(value, currency) else "No orders", value)
    }
    val metric = MetricSummary(
        kind = MetricKind.CONVERSION,
        label = "Average order",
        value = average,
        formattedValue = CurrencyFormatter.format(average, currency),
        deltaPercent = if (average > 0 && orders.deltaPercent > -100) ((100 + sales.deltaPercent) / (100 + orders.deltaPercent) - 1) * 100 else 0.0,
        series = if (sales.series.isEmpty()) emptyList() else LiveMetricsRepository.scaled(days.map { it.value ?: 0.0 }),
        priorSeries = emptyList(),
        days = days,
    )
    return flatMap { if (it.kind == MetricKind.ORDERS) listOf(it, metric) else listOf(it) }
}

@Serializable
data class AttentionCounts(
    @SerialName("orders_to_ship") val ordersToShip: Int,
    @SerialName("unpaid_orders") val unpaidOrders: Int,
    @SerialName("low_stock") val lowStock: Int,
)

@Serializable
data class TopProductMetric(
    val id: String,
    val title: String,
    @SerialName("option_label") val optionLabel: String? = null,
    @SerialName("units_sold") val unitsSold: Int,
    val revenue: Double,
    @SerialName("swatch_hex") val swatchHex: String? = null,
    @SerialName("image_path") val imagePath: String? = null,
)

@Serializable
data class HomeMetricsPayload(
    @SerialName("store_name") val storeName: String,
    val currency: String,
    val range: MetricsRange,
    @SerialName("axis_labels") val axisLabels: List<String>,
    val metrics: List<MetricSummary>,
    val attention: AttentionCounts,
    @SerialName("top_products") val topProducts: List<TopProductMetric>,
    @SerialName("sales_today") val salesToday: Double? = null,
) {
    fun metric(forKind: MetricKind): MetricSummary? = metrics.firstOrNull { it.kind == forKind }

    /** The same store figures for a shorter range, worked out from the daily values already loaded. */
    fun showing(range: MetricsRange): HomeMetricsPayload {
        val days = metric(MetricKind.TOTAL_SALES)?.days.orEmpty()
        if (range == MetricsRange.LAST_30_DAYS || days.size < 14 || days.any { it.value == null }) return this
        val count = if (range == MetricsRange.TODAY) 1 else 7
        return copy(
            range = range,
            axisLabels = days.takeLast(7).filterIndexed { index, _ -> index % 2 == 0 }.map { it.label },
            metrics = metrics.filter { it.kind != MetricKind.CONVERSION }.map { it.showing(count, currency) }.withAverageOrder(currency),
        )
    }
}
