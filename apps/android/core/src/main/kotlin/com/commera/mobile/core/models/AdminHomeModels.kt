package com.commera.mobile.core.models

import com.commera.mobile.core.support.lossyBool
import com.commera.mobile.core.support.lossyDouble
import com.commera.mobile.core.support.lossyInt
import com.commera.mobile.core.support.lossyNonEmptyString
import com.commera.mobile.core.support.lossyString
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

@Serializable(with = AdminHomeResponseSerializer::class)
data class AdminHomeResponse(
    val published: Boolean = false,
    val canPublish: Boolean = false,
    val storeName: String = "",
    val storeCategory: String? = null,
    val country: String? = null,
    val primaryColor: String? = null,
    val theme: String? = null,
    val codEnabled: Boolean = false,
)

object AdminHomeResponseSerializer : KSerializer<AdminHomeResponse> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminHomeResponse")

    override fun deserialize(decoder: Decoder): AdminHomeResponse {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        return AdminHomeResponse(
            published = obj.lossyBool("published"),
            canPublish = obj.lossyBool("can_publish"),
            storeName = obj.lossyNonEmptyString("store_name") ?: "",
            storeCategory = obj.lossyNonEmptyString("store_category"),
            country = obj.lossyNonEmptyString("country"),
            primaryColor = obj.lossyNonEmptyString("primary_color"),
            theme = obj.lossyNonEmptyString("theme"),
            codEnabled = obj.lossyBool("cod_enabled"),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminHomeResponse) {
        error("Serialization not needed")
    }
}

@Serializable
data class AdminOverviewStat(
    val key: String,
    val label: String,
    val value: Double,
    val format: String = "number",
    val delta: Double? = null,
    val note: String? = null,
)

@Serializable
data class AdminOverviewResponse(
    val currency: String = "USD",
    @SerialName("window_days") val windowDays: Int = 30,
    val stats: List<AdminOverviewStat> = emptyList(),
    @SerialName("running_low_total") val runningLowTotal: Int = 0,
    @SerialName("needs_attention_total") val needsAttentionTotal: Int = 0,
) {
    fun stat(forKey: String): AdminOverviewStat? = stats.firstOrNull { it.key == forKey }
}

@Serializable(with = AdminRevenueMonthSerializer::class)
data class AdminRevenueMonth(
    val month: String,
    val label: String,
    val revenue: Double,
    val orders: Int,
)

object AdminRevenueMonthSerializer : KSerializer<AdminRevenueMonth> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminRevenueMonth")

    override fun deserialize(decoder: Decoder): AdminRevenueMonth {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val month = obj.lossyString("month") ?: ""
        return AdminRevenueMonth(
            month = month,
            label = obj.lossyNonEmptyString("label") ?: month,
            revenue = obj.lossyDouble("revenue", 0.0),
            orders = obj.lossyInt("orders", 0),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminRevenueMonth) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminRevenueReportSerializer::class)
data class AdminRevenueReport(
    val currency: String? = null,
    val months: List<AdminRevenueMonth> = emptyList(),
    val revenueTotal: Double = 0.0,
    val revenuePrevious: Double = 0.0,
    val ordersTotal: Double = 0.0,
    val ordersPrevious: Double = 0.0,
) {
    val hasRevenue: Boolean get() = months.any { it.revenue > 0.0 }
}

object AdminRevenueReportSerializer : KSerializer<AdminRevenueReport> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminRevenueReport")

    override fun deserialize(decoder: Decoder): AdminRevenueReport {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val monthsArray = obj["months"] as? JsonArray ?: JsonArray(emptyList())
        val months = monthsArray.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(AdminRevenueMonthSerializer, elem) }.getOrNull()
        }
        val stats = obj["stats"] as? JsonObject
        val revObj = stats?.get("revenue") as? JsonObject
        val ordObj = stats?.get("orders") as? JsonObject

        return AdminRevenueReport(
            currency = obj.lossyNonEmptyString("currency"),
            months = months,
            revenueTotal = revObj?.lossyDouble("value") ?: months.sumOf { it.revenue },
            revenuePrevious = revObj?.lossyDouble("previous") ?: 0.0,
            ordersTotal = ordObj?.lossyDouble("value") ?: months.sumOf { it.orders }.toDouble(),
            ordersPrevious = ordObj?.lossyDouble("previous") ?: 0.0,
        )
    }

    override fun serialize(encoder: Encoder, value: AdminRevenueReport) {
        error("Serialization not needed")
    }
}

@Serializable
data class AdminTopProductItem(
    val name: String,
    val title: String,
    val image: String? = null,
    val units: Int = 0,
    val revenue: Double = 0.0,
    val stock: Double? = null,
)

@Serializable
data class AdminTopProductsResponse(
    val products: List<AdminTopProductItem> = emptyList(),
    val currency: String = "USD",
)

@Serializable
data class AdminStorefrontReport(
    @SerialName("sessions_by_month") val days: List<Day>,
    val stats: Stats,
) {
    @Serializable
    data class Day(val label: String, val sessions: Int)

    @Serializable
    data class Stats(val sessions: Change)

    @Serializable
    data class Change(val value: Double, val previous: Double)
}
