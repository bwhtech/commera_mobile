import Foundation

/// Stock sheet mode from the prototype: overwrite the count, or receive extra units.
public enum StockAdjustMode: String, Codable, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case setExact = "set"
    case add

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .setExact: "Set exact"
        case .add: "Add stock"
        }
    }

    /// Smallest value the stepper accepts in this mode (`add` needs at least one unit).
    public var minimumQuantity: Int {
        self == .add ? 1 : 0
    }

    /// Stock after applying `quantity` to `currentStock`.
    public func resultingStock(currentStock: Int, quantity: Int) -> Int {
        switch self {
        case .setExact: max(0, quantity)
        case .add: max(0, currentStock + max(0, quantity))
        }
    }
}
