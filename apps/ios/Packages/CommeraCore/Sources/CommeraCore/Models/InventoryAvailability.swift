import Foundation

/// Stock availability bucket for one sellable size. Decodes both the compact contract values
/// (`out`, `low`, `in_stock`) and the live `inventory.describe_availability` labels
/// (`Out of stock`, `Low`, `In stock`).
public enum InventoryAvailability: String, Codable, Sendable, Equatable, CaseIterable {
    case out
    case low
    case inStock = "in_stock"

    public init(from decoder: Decoder) throws {
        let rawValue = try decoder.singleValueContainer().decode(String.self)
        self = Self.parse(rawValue)
    }

    /// Maps contract keys and live labels to a bucket; unknown values read as in stock.
    public static func parse(_ rawValue: String) -> InventoryAvailability {
        switch rawValue.lowercased().replacing(" ", with: "_") {
        case "out", "out_of_stock", "sold_out": .out
        case "low", "low_stock": .low
        default: .inStock
        }
    }

    /// Bucket for a quantity against a low-stock level, mirroring `inventory.describe_availability`.
    public static func classify(stock: Int, lowStockLevel: Int) -> InventoryAvailability {
        if stock <= 0 { return .out }
        if stock <= lowStockLevel { return .low }
        return .inStock
    }

    public var label: String {
        switch self {
        case .out: "Sold out"
        case .low: "Low stock"
        case .inStock: "In stock"
        }
    }
}
