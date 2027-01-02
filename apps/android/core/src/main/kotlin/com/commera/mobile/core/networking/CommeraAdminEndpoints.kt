package com.commera.mobile.core.networking

import com.commera.mobile.core.metrics.MetricsRange
import com.commera.mobile.core.orders.OrderSortOption
import com.commera.mobile.core.orders.OrderTabFilter

/**
 * Typed factories for the live `commera.api.admin.*` endpoints matching `CommeraEndpoint+Admin.swift`.
 */
object CommeraAdminEndpoints {
    fun mobileMetrics(range: MetricsRange) = CommeraEndpoint(
        methodPath = "mobile.get_metrics",
        queryItems = listOf("range" to range.wireValue),
    )

    fun orders(
        status: OrderTabFilter = OrderTabFilter.ALL,
        search: String? = null,
        sort: OrderSortOption = OrderSortOption.NEWEST,
        start: Int = 0,
        pageLength: Int = 20,
    ): CommeraEndpoint {
        val params = buildList {
            add("start" to start.toString())
            add("page_length" to pageLength.toString())
            add("sort_by" to sort.apiSortBy)
            add("sort_order" to sort.apiSortOrder)
            status.apiValue?.let { add("status" to it) }
            search?.trim()?.removePrefix("#")?.takeIf { it.isNotEmpty() }?.let { add("search" to it) }
        }
        return CommeraEndpoint(methodPath = "orders.get_orders", queryItems = params)
    }

    fun order(salesOrder: String) = CommeraEndpoint(
        methodPath = "orders.get_order",
        queryItems = listOf("sales_order" to salesOrder),
    )

    val confirmOrder = CommeraEndpoint("orders.confirm_order", httpMethod = "POST")
    val fulfilOrder = CommeraEndpoint("orders.fulfil_order", httpMethod = "POST")

    val fulfilItems = CommeraEndpoint("fulfilment.fulfil_items", httpMethod = "POST")
    val setPackageTracking = CommeraEndpoint("fulfilment.set_package_tracking", httpMethod = "POST")
    val recordPayment = CommeraEndpoint("fulfilment.record_payment", httpMethod = "POST")
    val markPackageDelivered = CommeraEndpoint("fulfilment.mark_package_delivered", httpMethod = "POST")

    fun pricingRows(
        search: String? = null,
        start: Int = 0,
        pageLength: Int = 500,
    ): CommeraEndpoint {
        val params = buildList {
            add("start" to start.toString())
            add("page_length" to pageLength.toString())
            search?.takeIf { it.isNotEmpty() }?.let { add("search" to it) }
        }
        return CommeraEndpoint(methodPath = "catalog.get_pricing_rows", queryItems = params)
    }

    fun product(itemTemplate: String) = CommeraEndpoint(
        methodPath = "catalog.get_product",
        queryItems = listOf("item_template" to itemTemplate),
    )

    val setVariantPrice = CommeraEndpoint("catalog.set_variant_price", httpMethod = "POST")
    val setVariantPublished = CommeraEndpoint("catalog.set_variant_published", httpMethod = "POST")
    val receiveProductStock = CommeraEndpoint("catalog.receive_product_stock", httpMethod = "POST")

    fun inventory(
        availability: String? = null,
        search: String? = null,
        start: Int = 0,
        pageLength: Int = 1000,
        includeImages: Boolean = true,
        sorted: Boolean = false,
    ): CommeraEndpoint {
        val params = buildList {
            add("start" to start.toString())
            add("page_length" to pageLength.toString())
            add("include_images" to if (includeImages) "1" else "0")
            add("sort" to if (sorted) "1" else "0")
            availability?.let { add("availability" to it) }
            search?.takeIf { it.isNotEmpty() }?.let { add("search" to it) }
        }
        return CommeraEndpoint(methodPath = "inventory.get_inventory", queryItems = params)
    }

    val setStock = CommeraEndpoint("inventory.set_stock", httpMethod = "POST")

    val receiveStock = CommeraEndpoint("inventory.receive_stock", httpMethod = "POST")

    fun revenueReport(days: Int = 30) = CommeraEndpoint(
        methodPath = "analytics.get_revenue_report",
        queryItems = listOf("days" to days.toString()),
    )

    fun storefrontReport(days: Int = 30) = CommeraEndpoint(
        methodPath = "analytics.get_storefront_report",
        queryItems = listOf("days" to days.toString()),
    )

    val getStoreSettings = CommeraEndpoint("settings.get_store_settings")
    val getProfile = CommeraEndpoint("settings.get_profile")
    val getLocations = CommeraEndpoint("settings.get_locations")
    val registerDeviceToken = CommeraEndpoint("mobile.register_device_token", httpMethod = "POST")
    val unregisterDeviceToken = CommeraEndpoint("mobile.unregister_device_token", httpMethod = "POST")
}
