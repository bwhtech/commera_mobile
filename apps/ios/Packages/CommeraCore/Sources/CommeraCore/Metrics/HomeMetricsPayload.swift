import Foundation

/// Compact Home metrics response shared across Home, widgets, and Watch.
public struct HomeMetricsPayload: Codable, Sendable, Equatable {
    public let storeName: String
    public let currency: String
    public let range: MetricsRange
    public let axisLabels: [String]
    public let metrics: [MetricSummary]
    public let attention: AttentionCounts
    public let topProducts: [TopProductMetric]
    public let salesToday: Double?

    enum CodingKeys: String, CodingKey {
        case storeName = "store_name"
        case currency
        case range
        case axisLabels = "axis_labels"
        case metrics
        case attention
        case topProducts = "top_products"
        case salesToday = "sales_today"
    }

    public init(
        storeName: String,
        currency: String,
        range: MetricsRange,
        axisLabels: [String],
        metrics: [MetricSummary],
        attention: AttentionCounts,
        topProducts: [TopProductMetric],
        salesToday: Double? = nil
    ) {
        self.storeName = storeName
        self.currency = currency
        self.range = range
        self.axisLabels = axisLabels
        self.metrics = metrics
        self.attention = attention
        self.topProducts = topProducts
        self.salesToday = salesToday
    }

    public func metric(for kind: MetricKind) -> MetricSummary? {
        metrics.first { $0.kind == kind }
    }
}
