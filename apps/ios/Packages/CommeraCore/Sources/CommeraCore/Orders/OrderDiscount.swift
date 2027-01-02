/// One discount taken off an order, such as `Discount · SAVE10`.
public struct OrderDiscount: Sendable, Equatable, Hashable {
    public let title: String
    public let amount: Double

    public init(title: String, amount: Double) {
        self.title = title
        self.amount = amount
    }
}
