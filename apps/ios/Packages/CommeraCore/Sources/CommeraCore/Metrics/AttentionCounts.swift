import Foundation

/// Actionable attention counters surfaced directly below Home sales.
public struct AttentionCounts: Codable, Sendable, Equatable {
    public let ordersToShip: Int
    public let unpaidOrders: Int
    public let lowStock: Int

    enum CodingKeys: String, CodingKey {
        case ordersToShip = "orders_to_ship"
        case unpaidOrders = "unpaid_orders"
        case lowStock = "low_stock"
    }

    public init(ordersToShip: Int, unpaidOrders: Int, lowStock: Int) {
        self.ordersToShip = ordersToShip
        self.unpaidOrders = unpaidOrders
        self.lowStock = lowStock
    }
}
