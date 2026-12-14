import CommeraCore
import Foundation

/// Navigation destination for embedded long-tail dashboard and plugin WebViews.
struct DashboardDestination: Hashable, Identifiable {
    let id: String
    let title: String
    let path: String
    let isBridgeDemo: Bool

    static let bridgePlayground = DashboardDestination(
        id: "bridge-playground",
        title: "WebView Bridge",
        path: "/dashboard/bridge-demo",
        isBridgeDemo: true
    )

    static let customers = DashboardDestination(
        id: "customers",
        title: "Customers",
        path: "/dashboard/customers",
        isBridgeDemo: false
    )

    static let discounts = DashboardDestination(
        id: "discounts",
        title: "Discounts",
        path: "/dashboard/discounts",
        isBridgeDemo: false
    )

    static let analytics = DashboardDestination(
        id: "analytics",
        title: "Analytics",
        path: "/dashboard/analytics",
        isBridgeDemo: false
    )

    static let storeSettings = DashboardDestination(
        id: "settings",
        title: "Store settings",
        path: "/dashboard/settings",
        isBridgeDemo: false
    )
}
