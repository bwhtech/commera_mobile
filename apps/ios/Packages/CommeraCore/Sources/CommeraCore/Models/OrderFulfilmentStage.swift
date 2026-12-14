import Foundation

/// Fulfilment stage values emitted by `orders.get_orders`.
public enum OrderFulfilmentStage: String, Codable, Sendable, Equatable, CaseIterable {
    case toFulfil = "to_fulfil"
    case awaitingPayment = "awaiting_payment"
    case processing
    case shipped
    case delivered
    case closed
    case cancelled
    case returned
}
