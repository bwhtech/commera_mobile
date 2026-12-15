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
        path: "/commera/bridge-demo",
        isBridgeDemo: true
    )

    static let flow = DashboardDestination(
        id: "flow",
        title: "Flow",
        path: "/flow",
        isBridgeDemo: false
    )

    static let customers = DashboardDestination(
        id: "customers",
        title: "Customers",
        path: "/commera/customers",
        isBridgeDemo: false
    )

    static let discounts = DashboardDestination(
        id: "discounts",
        title: "Discounts",
        path: "/commera/discounts",
        isBridgeDemo: false
    )

    static let analytics = DashboardDestination(
        id: "analytics",
        title: "Analytics",
        path: "/commera/analytics",
        isBridgeDemo: false
    )

    static let storeSettings = DashboardDestination(
        id: "settings",
        title: "Store settings",
        path: "/commera/settings",
        isBridgeDemo: false
    )
}
