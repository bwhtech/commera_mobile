import Foundation

/// Order screens that can be pushed onto any tab's `NavigationStack`.
enum OrdersRoute: Hashable {
    case detail(orderID: String, isRecordingPayment: Bool = false)
    case ship(orderID: String)
}
