import CommeraCore
import Foundation

/// The single primary action pinned to the bottom of the order detail screen.
enum OrderDetailAction: Equatable {
    case confirm
    case markPaid
    case ship
    case done

    init(order: OrderDetail) {
        if order.needsConfirmation {
            self = .confirm
        } else if order.isCOD && order.canShip {
            self = .ship
        } else if order.canMarkPaid {
            self = .markPaid
        } else if order.canShip {
            self = .ship
        } else {
            self = .done
        }
    }

    var title: String {
        switch self {
        case .confirm: "Confirm order"
        case .markPaid: "Mark as paid"
        case .ship: "Ship order"
        case .done: "Done"
        }
    }
}
