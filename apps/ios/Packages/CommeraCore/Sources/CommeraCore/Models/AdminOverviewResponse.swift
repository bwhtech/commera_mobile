import Foundation

/// Live payload returned by `GET /api/v2/method/commera.api.admin.orders.get_overview`.
public struct AdminOverviewResponse: Codable, Sendable, Equatable {
    public let currency: String
    public let windowDays: Int
    public let stats: [AdminOverviewStat]
    public let runningLowTotal: Int
    public let needsAttentionTotal: Int

    enum CodingKeys: String, CodingKey {
        case currency
        case windowDays = "window_days"
        case stats
        case runningLowTotal = "running_low_total"
        case needsAttentionTotal = "needs_attention_total"
    }

    public init(
        currency: String,
        windowDays: Int,
        stats: [AdminOverviewStat],
        runningLowTotal: Int,
        needsAttentionTotal: Int
    ) {
        self.currency = currency
        self.windowDays = windowDays
        self.stats = stats
        self.runningLowTotal = runningLowTotal
        self.needsAttentionTotal = needsAttentionTotal
    }

    public func stat(forKey key: String) -> AdminOverviewStat? {
        stats.first { $0.key == key }
    }
}
