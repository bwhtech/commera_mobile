import Foundation

/// Core Home KPI metrics rendered in the Original sales card.
public enum MetricKind: String, Codable, Sendable, Equatable, CaseIterable, Identifiable {
    case totalSales = "total_sales"
    case orders
    case sessions
    case conversion

    public var id: String { rawValue }
}
