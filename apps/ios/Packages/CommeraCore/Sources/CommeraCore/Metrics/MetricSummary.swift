import Foundation

/// Single KPI figure with percentage delta and current vs. prior period sparkline series.
public struct MetricSummary: Codable, Sendable, Equatable, Identifiable {
    public let kind: MetricKind
    public let label: String
    public let value: Double
    public let formattedValue: String
    public let deltaPercent: Double
    public let series: [Double]
    public let priorSeries: [Double]
    public let days: [MetricDay]?

    public var id: MetricKind { kind }

    public var isPositiveDelta: Bool {
        deltaPercent >= 0
    }

    enum CodingKeys: String, CodingKey {
        case kind
        case label
        case value
        case formattedValue = "formatted_value"
        case deltaPercent = "delta_percent"
        case series
        case priorSeries = "prior_series"
        case days
    }

    public init(
        kind: MetricKind,
        label: String,
        value: Double,
        formattedValue: String,
        deltaPercent: Double,
        series: [Double],
        priorSeries: [Double],
        days: [MetricDay]? = nil
    ) {
        self.kind = kind
        self.label = label
        self.value = value
        self.formattedValue = formattedValue
        self.deltaPercent = deltaPercent
        self.series = series
        self.priorSeries = priorSeries
        self.days = days
    }
}
