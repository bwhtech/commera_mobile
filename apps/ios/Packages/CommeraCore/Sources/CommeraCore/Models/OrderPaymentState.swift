import Foundation

/// Payment state values emitted by `orders.get_orders`.
public enum OrderPaymentState: String, Codable, Sendable, Equatable, CaseIterable {
    case paid
    case cod
    case pending
    case partiallyPaid = "partially_paid"
    case notCharged = "not_charged"
    case refunded
    case partiallyRefunded = "partially_refunded"
}
