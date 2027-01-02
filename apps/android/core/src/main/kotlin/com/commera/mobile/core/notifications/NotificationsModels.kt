package com.commera.mobile.core.notifications

import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderSortOption
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.orders.OrdersRepository
import com.commera.mobile.core.support.CurrencyFormatter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MerchantNotificationKind(val wireValue: String) {
    @SerialName("new_order")
    NEW_ORDER("new_order"),

    @SerialName("low_stock")
    LOW_STOCK("low_stock"),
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
            val stockText = if (sku.isOutOfStock) null else "${sku.stock} left"
            val parts = listOfNotNull(sku.optionLabel, sku.sizeLabel, stockText).joinToString(" · ")
            return MerchantNotification(
                id = "stock-${sku.itemCode}",
                kind = MerchantNotificationKind.LOW_STOCK,
                title = "${sku.productTitle} ${if (sku.isOutOfStock) "sold out" else "low on stock"}",
                subtitle = parts,
                targetSkuCode = sku.itemCode,
            )
        }
    }
}

interface NotificationsRepository {
    suspend fun fetchNotifications(
        ordersRepository: OrdersRepository,
        catalogRepository: CatalogRepository,
    ): List<MerchantNotification>
}

class DefaultNotificationsRepository : NotificationsRepository {
    override suspend fun fetchNotifications(
        ordersRepository: OrdersRepository,
        catalogRepository: CatalogRepository,
    ): List<MerchantNotification> = coroutineScope {
        val latestOrderTask = async {
            runCatching {
                ordersRepository.fetchOrders(
                    OrderListQuery(tab = OrderTabFilter.ALL, sort = OrderSortOption.NEWEST, pageLength = 10),
                ).orders.firstOrNull { it.tabStatus != OrderTabFilter.CLOSED }
            }
        }
        val lowSkuTask = async {
            runCatching { catalogRepository.fetchLowStockSKUs().firstOrNull() }
        }

        val latestOrder = latestOrderTask.await()
        val lowSku = lowSkuTask.await()
        listOfNotNull(
            latestOrder.getOrNull()?.let(MerchantNotification::newOrder),
            lowSku.getOrNull()?.let(MerchantNotification::lowStock),
        ).ifEmpty {
            latestOrder.getOrThrow()
            lowSku.getOrThrow()
            emptyList()
        }
    }
}
