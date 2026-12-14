import Foundation

/// Represents a Commera v2 Admin API endpoint under `/api/v2/method/commera.api.admin.<path>`.
public struct CommeraEndpoint: Sendable, Equatable {
    public static let methodPrefix = "api/v2/method/commera.api.admin."

    public let methodPath: String
    public let httpMethod: String
    public let queryItems: [URLQueryItem]

    public init(
        methodPath: String,
        httpMethod: String = "GET",
        queryItems: [URLQueryItem] = []
    ) {
        self.methodPath = methodPath
        self.httpMethod = httpMethod
        self.queryItems = queryItems
    }

    public func url(relativeTo baseURL: URL) -> URL? {
        var components = URLComponents(
            url: baseURL.appending(path: "\(Self.methodPrefix)\(methodPath)"),
            resolvingAgainstBaseURL: false
        )
        if !queryItems.isEmpty {
            components?.queryItems = queryItems
        }
        return components?.url
    }

    public static let getHome = CommeraEndpoint(methodPath: "home.get_home")
    public static let getOverview = CommeraEndpoint(methodPath: "orders.get_overview")
    public static let getTopProducts = CommeraEndpoint(methodPath: "catalog.get_top_products")
    public static let getOrders = CommeraEndpoint(methodPath: "orders.get_orders")
    public static let getPricingRows = CommeraEndpoint(methodPath: "catalog.get_pricing_rows")
    public static let getInventory = CommeraEndpoint(methodPath: "inventory.get_inventory")
}
