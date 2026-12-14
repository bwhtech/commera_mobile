import Foundation

/// One live `catalog.get_pricing_rows` row (one per `Style Attribute Variant`):
/// `{ name, title, subtitle, sku, image, default_rate?, sale_rate?, size_count }`. Rates may be `null`.
public struct AdminPricingRow: Decodable, Sendable, Equatable, Identifiable {
    public let name: String
    public let title: String
    public let subtitle: String?
    public let sku: String?
    public let image: String?
    public let defaultRate: Double?
    public let saleRate: Double?
    public let sizeCount: Int

    public var id: String { name }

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

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.name = try container.lossyString(forKey: .name)
        self.title = container.lossyNonEmptyString(forKey: .title) ?? name
        self.subtitle = container.lossyNonEmptyString(forKey: .subtitle)
        self.sku = container.lossyNonEmptyString(forKey: .sku)
        self.image = container.lossyNonEmptyString(forKey: .image)
        self.defaultRate = container.lossyDoubleIfPresent(forKey: .defaultRate)
        self.saleRate = container.lossyDoubleIfPresent(forKey: .saleRate)
        self.sizeCount = container.lossyInt(forKey: .sizeCount)
    }
}
