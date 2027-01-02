import CommeraCore
import Foundation

/// Navigation destination for embedded long-tail dashboard and plugin WebViews.
struct DashboardDestination: Hashable, Identifiable {
    let id: String
    let title: String
    let path: String

    static let flow = DashboardDestination(
        id: "flow",
        title: "Flow",
        path: "/flow"
    )

    static let addProduct = DashboardDestination(
        id: "add-product",
        title: "Products",
        path: "/commera/products"
    )

    static let customers = DashboardDestination(
        id: "customers",
        title: "Customers",
        path: "/commera/customers"
    )

    static let discounts = DashboardDestination(
        id: "discounts",
        title: "Discounts",
        path: "/commera/discounts"
    )

    static let analytics = DashboardDestination(
        id: "analytics",
        title: "Analytics",
        path: "/commera/analytics"
    )

    static let storeSettings = DashboardDestination(
        id: "settings",
        title: "Store settings",
        path: "/commera/settings"
    )
}
