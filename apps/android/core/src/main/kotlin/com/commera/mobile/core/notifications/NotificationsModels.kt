package com.commera.mobile.core.notifications

import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderSortOption
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.orders.OrdersRepository
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.support.CurrencyFormatter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class MerchantNotificationKind(val wireValue: String) {
    @SerialName("new_order")
    NEW_ORDER("new_order"),

    @SerialName("low_stock")
    LOW_STOCK("low_stock"),

    @SerialName("payout")
    PAYOUT("payout"),
}

@Serializable
data class MerchantNotification(
    val id: String,
    val kind: MerchantNotificationKind,
    val title: String,
    val subtitle: String,
    @SerialName("target_order_id") val targetOrderId: String? = null,
    @SerialName("target_sku_code") val targetSkuCode: String? = null,
    @SerialName("is_unread") val isUnread: Boolean = true,
) {
    companion object {
        fun newOrder(order: OrderListItem): MerchantNotification = MerchantNotification(
            id = "order-${order.name}",
            kind = MerchantNotificationKind.NEW_ORDER,
            title = "New order ${order.displayNumber}",
            subtitle = "${order.customerName} · ${CurrencyFormatter.format(order.grandTotal, order.currency)}",
            targetOrderId = order.name,
        )

        fun lowStock(sku: FlatInventorySku): MerchantNotification {
            val stockText = if (sku.isOutOfStock) "0 in stock" else "${sku.stock} in stock"
            val parts = listOfNotNull(sku.optionLabel, sku.sizeLabel, stockText).joinToString(" · ")
            return MerchantNotification(
                id = "stock-${sku.itemCode}",
                kind = MerchantNotificationKind.LOW_STOCK,
                title = "${sku.productTitle} low stock",
                subtitle = parts,
                targetSkuCode = sku.itemCode,
            )
        }

        fun payout(summary: PayoutSummary): MerchantNotification = MerchantNotification(
            id = "payout-${summary.scheduledDateLabel}",
            kind = MerchantNotificationKind.PAYOUT,
            title = "Payout scheduled",
            subtitle = "${summary.formattedAmount} · ${summary.scheduledDateLabel}",
        )
    }
}

@Serializable
data class PayoutSummary(
    val amount: Double,
    val currency: String,
    @SerialName("scheduled_date_label") val scheduledDateLabel: String,
    @SerialName("bank_summary") val bankSummary: String,
) {
    val formattedAmount: String
        get() = CurrencyFormatter.format(amount, currency)

    companion object {
        val demo = PayoutSummary(
            amount = 2840.0,
            currency = "USD",
            scheduledDateLabel = "Dec 16",
            bankSummary = "Bank account ending in 2490",
        )

        fun storeDemo(store: StoreAccount?): PayoutSummary {
            val code = store?.currencyCode?.uppercase() ?: return demo
            val rate = when (code) {
                "EUR" -> 0.92
                "GBP" -> 0.79
                "INR" -> 83.0
                "AUD" -> 1.54
                "CAD" -> 1.38
                "AED" -> 3.67
                "SGD" -> 1.34
                "JPY" -> 150.0
                else -> 1.0
            }
            val scaledAmount = (demo.amount * rate).roundToInt().toDouble()
            return demo.copy(amount = scaledAmount, currency = code)
        }
    }
}

interface NotificationsRepository {
    suspend fun fetchNotifications(
        store: StoreAccount?,
        ordersRepository: OrdersRepository,
        catalogRepository: CatalogRepository,
    ): Pair<List<MerchantNotification>, PayoutSummary>
}

class DefaultNotificationsRepository : NotificationsRepository {
    override suspend fun fetchNotifications(
        store: StoreAccount?,
        ordersRepository: OrdersRepository,
        catalogRepository: CatalogRepository,
    ): Pair<List<MerchantNotification>, PayoutSummary> = coroutineScope {
        val payout = PayoutSummary.storeDemo(store)
        val latestOrderTask = async {
            runCatching {
                ordersRepository.fetchOrders(
                    OrderListQuery(tab = OrderTabFilter.ALL, sort = OrderSortOption.NEWEST, pageLength = 1),
                ).orders.firstOrNull()
            }.getOrNull()
        }
        val lowSkuTask = async {
            runCatching { catalogRepository.fetchLowStockSKUs().firstOrNull() }.getOrNull()
        }

        val items = buildList {
            latestOrderTask.await()?.let { add(MerchantNotification.newOrder(it)) }
            lowSkuTask.await()?.let { add(MerchantNotification.lowStock(it)) }
            add(MerchantNotification.payout(payout))
        }
        items to payout
    }
}
