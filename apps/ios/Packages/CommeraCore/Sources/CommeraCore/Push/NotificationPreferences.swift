import Foundation

/// Per-type merchant push notification preferences.
public struct NotificationPreferences: Codable, Sendable, Equatable {
    public var newOrders: Bool
    public var lowStock: Bool
    public var payouts: Bool

    enum CodingKeys: String, CodingKey {
        case newOrders = "new_orders"
        case lowStock = "low_stock"
        case payouts
    }

    public init(newOrders: Bool = true, lowStock: Bool = true, payouts: Bool = true) {
        self.newOrders = newOrders
        self.lowStock = lowStock
        self.payouts = payouts
    }
}
