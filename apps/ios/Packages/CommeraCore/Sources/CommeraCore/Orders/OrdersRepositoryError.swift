import Foundation

/// Domain errors raised by orders repositories before or instead of a server round trip.
public enum OrdersRepositoryError: Error, Sendable, Equatable {
    case orderNotFound(String)
    case alreadyPaid
    case invalidAmount
    case nothingToShip
    case shipmentWentThrough
    case missingDeliveryNote

    public var userMessage: String {
        switch self {
        case .orderNotFound(let name): "Order \(name) could not be found."
        case .alreadyPaid: "This order is already paid in full."
        case .invalidAmount: "Enter an amount above zero."
        case .nothingToShip: "This order has nothing left to ship."
        case .shipmentWentThrough: "Your last shipment went through. Check the order before shipping more."
        case .missingDeliveryNote: "The store shipped the order but did not return its package."
        }
    }
}
