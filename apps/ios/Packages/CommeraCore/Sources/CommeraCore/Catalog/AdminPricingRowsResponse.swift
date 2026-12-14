import Foundation

/// Live `catalog.get_pricing_rows` payload: `{ rows, total, currency }`.
public struct AdminPricingRowsResponse: Decodable, Sendable, Equatable {
    public let rows: [AdminPricingRow]
    public let total: Int
    public let currency: String?

    enum CodingKeys: String, CodingKey {
        case rows
        case total
        case currency
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.rows = try container.decodeIfPresent([AdminPricingRow].self, forKey: .rows) ?? []
        self.total = container.lossyInt(forKey: .total, default: rows.count)
        self.currency = container.lossyNonEmptyString(forKey: .currency)
    }
}
