import Foundation

/// Orders list sort, matching the prototype sort sheet and `orders.get_orders(sort_by, sort_order)`.
public enum OrderSortOption: String, Codable, Sendable, Equatable, Hashable, CaseIterable, Identifiable {
    case newest
    case oldest
    case highestTotal = "highest_total"

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .newest: "Newest first"
        case .oldest: "Oldest first"
        case .highestTotal: "Highest total"
        }
    }

    public var apiSortBy: String {
        self == .highestTotal ? "total" : "date"
    }

    public var apiSortOrder: String {
        self == .oldest ? "asc" : "desc"
    }

    /// Day headers only make sense while orders are in date order.
    public var groupsByDay: Bool {
        self != .highestTotal
    }
}
