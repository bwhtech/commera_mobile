package com.commera.mobile.core.orders

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class AdminStateLabel(
    val key: String = "",
    val label: String = "",
) {
    val fulfilmentLabel: String get() = if (label == "To fulfil") OrderTabFilter.TO_SHIP.title else label
}

enum class OrderWording(
    val verb: String,
    val toShip: String,
    val markShipped: String,
    val shipped: String,
    val toDeliver: String,
    val delivered: String,
    val markDelivered: String,
    val address: String,
) {
    DELIVERY("Ship", "To ship", "Mark as shipped", "Shipped", "To deliver", "Delivered", "Mark as delivered", "Ship to"),
    PICKUP("Prepare", "To prepare", "Mark as ready", "Ready for pickup", "To pick up", "Picked up", "Mark as picked up", "Pick up from");

    companion object {
        fun of(isStorePickup: Boolean) = if (isStorePickup) PICKUP else DELIVERY
    }
}

enum class OrderTabFilter(val apiValue: String?, val title: String) {
    ALL(null, "All"),
    TO_SHIP("to_ship", "To ship"),
    UNPAID("unpaid", "Unpaid"),
    SHIPPED("shipped", "Shipped"),
    CLOSED("closed", "Closed");

    fun matches(tabStatus: OrderTabFilter): Boolean = this == ALL || this == tabStatus

    companion object {
        fun resolve(stateKey: String, paymentKey: String): OrderTabFilter = when (stateKey) {
            "cancelled", "returned", "partially_returned", "delivered", "Closed", "closed", "gift_card_sent", "gift_card_disabled" -> CLOSED
            "shipped", "fulfilled" -> SHIPPED
            "awaiting_payment" -> UNPAID
            else -> if (paymentKey == "pending") UNPAID else TO_SHIP
        }
    }
}

enum class OrderPaymentFilter(val title: String) {
    ALL("All payments"),
    PAID("Paid"),
    UNPAID("Unpaid");

    fun matches(isPaid: Boolean): Boolean = when (this) {
        ALL -> true
        PAID -> isPaid
        UNPAID -> !isPaid
    }
}

object OrderPaymentKey {
    private val paidKeys = setOf("paid", "refunded", "partially_refunded")

    fun isPaid(key: String): Boolean = key in paidKeys

    fun pillLabel(key: String, fallback: String, wording: OrderWording = OrderWording.DELIVERY): String = when (key) {
        "paid" -> "Paid"
        "pending" -> "Unpaid"
        "cod" -> if (wording == OrderWording.PICKUP) "Pay at pickup" else "COD"
        "partially_paid" -> "Partly paid"
        "not_charged" -> "Not charged"
        "refunded" -> "Refunded"
        "partially_refunded" -> "Partly refunded"
        else -> fallback.ifEmpty { "Unpaid" }
    }
}

enum class OrderSortOption(
    val title: String,
    val apiSortBy: String,
    val apiSortOrder: String,
) {
    NEWEST("Newest first", "date", "desc"),
    OLDEST("Oldest first", "date", "asc"),
    HIGHEST_TOTAL("Highest total", "total", "desc");

    val groupsByDay: Boolean get() = this != HIGHEST_TOTAL
}

enum class DeliveryCollectionOption(val wireValue: String, val title: String) {
    CASH("cash", "Collected in cash"),
    UPI("upi", "Collected via UPI"),
    NOT_COLLECTED("no", "Not collected yet");

    val recordsPayment: Boolean get() = this != NOT_COLLECTED
}

enum class PaymentMethodOption(val wireValue: String, val title: String) {
    CASH("Cash", "Cash"),
    UPI("UPI", "UPI"),
    BANK_TRANSFER("Bank Transfer", "Bank Transfer");

    companion object {
        fun defaultForCurrency(currency: String): PaymentMethodOption =
            if (currency.uppercase(Locale.US) == "INR") UPI else CASH
    }
}

enum class ShippingCarrier(val wireValue: String, val title: String) {
    BLUE_DART("Blue Dart", "Blue Dart"),
    DELHIVERY("Delhivery", "Delhivery"),
    DTDC("DTDC", "DTDC"),
    UPS("UPS", "UPS"),
    FEDEX("FedEx", "FedEx"),
    USPS("USPS", "USPS"),
    DHL("DHL", "DHL");

    companion object {
        fun defaultForCurrency(currency: String): ShippingCarrier =
            if (currency.uppercase(Locale.US) == "INR") BLUE_DART else UPS
    }
}

object OrderNumberFormatter {
    fun displayNumber(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "#0"
        val digitsSuffix = trimmed.substringAfterLast('-', "")
        val parsedDigits = digitsSuffix.toIntOrNull()
            ?: trimmed.filter { it.isDigit() }.takeLast(6).toIntOrNull()
        return if (parsedDigits != null) "#$parsedDigits" else "#$trimmed"
    }
}

sealed class OrdersRepositoryException(message: String) : Exception(message) {
    data class OrderNotFound(val orderId: String) : OrdersRepositoryException("Order $orderId was not found.")
    data object AlreadyPaid : OrdersRepositoryException("This order has already been paid.")
    data object InvalidAmount : OrdersRepositoryException("Enter a payment amount greater than zero.")
    data object NothingToShip : OrdersRepositoryException("There are no remaining items to ship.")
    data object ShipmentWentThrough : OrdersRepositoryException("Your last shipment went through. Check the order before shipping more.")
    data object MissingDeliveryNote : OrdersRepositoryException("Shipment created, but delivery note ID was missing.")

    val userMessage: String get() = message ?: "Order operation failed."
}
