import Foundation

/// Single time-series point rendered in the Home sales chart.
struct SalesChartPoint: Identifiable, Equatable {
    let id: Int
    let index: Int
    let currentValue: Double
    let priorValue: Double
}
