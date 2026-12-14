import CommeraCore
import Foundation

/// A run of orders under one day header (`Today`, `Yesterday`, ...). `label` is `nil` when the
/// list is sorted by total and day headers are hidden.
struct OrderDayGroup: Identifiable {
    let label: String?
    var orders: [OrderListItem]

    var id: String {
        orders.first?.id ?? label ?? "empty"
    }
}
