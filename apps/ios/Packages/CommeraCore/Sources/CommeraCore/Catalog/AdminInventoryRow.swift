import Foundation

/// One live `inventory.get_inventory` row:
/// `{ item_code, product (title), product_name (template), option, variant, size, image, stock, committed,
///    is_published (bool), low_stock_level, availability ("Out of stock" | "Low" | "In stock") }`.
public struct AdminInventoryRow: Decodable, Sendable, Equatable, Identifiable {
    public let itemCode: String
    public let productTitle: String
    public let productTemplate: String
    public let option: String?
    public let variant: String
    public let size: String?
    public let image: String?
    public let stock: Double
    public let committed: Double
    public let isPublished: Bool
    public let lowStockLevel: Int
    public let availability: InventoryAvailability

    public var id: String { itemCode }

    enum CodingKeys: String, CodingKey {
        case itemCode = "item_code"
        case product
        case productName = "product_name"
        case option
        case variant
        case size
        case image
        case stock
        case committed
        case isPublished = "is_published"
        case lowStockLevel = "low_stock_level"
        case availability
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let template = container.lossyNonEmptyString(forKey: .productName) ?? ""
        self.itemCode = try container.lossyString(forKey: .itemCode)
        self.productTemplate = template
        self.productTitle = container.lossyNonEmptyString(forKey: .product) ?? template
        self.option = container.lossyNonEmptyString(forKey: .option)
        self.variant = container.lossyNonEmptyString(forKey: .variant) ?? template
        self.size = container.lossyNonEmptyString(forKey: .size)
        self.image = container.lossyNonEmptyString(forKey: .image)
        self.stock = container.lossyDouble(forKey: .stock)
        self.committed = container.lossyDouble(forKey: .committed)
        self.isPublished = container.lossyBool(forKey: .isPublished)
        let level = container.lossyInt(forKey: .lowStockLevel, default: CatalogDefaults.lowStockThreshold)
        self.lowStockLevel = level > 0 ? level : CatalogDefaults.lowStockThreshold
        self.availability = container.lossyNonEmptyString(forKey: .availability).map(InventoryAvailability.parse)
            ?? InventoryAvailability.classify(stock: Int(stock), lowStockLevel: lowStockLevel)
    }
}
