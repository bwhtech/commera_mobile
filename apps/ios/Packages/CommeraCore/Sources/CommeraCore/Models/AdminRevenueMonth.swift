import Foundation

/// One month inside `analytics.get_revenue_report.months`:
/// `{ month: "2026-12", label: "Dec", revenue, orders, aov, discounts, refunds }`.
public struct AdminRevenueMonth: Decodable, Sendable, Equatable, Identifiable {
    public let month: String
    public let label: String
    public let revenue: Double
    public let orders: Int

    public var id: String { month }

    public init(month: String, label: String, revenue: Double, orders: Int) {
        self.month = month
        self.label = label
        self.revenue = revenue
        self.orders = orders
    }

    enum CodingKeys: String, CodingKey {
        case month
        case label
        case revenue
        case orders
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.month = container.lossyNonEmptyString(forKey: .month) ?? ""
        self.label = container.lossyNonEmptyString(forKey: .label) ?? month
        self.revenue = container.lossyDouble(forKey: .revenue)
        self.orders = container.lossyInt(forKey: .orders)
    }
}
