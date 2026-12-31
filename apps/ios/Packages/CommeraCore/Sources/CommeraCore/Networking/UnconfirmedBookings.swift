import Foundation

/// Remembers bookings until they are confirmed, so a retry after a lost reply cannot book them twice.
actor UnconfirmedBookings {
    static let shared = UnconfirmedBookings()

    private var requestKeys: [String: String] = [:]
    /// Packages an order had before a shipment whose reply has not arrived.
    private var packageCounts: [String: Int] = [:]

    func requestKey(for booking: String) -> CommeraJSONValue {
        let key = requestKeys[booking] ?? UUID().uuidString
        requestKeys[booking] = key
        return .string(key)
    }

    func confirm(_ booking: String) {
        requestKeys[booking] = nil
    }

    func startShipment(of orderID: String, packageCount: Int) {
        packageCounts[orderID] = packageCount
    }

    @discardableResult
    func endShipment(of orderID: String) -> Int? {
        packageCounts.removeValue(forKey: orderID)
    }
}
