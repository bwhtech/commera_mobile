import Foundation

/// One line item and quantity selected for a shipment package (`fulfilment.fulfil_items`).
public struct OrderShipmentPick: Sendable, Equatable, Hashable {
    public let lineID: String
    public let quantity: Int

    public init(lineID: String, quantity: Int) {
        self.lineID = lineID
        self.quantity = quantity
    }
}
