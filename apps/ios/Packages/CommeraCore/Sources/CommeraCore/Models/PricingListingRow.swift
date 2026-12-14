import Foundation

/// Flat storefront listing row at `Style Attribute Variant` grain returned by `GET catalog.get_pricing_rows`.
public struct PricingListingRow: Codable, Sendable, Equatable, Identifiable {
    public let name: String
    public let title: String
    public let subtitle: String
    public let sku: String?
    public let image: String?
    public let defaultRate: Double
    public let saleRate: Double
    public let sizeCount: Int

    public var id: String { name }

    /// True when `defaultRate` represents a struck-through compare-at price above `saleRate`.
    public var isOnSale: Bool {
        defaultRate > saleRate
    }

    enum CodingKeys: String, CodingKey {
        case name
        case title
        case subtitle
        case sku
        case image
        case defaultRate = "default_rate"
        case saleRate = "sale_rate"
        case sizeCount = "size_count"
    }

    public init(
        name: String,
        title: String,
        subtitle: String,
        sku: String?,
        image: String?,
        defaultRate: Double,
        saleRate: Double,
        sizeCount: Int
    ) {
        self.name = name
        self.title = title
        self.subtitle = subtitle
        self.sku = sku
        self.image = image
        self.defaultRate = defaultRate
        self.saleRate = saleRate
        self.sizeCount = sizeCount
    }
}
