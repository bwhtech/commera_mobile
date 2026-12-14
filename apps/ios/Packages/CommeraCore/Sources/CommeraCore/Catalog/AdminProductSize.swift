import Foundation

/// One size inside `catalog.get_product.variants[].sizes`:
/// `{ size, item_code, values, default_rate?, sale_rate?, stock, committed, weight, ... }`.
public struct AdminProductSize: Decodable, Sendable, Equatable {
    public let size: String?
    public let itemCode: String?
    public let defaultRate: Double?
    public let saleRate: Double?
    public let stock: Double
    public let committed: Double

    enum CodingKeys: String, CodingKey {
        case size
        case itemCode = "item_code"
        case defaultRate = "default_rate"
        case saleRate = "sale_rate"
        case stock
        case committed
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.size = container.lossyNonEmptyString(forKey: .size)
        self.itemCode = container.lossyNonEmptyString(forKey: .itemCode)
        self.defaultRate = container.lossyDoubleIfPresent(forKey: .defaultRate)
        self.saleRate = container.lossyDoubleIfPresent(forKey: .saleRate)
        self.stock = container.lossyDouble(forKey: .stock)
        self.committed = container.lossyDouble(forKey: .committed)
    }
}
