import Foundation

/// One sellable size (`Color Size Item`) inside a listing, rendered as a prototype size chip.
public struct ProductSizeSKU: Sendable, Equatable, Hashable, Identifiable {
    public let itemCode: String
    /// `nil` for single-size products (Commera's `One Size` placeholder).
    public let sizeLabel: String?
    public let barcode: String?
    public var stock: Int
    public var committed: Int
    public var lowStockLevel: Int
    public var defaultRate: Double?
    public var saleRate: Double?

    public var id: String { itemCode }

    public init(
        itemCode: String,
        sizeLabel: String?,
        barcode: String? = nil,
        stock: Int,
        committed: Int = 0,
        lowStockLevel: Int = 5,
        defaultRate: Double? = nil,
        saleRate: Double? = nil
    ) {
        self.itemCode = itemCode
        self.sizeLabel = sizeLabel
        self.barcode = barcode
        self.stock = stock
        self.committed = committed
        self.lowStockLevel = lowStockLevel
        self.defaultRate = defaultRate
        self.saleRate = saleRate
    }

    /// At or below the low-stock level, sold out included (prototype `skuLow`).
    public var isLowStock: Bool {
        stock <= lowStockLevel
    }

    public var isOutOfStock: Bool {
        stock <= 0
    }

    public var availability: InventoryAvailability {
        InventoryAvailability.classify(stock: stock, lowStockLevel: lowStockLevel)
    }

    /// Units free to sell after open orders.
    public var available: Int {
        max(0, stock - committed)
    }

    /// Chip text such as `22 cm · 12`.
    public var chipLabel: String {
        if let sizeLabel {
            "\(sizeLabel) · \(stock)"
        } else {
            "\(stock)"
        }
    }
}
