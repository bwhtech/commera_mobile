import Foundation

/// A Frappe v2 endpoint, scoped to the Commera admin module unless specified otherwise.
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

    private static let barcodeMethod = "erpnext.stock.utils.scan_barcode"

    static func scanBarcode(_ code: String) -> CommeraEndpoint {
        CommeraEndpoint(methodPath: barcodeMethod, queryItems: [URLQueryItem(name: "search_value", value: code)])
    }

    public func url(relativeTo baseURL: URL) -> URL? {
        let prefix = methodPath == Self.barcodeMethod ? "api/v2/method/" : Self.methodPrefix
        var components = URLComponents(
            url: baseURL.appending(path: "\(prefix)\(methodPath)"),
            resolvingAgainstBaseURL: false
        )
        if !queryItems.isEmpty {
            components?.queryItems = queryItems
            // Frappe treats a literal plus as a space in query strings.
            let query = components?.percentEncodedQuery
            components?.percentEncodedQuery = query?.replacingOccurrences(of: "+", with: "%2B")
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
