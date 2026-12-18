package com.commera.mobile.core.models

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.Locale

@Serializable
data class StorePreview(
    val url: String? = null,
    val image: String? = null,
    @SerialName("image_dark") val imageDark: String? = null,
)

@Serializable
data class HomeTask(
    val id: String,
    val title: String,
    val completed: Boolean,
    val count: Int? = null,
)

@Serializable
data class StoreHomeSummary(
    val published: Boolean,
    @SerialName("can_publish") val canPublish: Boolean,
    @SerialName("store_name") val storeName: String,
    @SerialName("store_category") val storeCategory: String? = null,
    val country: String? = null,
    @SerialName("primary_color") val primaryColor: String? = null,
    val theme: String? = null,
    @SerialName("cod_enabled") val codEnabled: Boolean,
    val preview: StorePreview? = null,
    val tasks: List<HomeTask> = emptyList(),
)

@Serializable
enum class OrderPaymentState(val wireValue: String) {
    @SerialName("paid")
    PAID("paid"),

    @SerialName("cod")
    COD("cod"),

    @SerialName("pending")
    PENDING("pending"),

    @SerialName("partially_paid")
    PARTIALLY_PAID("partially_paid"),

    @SerialName("not_charged")
    NOT_CHARGED("not_charged"),

    @SerialName("refunded")
    REFUNDED("refunded"),

    @SerialName("partially_refunded")
    PARTIALLY_REFUNDED("partially_refunded"),
}

@Serializable
enum class OrderFulfilmentStage(val wireValue: String) {
    @SerialName("to_fulfil")
    TO_FULFIL("to_fulfil"),

    @SerialName("awaiting_payment")
    AWAITING_PAYMENT("awaiting_payment"),

    @SerialName("processing")
    PROCESSING("processing"),

    @SerialName("shipped")
    SHIPPED("shipped"),

    @SerialName("delivered")
    DELIVERED("delivered"),

    @SerialName("closed")
    CLOSED("closed"),

    @SerialName("cancelled")
    CANCELLED("cancelled"),

    @SerialName("returned")
    RETURNED("returned"),
}

@Serializable
data class OrderSummary(
    val name: String,
    @SerialName("customer_name") val customerName: String,
    val creation: String,
    @SerialName("grand_total") val grandTotal: Double,
    val currency: String,
    @SerialName("item_count") val itemCount: Int,
    @SerialName("payment_state") val paymentState: OrderPaymentState,
    @SerialName("fulfilment_stage") val fulfilmentStage: OrderFulfilmentStage,
)

@Serializable
data class PricingListingRow(
    val name: String,
    val title: String,
    val subtitle: String,
    val sku: String? = null,
    val image: String? = null,
    @SerialName("default_rate") val defaultRate: Double,
    @SerialName("sale_rate") val saleRate: Double,
    @SerialName("size_count") val sizeCount: Int,
) {
    val isOnSale: Boolean
        get() = defaultRate > saleRate
}

@Serializable(with = InventoryAvailabilitySerializer::class)
enum class InventoryAvailability(val wireValue: String, val displayLabel: String) {
    OUT("out", "Sold out"),
    LOW("low", "Low stock"),
    IN_STOCK("in_stock", "In stock");

    companion object {
        fun parse(raw: String): InventoryAvailability {
            val normalized = raw.trim().lowercase(Locale.US).replace(" ", "_")
            return when (normalized) {
                "out", "out_of_stock", "sold_out" -> OUT
                "low", "low_stock" -> LOW
                else -> IN_STOCK
            }
        }

        fun classify(stock: Int, lowStockLevel: Int): InventoryAvailability = when {
            stock <= 0 -> OUT
            stock <= lowStockLevel -> LOW
            else -> IN_STOCK
        }
    }
}

object InventoryAvailabilitySerializer : KSerializer<InventoryAvailability> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("InventoryAvailability", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: InventoryAvailability) {
        encoder.encodeString(value.wireValue)
    }

    override fun deserialize(decoder: Decoder): InventoryAvailability =
        InventoryAvailability.parse(decoder.decodeString())
}

@Serializable
data class InventorySkuRow(
    @SerialName("item_code") val itemCode: String,
    val product: String,
    @SerialName("product_name") val productName: String,
    val option: String,
    val variant: String,
    val size: String,
    val image: String? = null,
    val stock: Double,
    val committed: Double,
    @SerialName("is_published") val isPublished: Int,
    @SerialName("low_stock_level") val lowStockLevel: Double,
    val availability: InventoryAvailability,
) {
    val isPublishedBool: Boolean get() = isPublished != 0
}
