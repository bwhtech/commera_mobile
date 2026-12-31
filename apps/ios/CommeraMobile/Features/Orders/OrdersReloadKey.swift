import CommeraCore
import Foundation

/// Identity of one Orders list fetch: the active store plus everything the query asks for.
/// The list reloads whenever this changes, and again each time the screen reappears.
struct OrdersReloadKey: Hashable {
    let storeOrigin: String
    let query: OrderListQuery
    let token: Int
    let reconnects: Int
}
