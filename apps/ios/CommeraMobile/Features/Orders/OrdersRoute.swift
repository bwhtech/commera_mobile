import Foundation

/// Navigation destinations pushed onto the Orders tab's `NavigationStack`.
enum OrdersRoute: Hashable {
    case detail(orderID: String)
    case ship(orderID: String)
}
