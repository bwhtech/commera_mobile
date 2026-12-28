import Foundation

/// Today's numbers the app leaves for the Home Screen widget, which cannot sign in to the store itself.
public struct SalesSnapshot: Codable, Sendable, Equatable {
    public let salesToday: Double
    public let currency: String
    public let ordersToShip: Int
    public let updatedAt: Date

    private static let key = "commera.salesSnapshot.v1"
    private static var defaults: UserDefaults? { UserDefaults(suiteName: "group.app.commera.mobile") }

    public init(salesToday: Double, currency: String, ordersToShip: Int, updatedAt: Date = .now) {
        self.salesToday = salesToday
        self.currency = currency
        self.ordersToShip = ordersToShip
        self.updatedAt = updatedAt
    }

    public init?(_ metrics: HomeMetricsPayload) {
        guard let salesToday = metrics.salesToday else { return nil }
        self.init(salesToday: salesToday, currency: metrics.currency, ordersToShip: metrics.attention.ordersToShip)
    }

    public static func load() -> SalesSnapshot? {
        defaults?.data(forKey: key).flatMap { try? JSONDecoder().decode(SalesSnapshot.self, from: $0) }
    }

    public static func save(_ snapshot: SalesSnapshot?) {
        defaults?.set(snapshot.flatMap { try? JSONEncoder().encode($0) }, forKey: key)
    }
}
