import Foundation

/// Live `inventory.get_inventory` payload: `{ rows, total, low_stock_threshold }`.
public struct AdminInventoryResponse: Decodable, Sendable, Equatable {
    public let rows: [AdminInventoryRow]
    public let total: Int
    public let lowStockThreshold: Int

    enum CodingKeys: String, CodingKey {
        case rows
        case total
        case lowStockThreshold = "low_stock_threshold"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.rows = try container.decodeIfPresent([AdminInventoryRow].self, forKey: .rows) ?? []
        self.total = container.lossyInt(forKey: .total, default: rows.count)
        self.lowStockThreshold = container.lossyInt(forKey: .lowStockThreshold, default: CatalogDefaults.lowStockThreshold)
    }
}
