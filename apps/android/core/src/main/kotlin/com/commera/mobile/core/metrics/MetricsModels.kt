package com.commera.mobile.core.metrics

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MetricsRange(val wireValue: String, val displayLabel: String) {
    @SerialName("today")
    TODAY("today", "Today"),

    @SerialName("yesterday")
    YESTERDAY("yesterday", "Yesterday"),

    @SerialName("7d")
    LAST_7_DAYS("7d", "Last 7 days"),

    @SerialName("30d")
    LAST_30_DAYS("30d", "Last 30 days"),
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
}
