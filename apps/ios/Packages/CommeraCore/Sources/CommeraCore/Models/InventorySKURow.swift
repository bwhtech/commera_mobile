import Foundation

/// Flat sellable SKU row (`Color Size Item`) returned by `GET inventory.get_inventory`.
public struct InventorySKURow: Codable, Sendable, Equatable, Identifiable {
    public let itemCode: String
    public let product: String
    public let productName: String
    public let option: String
    public let variant: String
    public let size: String
    public let image: String?
    public let stock: Double
    public let committed: Double
    public let isPublishedFlag: Int
    public let lowStockLevel: Double
    public let availability: InventoryAvailability

    public var id: String { itemCode }

    public var isPublished: Bool {
        isPublishedFlag != 0
    }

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
        case isPublishedFlag = "is_published"
        case lowStockLevel = "low_stock_level"
        case availability
    }

    public init(
        itemCode: String,
        product: String,
        productName: String,
        option: String,
        variant: String,
        size: String,
        image: String?,
        stock: Double,
        committed: Double,
        isPublishedFlag: Int,
        lowStockLevel: Double,
        availability: InventoryAvailability
    ) {
        self.itemCode = itemCode
        self.product = product
        self.productName = productName
        self.option = option
        self.variant = variant
        self.size = size
        self.image = image
        self.stock = stock
        self.committed = committed
        self.isPublishedFlag = isPublishedFlag
        self.lowStockLevel = lowStockLevel
        self.availability = availability
    }
}
