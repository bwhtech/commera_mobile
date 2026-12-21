package com.commera.mobile.core.networking

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Frappe v2 RPC endpoint descriptor. Prepends `api/v2/method/commera.api.admin.` unless calling
 * a non-admin Frappe/ERPNext method (such as `erpnext.stock.utils.scan_barcode`).
 */
data class CommeraEndpoint(
    val methodPath: String,
    val httpMethod: String = "GET",
    val queryItems: List<Pair<String, String>> = emptyList(),
) {
    fun url(baseUrl: String): HttpUrl? {
        val trimmedBase = baseUrl.trim().trimEnd('/')
        val base = trimmedBase.toHttpUrlOrNull() ?: return null
        val prefix = if (methodPath == BARCODE_METHOD) "api/v2/method/" else METHOD_PREFIX
        val path = "/$prefix$methodPath".replace("//", "/")

        val builder = base.newBuilder()
            .encodedPath(path)

        if (queryItems.isNotEmpty()) {
            // Frappe treats a literal `+` as a space in query strings; encode `+` explicitly as `%2B`.
            val encodedQuery = queryItems.joinToString("&") { (key, value) ->
                "${encodeQueryComponent(key)}=${encodeQueryComponent(value)}"
            }
            builder.encodedQuery(encodedQuery)
        }
        return builder.build()
    }

    private fun encodeQueryComponent(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8)
            .replace("+", "%20")
            .let { encoded ->
                // URLEncoder turns literal '+' into '%2B' and space into '+', so after replacing '+' -> '%20',
                // literal '+' remains '%2B'. Keep '%2B' intact.
                encoded
            }

    companion object {
        const val METHOD_PREFIX = "api/v2/method/commera.api.admin."
        const val BARCODE_METHOD = "erpnext.stock.utils.scan_barcode"

        val getHome = CommeraEndpoint("home.get_home")
        val getOverview = CommeraEndpoint("orders.get_overview")
        val getTopProducts = CommeraEndpoint("catalog.get_top_products")
        val getOrders = CommeraEndpoint("orders.get_orders")
        val getPricingRows = CommeraEndpoint("catalog.get_pricing_rows")
        val getInventory = CommeraEndpoint("inventory.get_inventory")

        fun scanBarcode(code: String) = CommeraEndpoint(
            methodPath = BARCODE_METHOD,
            queryItems = listOf("search_value" to code),
        )
    }
}
