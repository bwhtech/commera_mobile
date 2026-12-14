import Foundation

/// Live payload returned by `GET /api/v2/method/commera.api.admin.catalog.get_top_products`.
public struct AdminTopProductsResponse: Codable, Sendable, Equatable {
    public let products: [AdminTopProductItem]
    public let currency: String

    public init(products: [AdminTopProductItem], currency: String) {
        self.products = products
        self.currency = currency
    }
}
