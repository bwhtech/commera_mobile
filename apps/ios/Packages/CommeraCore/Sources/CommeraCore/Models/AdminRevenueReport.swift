import Foundation

/// Live `analytics.get_revenue_report` payload (fields used by Home):
/// `{ currency, months: [...], stats: { revenue: { value, previous }, orders: { value, previous }, ... } }`.
public struct AdminRevenueReport: Decodable, Sendable, Equatable {
    public let currency: String?
    public let months: [AdminRevenueMonth]
    public let revenueTotal: Double
    public let revenuePrevious: Double
    public let ordersTotal: Double
    public let ordersPrevious: Double

    public init(
        currency: String?,
        months: [AdminRevenueMonth],
        revenueTotal: Double,
        revenuePrevious: Double,
        ordersTotal: Double,
        ordersPrevious: Double
    ) {
        self.currency = currency
        self.months = months
        self.revenueTotal = revenueTotal
        self.revenuePrevious = revenuePrevious
        self.ordersTotal = ordersTotal
        self.ordersPrevious = ordersPrevious
    }

    enum CodingKeys: String, CodingKey {
        case currency
        case months
        case stats
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let stats = (try? container.decodeIfPresent(CommeraJSONValue.self, forKey: .stats)) ?? .null
        self.currency = container.lossyNonEmptyString(forKey: .currency)
        self.months = (try? container.decodeIfPresent([AdminRevenueMonth].self, forKey: .months)) ?? []
        self.revenueTotal = stats["revenue"]?["value"]?.doubleValue ?? months.reduce(0) { $0 + $1.revenue }
        self.revenuePrevious = stats["revenue"]?["previous"]?.doubleValue ?? 0
        self.ordersTotal = stats["orders"]?["value"]?.doubleValue ?? Double(months.reduce(0) { $0 + $1.orders })
        self.ordersPrevious = stats["orders"]?["previous"]?.doubleValue ?? 0
    }

    /// True when at least one month carries revenue, i.e. the chart has a real curve to draw.
    public var hasRevenue: Bool {
        months.contains { $0.revenue > 0 }
    }
}
