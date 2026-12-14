import Foundation

/// Single KPI stat tile inside `GET /api/v2/method/commera.api.admin.orders.get_overview`.
public struct AdminOverviewStat: Codable, Sendable, Equatable, Identifiable {
    public let key: String
    public let label: String
    public let value: Double
    public let format: String
    public let delta: Double?
    public let note: String?

    public var id: String { key }

    public init(key: String, label: String, value: Double, format: String, delta: Double?, note: String?) {
        self.key = key
        self.label = label
        self.value = value
        self.format = format
        self.delta = delta
        self.note = note
    }
}
