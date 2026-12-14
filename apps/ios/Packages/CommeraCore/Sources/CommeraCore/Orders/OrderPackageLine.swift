import Foundation

/// One line item allocated to a shipment package (`orders.get_order.packages[].lines[]`):
/// `{ dn_detail, so_detail, item_code, qty, rate, amount }`.
public struct OrderPackageLine: Decodable, Sendable, Equatable, Hashable, Identifiable {
    public let id: String
    public let soDetail: String?
    public let itemCode: String
    public let quantity: Int
    public let rate: Double
    public let amount: Double

    public init(
        id: String,
        soDetail: String?,
        itemCode: String,
        quantity: Int,
        rate: Double,
        amount: Double
    ) {
        self.id = id
        self.soDetail = soDetail
        self.itemCode = itemCode
        self.quantity = quantity
        self.rate = rate
        self.amount = amount
    }

    enum CodingKeys: String, CodingKey {
        case dnDetail = "dn_detail"
        case soDetail = "so_detail"
        case itemCode = "item_code"
        case qty
        case rate
        case amount
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let itemCode = container.lossyNonEmptyString(forKey: .itemCode) ?? ""
        let soDetail = container.lossyNonEmptyString(forKey: .soDetail)
        let id = container.lossyNonEmptyString(forKey: .dnDetail) ?? soDetail ?? itemCode
        self.init(
            id: id,
            soDetail: soDetail,
            itemCode: itemCode,
            quantity: container.lossyInt(forKey: .qty),
            rate: container.lossyDouble(forKey: .rate),
            amount: container.lossyDouble(forKey: .amount)
        )
    }
}
