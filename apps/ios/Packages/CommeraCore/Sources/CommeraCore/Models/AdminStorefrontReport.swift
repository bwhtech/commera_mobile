import Foundation

/// Daily visits from `analytics.get_storefront_report`.
struct AdminStorefrontReport: Decodable {
    struct Day: Decodable {
        let label: String
        let sessions: Int
    }

    struct Stats: Decodable {
        let sessions: Change
    }

    struct Change: Decodable {
        let value: Double
        let previous: Double
    }

    let days: [Day]
    let stats: Stats

    enum CodingKeys: String, CodingKey {
        case days = "sessions_by_month"
        case stats
    }
}
