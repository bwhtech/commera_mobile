import Foundation

/// Order queue row returned by `GET orders.get_orders`.
public struct OrderSummary: Codable, Sendable, Equatable, Identifiable {
    public let name: String
    public let customerName: String
    public let creation: String
    public let grandTotal: Double
    public let currency: String
    public let itemCount: Int
    public let paymentState: OrderPaymentState
    public let fulfilmentStage: OrderFulfilmentStage

    public var id: String { name }

    enum CodingKeys: String, CodingKey {
        case name
        case customerName = "customer_name"
        case creation
        case grandTotal = "grand_total"
        case currency
        case itemCount = "item_count"
        case paymentState = "payment_state"
        case fulfilmentStage = "fulfilment_stage"
    }

    public init(
        name: String,
        customerName: String,
        creation: String,
        grandTotal: Double,
        currency: String,
        itemCount: Int,
        paymentState: OrderPaymentState,
        fulfilmentStage: OrderFulfilmentStage
    ) {
        self.name = name
        self.customerName = customerName
        self.creation = creation
        self.grandTotal = grandTotal
        self.currency = currency
        self.itemCount = itemCount
        self.paymentState = paymentState
        self.fulfilmentStage = fulfilmentStage
    }
}
