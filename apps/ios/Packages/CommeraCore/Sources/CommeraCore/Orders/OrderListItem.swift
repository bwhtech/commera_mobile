import Foundation

/// One Orders list row. Decodes a live `orders.get_orders` row:
/// `{ name, customer, placed_on, status, state{key,label}, payment_state{key,label}, total, currency,
///    item_count, payment_mode, payment_method, deliveries }`.
public struct OrderListItem: Decodable, Sendable, Equatable, Hashable, Identifiable {
    public let id: String
    public let name: String
    public let displayNumber: String
    public let customerName: String
    public let placedDate: Date?
    public let dayGroupLabel: String
    public let timeLabel: String?
    public let grandTotal: Double
    public let currency: String
    public let itemCount: Int
    public let isPaid: Bool
    public let paymentStateKey: String
    public let paymentLabel: String
    public let fulfilmentStateKey: String
    public let fulfilmentLabel: String
    public let tabStatus: OrderTabFilter
    public let paymentMethod: String?
    public let carrier: String?
    public let trackingNumber: String?
    public let itemSummary: String?
    public let imagePath: String?
    public let swatchHex: String?
    public let deliveryNotes: [String]
    public let wording: OrderWording

    public init(
        name: String,
        displayNumber: String? = nil,
        customerName: String,
        placedDate: Date?,
        dayGroupLabel: String? = nil,
        timeLabel: String? = nil,
        grandTotal: Double,
        currency: String,
        itemCount: Int,
        isPaid: Bool,
        paymentStateKey: String? = nil,
        paymentLabel: String,
        fulfilmentStateKey: String,
        fulfilmentLabel: String,
        tabStatus: OrderTabFilter,
        paymentMethod: String? = nil,
        carrier: String? = nil,
        trackingNumber: String? = nil,
        itemSummary: String? = nil,
        imagePath: String? = nil,
        swatchHex: String? = nil,
        deliveryNotes: [String] = [],
        wording: OrderWording = .delivery
    ) {
        self.id = name
        self.name = name
        self.displayNumber = displayNumber ?? OrderNumberFormatter.displayNumber(for: name)
        self.customerName = customerName
        self.placedDate = placedDate
        self.dayGroupLabel = dayGroupLabel ?? CommeraDateParser.dayGroupLabel(for: placedDate)
        self.timeLabel = timeLabel
        self.grandTotal = grandTotal
        self.currency = currency
        self.itemCount = itemCount
        self.isPaid = isPaid
        self.paymentStateKey = paymentStateKey ?? (isPaid ? "paid" : "pending")
        self.paymentLabel = paymentLabel
        self.fulfilmentStateKey = fulfilmentStateKey
        self.fulfilmentLabel = fulfilmentLabel
        self.tabStatus = tabStatus
        self.paymentMethod = paymentMethod
        self.carrier = carrier
        self.trackingNumber = trackingNumber
        self.itemSummary = itemSummary
        self.imagePath = imagePath
        self.swatchHex = swatchHex
        self.deliveryNotes = deliveryNotes
        self.wording = wording
    }

    enum CodingKeys: String, CodingKey {
        case name
        case customer
        case placedOn = "placed_on"
        case status
        case state
        case paymentState = "payment_state"
        case total
        case currency
        case itemCount = "item_count"
        case paymentMethod = "payment_method"
        case deliveries
        case itemSummary = "item_summary"
        case image
        case isStorePickup = "is_store_pickup"
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let name = try container.lossyString(forKey: .name)
        let state = (try? container.decodeIfPresent(AdminStateLabel.self, forKey: .state))
            ?? AdminStateLabel(key: "to_fulfil", label: container.lossyNonEmptyString(forKey: .status) ?? "To ship")
        let payment = (try? container.decodeIfPresent(AdminStateLabel.self, forKey: .paymentState))
            ?? AdminStateLabel(key: "pending", label: "Payment pending")
        let placedDate = CommeraDateParser.parse(container.lossyStringIfPresent(forKey: .placedOn))
        let wording: OrderWording = container.lossyBool(forKey: .isStorePickup) ? .pickup : .delivery
        let isPaid = OrderPaymentKey.isPaid(payment.key)

        self.init(
            name: name,
            customerName: container.lossyNonEmptyString(forKey: .customer) ?? "Guest",
            placedDate: placedDate,
            grandTotal: container.lossyDouble(forKey: .total),
            currency: container.lossyNonEmptyString(forKey: .currency) ?? "USD",
            itemCount: container.lossyInt(forKey: .itemCount),
            isPaid: isPaid,
            paymentStateKey: payment.key,
            paymentLabel: OrderPaymentKey.pillLabel(key: payment.key, fallback: payment.label, wording: wording),
            fulfilmentStateKey: state.key,
            fulfilmentLabel: state.fulfilmentLabel,
            tabStatus: OrderTabFilter.resolve(stateKey: state.key, paymentKey: payment.key),
            paymentMethod: container.lossyNonEmptyString(forKey: .paymentMethod),
            itemSummary: container.lossyNonEmptyString(forKey: .itemSummary),
            imagePath: container.lossyNonEmptyString(forKey: .image),
            deliveryNotes: container.lossyStringArray(forKey: .deliveries),
            wording: wording
        )
    }

    public var isReadyToShip: Bool {
        fulfilmentStateKey == "to_fulfil" || fulfilmentStateKey == "partly_fulfilled"
    }

    /// True once the order left the store (prototype blue fulfilment pill).
    public var isShippedOrClosed: Bool {
        tabStatus == .shipped || tabStatus == .closed
    }

    /// Text the Orders search box matches against.
    public var searchableText: String {
        [displayNumber, name, customerName, itemSummary ?? ""].joined(separator: " ")
    }
}
