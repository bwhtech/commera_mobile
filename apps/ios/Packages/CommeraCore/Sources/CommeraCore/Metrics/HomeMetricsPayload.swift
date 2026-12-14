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

    enum CodingKeys: String, CodingKey {
        case storeName = "store_name"
        case currency
        case range
        case axisLabels = "axis_labels"
        case metrics
        case attention
        case topProducts = "top_products"
    }

    public init(
        storeName: String,
        currency: String,
        range: MetricsRange,
        axisLabels: [String],
        metrics: [MetricSummary],
        attention: AttentionCounts,
        topProducts: [TopProductMetric]
    ) {
        self.storeName = storeName
        self.currency = currency
        self.range = range
        self.axisLabels = axisLabels
        self.metrics = metrics
        self.attention = attention
        self.topProducts = topProducts
    }

    public func metric(for kind: MetricKind) -> MetricSummary? {
        metrics.first { $0.kind == kind }
    }
}
