import Foundation

/// Merchant alert categories from the prototype Notifications sheet.
public enum MerchantNotificationKind: String, Codable, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case newOrder = "new_order"
    case lowStock = "low_stock"
    case payout

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .newOrder: "New orders"
        case .lowStock: "Low stock"
        case .payout: "Payouts"
        }
    }
}
