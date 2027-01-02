import Foundation

/// Orders screen tabs, matching the prototype (`All`, `To ship`, `Unpaid`, `Shipped`, `Closed`)
/// and the backend `ORDER_TABS` (`to_ship`, `unpaid`, `shipped`, `closed`).
public enum OrderTabFilter: String, Codable, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case all
    case toShip = "to_ship"
    case unpaid
    case shipped
    case closed

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .all: "All"
        case .toShip: "To ship"
        case .unpaid: "Unpaid"
        case .shipped: "Shipped"
        case .closed: "Closed"
        }
    }

    /// `status` query value for `orders.get_orders`; `nil` for All.
    public var apiValue: String? {
        self == .all ? nil : rawValue
    }

    /// True when an order belongs on this tab (`all` matches every order).
    public func matches(_ tab: OrderTabFilter) -> Bool {
        self == .all || self == tab
    }

    /// The single tab an order sits on, mirroring `orders.build_order_tab()` from the
    /// state key (`describe_state`) and payment key (`describe_payment_state`).
    public static func resolve(stateKey: String, paymentKey: String) -> OrderTabFilter {
        switch stateKey {
        case "cancelled", "returned", "partially_returned", "delivered", "Closed", "closed", "gift_card_sent", "gift_card_disabled":
            .closed
        case "shipped", "fulfilled":
            .shipped
        case "awaiting_payment":
            .unpaid
        default:
            paymentKey == "pending" ? .unpaid : .toShip
        }
    }
}
