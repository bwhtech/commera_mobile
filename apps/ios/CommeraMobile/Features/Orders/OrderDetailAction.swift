import CommeraCore
import Foundation

/// The single primary action pinned to the bottom of the order detail screen.
enum OrderDetailAction: Equatable {
    case confirm
    case markPaid
    case ship
    case markDelivered(OrderPackage)
    case done

    init(order: OrderDetail) {
        let deliverablePackages = order.packages.filter(\.canMarkDelivered)
        if order.needsConfirmation {
            self = .confirm
        } else if order.isCOD && order.canShip {
            self = .ship
        } else if order.canMarkPaid && !order.isCOD {
            self = .markPaid
        } else if order.canShip {
            self = .ship
        } else if deliverablePackages.count == 1, let package = deliverablePackages.first {
            self = .markDelivered(package)
        } else if order.canMarkPaid {
            self = .markPaid
        } else {
            self = .done
        }
    }

    func title(for order: OrderDetail) -> String {
        switch self {
        case .confirm: "Confirm order"
        case .markPaid: "Mark as paid"
        case .ship: "\(order.wording.verb) \(order.packages.isEmpty ? "order" : "remaining")"
        case .markDelivered: order.wording.markDelivered
        case .done: "Done"
        }
    }
}
