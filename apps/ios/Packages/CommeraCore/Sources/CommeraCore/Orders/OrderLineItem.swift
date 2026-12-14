import Foundation

/// One ordered line inside `orders.get_order`:
/// `{ so_detail, item_code, title, item_name, option, size, qty, delivered_qty, rate, amount, image }`.
public struct OrderLineItem: Decodable, Sendable, Equatable, Hashable, Identifiable {
    public let id: String
    public let itemCode: String
    public let title: String
    public let variantLabel: String?
    public let imagePath: String?
    public let swatchHex: String?
    public let quantity: Int
    public let deliveredQuantity: Int
    public let rate: Double
    public let amount: Double

    public init(
        id: String,
        itemCode: String,
        title: String,
        variantLabel: String?,
        imagePath: String? = nil,
        swatchHex: String? = nil,
        quantity: Int,
        deliveredQuantity: Int = 0,
        rate: Double,
        amount: Double
    ) {
        self.id = id
        self.itemCode = itemCode
        self.title = title
        self.variantLabel = variantLabel
        self.imagePath = imagePath
        self.swatchHex = swatchHex
        self.quantity = quantity
        self.deliveredQuantity = deliveredQuantity
        self.rate = rate
        self.amount = amount
    }

    enum CodingKeys: String, CodingKey {
        case soDetail = "so_detail"
        case itemCode = "item_code"
        case title
        case itemName = "item_name"
        case option
        case size
        case qty
        case deliveredQty = "delivered_qty"
        case rate
        case amount
        case image
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let itemCode = container.lossyNonEmptyString(forKey: .itemCode) ?? ""
        let variantParts = [
            container.lossyNonEmptyString(forKey: .option),
            container.lossyNonEmptyString(forKey: .size)
        ]
        .compactMap { $0 }
        .filter { !CatalogDefaults.isPlaceholder($0) }

        self.init(
            id: container.lossyNonEmptyString(forKey: .soDetail) ?? itemCode,
            itemCode: itemCode,
            title: container.lossyNonEmptyString(forKey: .title)
                ?? container.lossyNonEmptyString(forKey: .itemName)
                ?? itemCode,
            variantLabel: variantParts.isEmpty ? nil : variantParts.joined(separator: " · "),
            imagePath: container.lossyNonEmptyString(forKey: .image),
            quantity: container.lossyInt(forKey: .qty),
            deliveredQuantity: container.lossyInt(forKey: .deliveredQty),
            rate: container.lossyDouble(forKey: .rate),
            amount: container.lossyDouble(forKey: .amount)
        )
    }
}
