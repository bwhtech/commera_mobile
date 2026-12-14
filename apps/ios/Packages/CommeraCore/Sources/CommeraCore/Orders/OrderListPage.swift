import Foundation

/// One Orders screen page. Decodes live `orders.get_orders`: `{ orders, total, tab_counts }`.
public struct OrderListPage: Decodable, Sendable, Equatable {
    public let orders: [OrderListItem]
    public let total: Int
    public let tabCounts: [String: Int]

    public init(orders: [OrderListItem], total: Int, tabCounts: [String: Int]) {
        self.orders = orders
        self.total = total
        self.tabCounts = tabCounts
    }

    enum CodingKeys: String, CodingKey {
        case orders
        case total
        case tabCounts = "tab_counts"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.orders = try container.decodeIfPresent([OrderListItem].self, forKey: .orders) ?? []
        self.total = container.lossyInt(forKey: .total, default: orders.count)
        let rawCounts = (try? container.decodeIfPresent([String: CommeraJSONValue].self, forKey: .tabCounts)) ?? [:]
        self.tabCounts = rawCounts.compactMapValues { $0.doubleValue.map { Int($0) } }
    }

    /// Count for a tab badge; `all` sums every backend tab.
    public func count(for tab: OrderTabFilter) -> Int {
        guard let apiValue = tab.apiValue else {
            return tabCounts.values.reduce(0, +)
        }
        return tabCounts[apiValue] ?? 0
    }
}
