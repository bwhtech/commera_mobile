package com.commera.mobile.ui.navigation

import com.commera.mobile.ui.features.search.SearchState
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
) {
    companion object {
        val flow = DashboardDestination(
            id = "flow",
            title = "Flow",
            path = "/flow",
        )
        val addProduct = DashboardDestination(
            id = "add-product",
            title = "Products",
            path = "/commera/products",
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

        val allDestinations = listOf(customers, discounts, analytics, storeSettings)
    }
}

sealed interface NavOverlayRoute {
    data class OrderDetail(val orderId: String, val isRecordingPayment: Boolean = false) : NavOverlayRoute
    data class ShipOrder(val orderId: String) : NavOverlayRoute
    data class EditProduct(val listingId: String, val focusSku: String? = null) : NavOverlayRoute
    data class Scanner(val initialBarcode: String? = null) : NavOverlayRoute
    data class Search(val state: SearchState) : NavOverlayRoute
    data class WebDashboard(val destination: DashboardDestination) : NavOverlayRoute
}
