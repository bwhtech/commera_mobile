package com.commera.mobile.core.orders

import com.commera.mobile.core.catalog.CatalogDefaults
import com.commera.mobile.core.catalog.CatalogSwatchPalette
import com.commera.mobile.core.support.CommeraDateParser
import com.commera.mobile.core.support.lossyBool
import com.commera.mobile.core.support.lossyDouble
import com.commera.mobile.core.support.lossyInt
import com.commera.mobile.core.support.lossyNonEmptyString
import com.commera.mobile.core.support.lossyString
import com.commera.mobile.core.support.lossyStringList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import java.time.LocalDateTime
import kotlin.math.max

data class OrderListQuery(
    val tab: OrderTabFilter = OrderTabFilter.ALL,
    val search: String = "",
    val sort: OrderSortOption = OrderSortOption.NEWEST,
    val payment: OrderPaymentFilter = OrderPaymentFilter.ALL,
    val start: Int = 0,
    val pageLength: Int = PAGE,
) {
    companion object {
        const val PAGE = 50
        /** The store cannot filter by payment, so that filter reads the biggest pages it allows. */
        const val LARGEST_PAGE = 100
    }
}

@Serializable(with = OrderListPageSerializer::class)
data class OrderListPage(
    val orders: List<OrderListItem> = emptyList(),
    val total: Int = orders.size,
    val tabCounts: Map<String, Int> = emptyMap(),
) {
    fun count(tab: OrderTabFilter): Int {
        val key = tab.apiValue ?: return tabCounts.values.sum()
        return tabCounts[key] ?: 0
    }
}

object OrderListPageSerializer : KSerializer<OrderListPage> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OrderListPage")

    override fun deserialize(decoder: Decoder): OrderListPage {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val ordersArr = obj["orders"] as? JsonArray ?: JsonArray(emptyList())
        val orders = ordersArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(OrderListItemSerializer, elem) }.getOrNull()
        }
        val tabCountsObj = obj["tab_counts"] as? JsonObject
        val tabCounts = tabCountsObj?.entries?.mapNotNull { (k, v) ->
            val count = (v as? JsonPrimitive)?.content?.toDoubleOrNull()?.toInt()
            if (count != null) k to count else null
        }?.toMap() ?: emptyMap()

        return OrderListPage(
            orders = orders,
            total = obj.lossyInt("total", orders.size),
            tabCounts = tabCounts,
        )
    }

    override fun serialize(encoder: Encoder, value: OrderListPage) {
        error("Serialization not needed")
    }
}

@Serializable(with = OrderListItemSerializer::class)
data class OrderListItem(
    val name: String,
    val displayNumber: String = OrderNumberFormatter.displayNumber(name),
    val customerName: String,
    val placedDate: LocalDateTime? = null,
    val dayGroupLabel: String = CommeraDateParser.dayGroupLabel(placedDate),
    val timeLabel: String? = null,
    val grandTotal: Double,
    val currency: String,
    val itemCount: Int,
    val isPaid: Boolean,
    val paymentStateKey: String = if (isPaid) "paid" else "pending",
    val paymentLabel: String,
    val fulfilmentStateKey: String,
    val fulfilmentLabel: String,
    val tabStatus: OrderTabFilter,
    val paymentMethod: String? = null,
    val carrier: String? = null,
    val trackingNumber: String? = null,
    val itemSummary: String? = null,
    val imagePath: String? = null,
    val deliveryNotes: List<String> = emptyList(),
    val wording: OrderWording = OrderWording.DELIVERY,
) {
    val id: String get() = name

    val isReadyToShip: Boolean
        get() = fulfilmentStateKey == "to_fulfil" || fulfilmentStateKey == "partly_fulfilled"

    val isShippedOrClosed: Boolean
        get() = tabStatus == OrderTabFilter.SHIPPED || tabStatus == OrderTabFilter.CLOSED

    val searchableText: String
        get() = listOf(displayNumber, name, customerName, itemSummary.orEmpty()).joinToString(" ")
}

object OrderListItemSerializer : KSerializer<OrderListItem> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OrderListItem")

    override fun deserialize(decoder: Decoder): OrderListItem {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val name = obj.lossyString("name") ?: ""
        val stateObj = obj["state"] as? JsonObject
        val state = if (stateObj != null) {
            AdminStateLabel(
                key = stateObj.lossyString("key") ?: "to_fulfil",
                label = stateObj.lossyNonEmptyString("label") ?: "To ship",
            )
        } else {
            AdminStateLabel(
                key = "to_fulfil",
                label = obj.lossyNonEmptyString("status") ?: "To ship",
            )
        }

        val payObj = obj["payment_state"] as? JsonObject
        val payment = if (payObj != null) {
            AdminStateLabel(
                key = payObj.lossyString("key") ?: "pending",
                label = payObj.lossyNonEmptyString("label") ?: "Payment pending",
            )
        } else {
            AdminStateLabel(key = "pending", label = "Payment pending")
        }

        val placedDate = CommeraDateParser.parse(obj.lossyString("placed_on"))
        val isPaid = OrderPaymentKey.isPaid(payment.key)
        val wording = OrderWording.of(obj.lossyBool("is_store_pickup"))

        return OrderListItem(
            name = name,
            customerName = obj.lossyNonEmptyString("customer") ?: "Guest",
            placedDate = placedDate,
            grandTotal = obj.lossyDouble("total", 0.0),
            currency = obj.lossyNonEmptyString("currency") ?: "USD",
            itemCount = obj.lossyInt("item_count", 0),
            isPaid = isPaid,
            paymentStateKey = payment.key,
            paymentLabel = OrderPaymentKey.pillLabel(payment.key, payment.label, wording),
            fulfilmentStateKey = state.key,
            fulfilmentLabel = state.fulfilmentLabel,
            tabStatus = OrderTabFilter.resolve(state.key, payment.key),
            paymentMethod = obj.lossyNonEmptyString("payment_method"),
            itemSummary = obj.lossyNonEmptyString("item_summary"),
            imagePath = obj.lossyNonEmptyString("image"),
            deliveryNotes = obj.lossyStringList("deliveries"),
            wording = wording,
        )
    }

    override fun serialize(encoder: Encoder, value: OrderListItem) {
        error("Serialization not needed")
    }
}

@Serializable(with = OrderLineItemSerializer::class)
data class OrderLineItem(
    val id: String,
    val itemCode: String,
    val title: String,
    val variantLabel: String?,
    val imagePath: String? = null,
    val swatchHex: String? = null,
    val quantity: Int,
    val deliveredQuantity: Int = 0,
    val rate: Double,
    val amount: Double,
) {
    val remainingQuantity: Int get() = max(0, quantity - deliveredQuantity)
}

object OrderLineItemSerializer : KSerializer<OrderLineItem> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OrderLineItem")

    override fun deserialize(decoder: Decoder): OrderLineItem {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val itemCode = obj.lossyNonEmptyString("item_code") ?: ""
        val option = obj.lossyNonEmptyString("option")
        val size = obj.lossyNonEmptyString("size")
        val variantParts = listOfNotNull(option, size).filter { !CatalogDefaults.isPlaceholder(it) }
        val nonPlaceholderOption = option?.takeIf { !CatalogDefaults.isPlaceholder(it) }

        return OrderLineItem(
            id = obj.lossyNonEmptyString("so_detail") ?: itemCode,
            itemCode = itemCode,
            title = obj.lossyNonEmptyString("title") ?: obj.lossyNonEmptyString("item_name") ?: itemCode,
            variantLabel = variantParts.takeIf { it.isNotEmpty() }?.joinToString(" · "),
            imagePath = obj.lossyNonEmptyString("image"),
            swatchHex = CatalogSwatchPalette.hex(nonPlaceholderOption),
            quantity = obj.lossyInt("qty", 0),
            deliveredQuantity = obj.lossyInt("delivered_qty", 0),
            rate = obj.lossyDouble("rate", 0.0),
            amount = obj.lossyDouble("amount", 0.0),
        )
    }

    override fun serialize(encoder: Encoder, value: OrderLineItem) {
        error("Serialization not needed")
    }
}

@Serializable(with = OrderPackageLineSerializer::class)
data class OrderPackageLine(
    val id: String,
    val soDetail: String?,
    val itemCode: String,
    val quantity: Int,
    val rate: Double,
    val amount: Double,
)

object OrderPackageLineSerializer : KSerializer<OrderPackageLine> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OrderPackageLine")

    override fun deserialize(decoder: Decoder): OrderPackageLine {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val itemCode = obj.lossyNonEmptyString("item_code") ?: ""
        val soDetail = obj.lossyNonEmptyString("so_detail")
        val id = obj.lossyNonEmptyString("dn_detail") ?: soDetail ?: itemCode
        return OrderPackageLine(
            id = id,
            soDetail = soDetail,
            itemCode = itemCode,
            quantity = obj.lossyInt("qty", 0),
            rate = obj.lossyDouble("rate", 0.0),
            amount = obj.lossyDouble("amount", 0.0),
        )
    }

    override fun serialize(encoder: Encoder, value: OrderPackageLine) {
        error("Serialization not needed")
    }
}

@Serializable(with = OrderPackageSerializer::class)
data class OrderPackage(
    val deliveryNote: String,
    val packageNumber: Int = 1,
    val status: String = "fulfilled",
    val isHeld: Boolean = false,
    val lines: List<OrderPackageLine> = emptyList(),
    val courier: String? = null,
    val trackingNumber: String? = null,
    val trackingUrl: String? = null,
    val fulfilledAt: LocalDateTime? = null,
    val deliveredAt: LocalDateTime? = null,
) {
    val id: String get() = deliveryNote

    fun statusLabel(wording: OrderWording): String = when {
        isHeld -> "On hold"
        status == "in_progress" -> "Packing"
        status == "delivered" -> wording.delivered
        else -> wording.shipped
    }

    val isShipped: Boolean get() = status != "in_progress"

    val canMarkDelivered: Boolean get() = status == "fulfilled" && !isHeld

    val unitCount: Int get() = lines.sumOf { it.quantity }
}

object OrderPackageSerializer : KSerializer<OrderPackage> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OrderPackage")

    override fun deserialize(decoder: Decoder): OrderPackage {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val tracking = obj["tracking"] as? JsonObject
        val heldElement = obj["held"]
        val isHeld = when (heldElement) {
            is JsonPrimitive -> heldElement.booleanOrNull ?: obj.lossyBool("held")
            is JsonObject -> heldElement.isNotEmpty()
            else -> false
        }
        val linesArr = obj["lines"] as? JsonArray ?: JsonArray(emptyList())
        val lines = linesArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(OrderPackageLineSerializer, elem) }.getOrNull()
        }

        return OrderPackage(
            deliveryNote = obj.lossyString("id") ?: "",
            packageNumber = obj.lossyInt("no", 1),
            status = obj.lossyNonEmptyString("status") ?: "fulfilled",
            isHeld = isHeld,
            lines = lines,
            courier = tracking?.lossyNonEmptyString("courier"),
            trackingNumber = tracking?.lossyNonEmptyString("number"),
            trackingUrl = tracking?.lossyNonEmptyString("url"),
            fulfilledAt = CommeraDateParser.parse(obj.lossyString("fulfilled_at")),
            deliveredAt = CommeraDateParser.parse(obj.lossyString("delivered_at")),
        )
    }

    override fun serialize(encoder: Encoder, value: OrderPackage) {
        error("Serialization not needed")
    }
}

data class OrderDiscount(val title: String, val amount: Double)

@Serializable(with = OrderDetailSerializer::class)
data class OrderDetail(
    val name: String,
    val displayNumber: String = OrderNumberFormatter.displayNumber(name),
    val customerName: String,
    val email: String? = null,
    val phone: String? = null,
    val placedDate: LocalDateTime? = null,
    val placedDateLabel: String = CommeraDateParser.placedDateLabel(placedDate),
    val grandTotal: Double,
    val paidAmount: Double = 0.0,
    val currency: String = "USD",
    val isPaid: Boolean,
    val isCod: Boolean = false,
    val paymentStateKey: String = if (isPaid) "paid" else "pending",
    val paymentLabel: String,
    val fulfilmentStateKey: String,
    val fulfilmentLabel: String,
    val tabStatus: OrderTabFilter,
    val shippingAddressLines: List<String> = emptyList(),
    val items: List<OrderLineItem> = emptyList(),
    val packages: List<OrderPackage> = emptyList(),
    val canMarkPaid: Boolean = false,
    val canShip: Boolean = false,
    val discounts: List<OrderDiscount> = emptyList(),
    val wording: OrderWording = OrderWording.DELIVERY,
) {
    val id: String get() = name
    val amountDue: Double get() = max(0.0, grandTotal - paidAmount)
    val needsConfirmation: Boolean get() = fulfilmentStateKey == "confirmation_pending"
    val itemCount: Int get() = items.sumOf { it.quantity }
    val carrier: String? get() = packages.lastOrNull { it.courier != null }?.courier
    val trackingNumber: String? get() = packages.lastOrNull { it.trackingNumber != null }?.trackingNumber
}

object OrderDetailSerializer : KSerializer<OrderDetail> {
    private val unpaidKeys = setOf("pending", "partially_paid", "cod")

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("OrderDetail")

    override fun deserialize(decoder: Decoder): OrderDetail {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val stateObj = obj["state"] as? JsonObject
        val state = if (stateObj != null) {
            AdminStateLabel(
                key = stateObj.lossyString("key") ?: "to_fulfil",
                label = stateObj.lossyNonEmptyString("label") ?: "To ship",
            )
        } else {
            AdminStateLabel(key = "to_fulfil", label = obj.lossyNonEmptyString("status") ?: "To ship")
        }

        val payObj = obj["payment_state"] as? JsonObject
        val payment = if (payObj != null) {
            AdminStateLabel(
                key = payObj.lossyString("key") ?: "pending",
                label = payObj.lossyNonEmptyString("label") ?: "Payment pending",
            )
        } else {
            AdminStateLabel(key = "pending", label = "Payment pending")
        }

        val placedDate = CommeraDateParser.parse(obj.lossyString("placed_at"))
            ?: CommeraDateParser.parse(obj.lossyString("placed_on"))
        val isPaid = OrderPaymentKey.isPaid(payment.key)
        val canRecordPayment = obj.lossyBool("can_record_payment")
        val wording = OrderWording.of(obj.lossyBool("is_store_pickup"))
        val pickupStore = obj["pickup_store"] as? JsonObject
        val address = if (wording == OrderWording.PICKUP) {
            (listOf(pickupStore?.lossyNonEmptyString("title")) + pickupStore?.lossyStringList("lines").orEmpty()).filterNotNull().joinToString("\n")
        } else {
            obj.lossyNonEmptyString("shipping_address") ?: ""
        }
        val addressLines = address
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val itemsArr = obj["items"] as? JsonArray ?: JsonArray(emptyList())
        val items = itemsArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(OrderLineItemSerializer, elem) }.getOrNull()
        }
        val pkgsArr = obj["packages"] as? JsonArray ?: JsonArray(emptyList())
        val packages = pkgsArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(OrderPackageSerializer, elem) }.getOrNull()
        }

        return OrderDetail(
            name = obj.lossyString("name") ?: "",
            customerName = obj.lossyNonEmptyString("customer") ?: "Guest",
            email = obj.lossyNonEmptyString("email"),
            phone = obj.lossyNonEmptyString("phone"),
            placedDate = placedDate,
            grandTotal = obj.lossyDouble("payable_total", obj.lossyDouble("grand_total", 0.0)),
            paidAmount = obj.lossyDouble("paid_amount", 0.0),
            currency = obj.lossyNonEmptyString("currency") ?: "USD",
            isPaid = isPaid,
            isCod = obj.lossyBool("is_cod"),
            paymentStateKey = payment.key,
            paymentLabel = OrderPaymentKey.pillLabel(payment.key, payment.label, wording),
            fulfilmentStateKey = state.key,
            fulfilmentLabel = state.fulfilmentLabel,
            tabStatus = OrderTabFilter.resolve(state.key, payment.key),
            shippingAddressLines = addressLines,
            items = items,
            packages = packages,
            canMarkPaid = canRecordPayment && payment.key in unpaidKeys && state.key != "cancelled",
            canShip = obj.lossyBool("can_fulfil"),
            discounts = discounts(obj, "order_discounts", "Discount") + discounts(obj, "shipping_discounts", "Shipping discount"),
            wording = wording,
        )
    }

    private fun discounts(order: JsonObject, key: String, title: String): List<OrderDiscount> =
        (order[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().map { row ->
            OrderDiscount(listOfNotNull(title, row.lossyNonEmptyString("label")).joinToString(" · "), row.lossyDouble("amount", 0.0))
        }

    override fun serialize(encoder: Encoder, value: OrderDetail) {
        error("Serialization not needed")
    }
}

data class OrderShipmentPick(
    val lineId: String,
    val quantity: Int,
)
