import Foundation

/// Single bestseller row returned by `GET /api/v2/method/commera.api.admin.catalog.get_top_products`.
public struct AdminTopProductItem: Codable, Sendable, Equatable, Identifiable {
    public let name: String
    public let title: String
    public let image: String?
    public let units: Int
    public let revenue: Double
    public let stock: Double?

    public var id: String { name }

    public init(name: String, title: String, image: String?, units: Int, revenue: Double, stock: Double?) {
        self.name = name
        self.title = title
        self.image = image
        self.units = units
        self.revenue = revenue
        self.stock = stock
    }
}
