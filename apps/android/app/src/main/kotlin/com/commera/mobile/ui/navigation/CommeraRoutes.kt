package com.commera.mobile.ui.navigation

import androidx.annotation.DrawableRes
import com.commera.mobile.R

enum class AppTab(
    val title: String,
    @DrawableRes val iconRes: Int,
) {
    HOME("Home", R.drawable.ic_commera_home),
    ORDERS("Orders", R.drawable.ic_commera_orders),
    PRODUCTS("Products", R.drawable.ic_commera_products),
    FLOW("Flow", R.drawable.ic_commera_flow),
    MENU("Menu", R.drawable.ic_commera_menu),
}

data class DashboardDestination(
    val id: String,
    val title: String,
    val path: String,
    val isBridgeDemo: Boolean = false,
) {
    companion object {
        val bridgePlayground = DashboardDestination(
            id = "bridge-playground",
            title = "WebView Bridge",
            path = "/commera/bridge-demo",
            isBridgeDemo = true,
        )
        val flow = DashboardDestination(
            id = "flow",
            title = "Flow",
            path = "/flow",
        )
        val customers = DashboardDestination(
            id = "customers",
            title = "Customers",
            path = "/commera/customers",
        )
        val discounts = DashboardDestination(
            id = "discounts",
            title = "Discounts",
            path = "/commera/discounts",
        )
        val analytics = DashboardDestination(
            id = "analytics",
            title = "Analytics",
            path = "/commera/analytics",
        )
        val storeSettings = DashboardDestination(
            id = "settings",
            title = "Store settings",
            path = "/commera/settings",
        )

        val allDestinations = listOf(flow, bridgePlayground, customers, discounts, analytics, storeSettings)
    }
}

sealed interface NavOverlayRoute {
    data class OrderDetail(val orderId: String) : NavOverlayRoute
    data class ShipOrder(val orderId: String) : NavOverlayRoute
    data class EditProduct(val listingId: String, val focusSku: String? = null) : NavOverlayRoute
    data class Scanner(val initialBarcode: String? = null) : NavOverlayRoute
    data object PushSettings : NavOverlayRoute
    data class WebDashboard(val destination: DashboardDestination) : NavOverlayRoute
}
