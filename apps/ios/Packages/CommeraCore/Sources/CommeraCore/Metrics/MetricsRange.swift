import Foundation

/// Supported date ranges for the compact Home metrics endpoint.
public enum MetricsRange: String, Codable, Sendable, Equatable, CaseIterable, Identifiable {
    case today
    case yesterday
    case last7Days = "7d"
    case last30Days = "30d"

    public static let homeChoices: [MetricsRange] = [.today, .last7Days, .last30Days]

    public var id: String { rawValue }

    public var displayLabel: String {
        switch self {
        case .today: "Today"
        case .yesterday: "Yesterday"
        case .last7Days: "Last 7 days"
        case .last30Days: "Last 30 days"
        }
    }
}
