import Foundation

/// One order's detail screen. Decodes live `orders.get_order`:
/// `{ name, customer, email, phone, placed_on, placed_at, status, state, currency, grand_total, is_cod,
///    payment_state, paid_amount, can_record_payment, shipping_address, can_fulfil, items, packages, ... }`.
public struct OrderDetail: Decodable, Sendable, Equatable, Identifiable {
    public let name: String
    public let displayNumber: String
    public let customerName: String
    public let email: String?
    public let phone: String?
    public let placedDate: Date?
    public let placedDateLabel: String
    public let grandTotal: Double
    public let paidAmount: Double
    public let currency: String
    public let isPaid: Bool
    public let isCOD: Bool
    public let paymentStateKey: String
    public let paymentLabel: String
    public let fulfilmentStateKey: String
    public let fulfilmentLabel: String
    public let tabStatus: OrderTabFilter
    public let shippingAddressLines: [String]
    public let items: [OrderLineItem]
    public let packages: [OrderPackage]
    public let canMarkPaid: Bool
    public let canShip: Bool
    public let discounts: [OrderDiscount]
    public let wording: OrderWording

    public var id: String { name }

    public init(
        name: String,
        displayNumber: String? = nil,
        customerName: String,
        email: String? = nil,
        phone: String? = nil,
        placedDate: Date?,
        placedDateLabel: String? = nil,
        grandTotal: Double,
        paidAmount: Double = 0,
        currency: String,
        isPaid: Bool,
        isCOD: Bool = false,
        paymentStateKey: String? = nil,
        paymentLabel: String,
        fulfilmentStateKey: String,
        fulfilmentLabel: String,
        tabStatus: OrderTabFilter,
        shippingAddressLines: [String],
        items: [OrderLineItem],
        packages: [OrderPackage],
        canMarkPaid: Bool,
        canShip: Bool,
        discounts: [OrderDiscount] = [],
        wording: OrderWording = .delivery
    ) {
        self.name = name
        self.displayNumber = displayNumber ?? OrderNumberFormatter.displayNumber(for: name)
        self.customerName = customerName
        self.email = email
        self.phone = phone
        self.placedDate = placedDate
        self.placedDateLabel = placedDateLabel ?? Self.makePlacedDateLabel(placedDate)
        self.grandTotal = grandTotal
        self.paidAmount = paidAmount
        self.currency = currency
        self.isPaid = isPaid
        self.isCOD = isCOD
        self.paymentStateKey = paymentStateKey ?? (isPaid ? "paid" : "pending")
        self.paymentLabel = paymentLabel
        self.fulfilmentStateKey = fulfilmentStateKey
        self.fulfilmentLabel = fulfilmentLabel
        self.tabStatus = tabStatus
        self.shippingAddressLines = shippingAddressLines
        self.items = items
        self.packages = packages
        self.canMarkPaid = canMarkPaid
        self.canShip = canShip
        self.discounts = discounts
        self.wording = wording
    }

    enum CodingKeys: String, CodingKey {
        case name
        case customer
        case email
        case phone
        case placedOn = "placed_on"
        case placedAt = "placed_at"
        case status
        case state
        case currency
        case grandTotal = "grand_total"
        case payableTotal = "payable_total"
        case isCOD = "is_cod"
        case paymentState = "payment_state"
        case paidAmount = "paid_amount"
        case canRecordPayment = "can_record_payment"
        case shippingAddress = "shipping_address"
        case canFulfil = "can_fulfil"
        case items
        case packages
        case isStorePickup = "is_store_pickup"
        case pickupStore = "pickup_store"
        case orderDiscounts = "order_discounts"
        case shippingDiscounts = "shipping_discounts"
    }

    private struct PickupStore: Decodable {
        let title: String?
        let lines: [String]?
    }

    private struct DiscountRow: Decodable {
        let label: String?
        let amount: Double?

        func discount(titled title: String) -> OrderDiscount {
            OrderDiscount(title: [title, label].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "), amount: amount ?? 0)
        }
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let state = (try? container.decodeIfPresent(AdminStateLabel.self, forKey: .state))
            ?? AdminStateLabel(key: "to_fulfil", label: container.lossyNonEmptyString(forKey: .status) ?? "To ship")
        let payment = (try? container.decodeIfPresent(AdminStateLabel.self, forKey: .paymentState))
            ?? AdminStateLabel(key: "pending", label: "Payment pending")
        let placedDate = CommeraDateParser.parse(container.lossyStringIfPresent(forKey: .placedAt))
            ?? CommeraDateParser.parse(container.lossyStringIfPresent(forKey: .placedOn))
        let isPaid = OrderPaymentKey.isPaid(payment.key)
        let canRecordPayment = container.lossyBool(forKey: .canRecordPayment)
        let wording: OrderWording = container.lossyBool(forKey: .isStorePickup) ? .pickup : .delivery
        let pickupStore = (try? container.decodeIfPresent(PickupStore.self, forKey: .pickupStore)) ?? nil
        let address = wording == .pickup
            ? ([pickupStore?.title].compactMap { $0 } + (pickupStore?.lines ?? [])).joined(separator: "\n")
            : container.lossyNonEmptyString(forKey: .shippingAddress) ?? ""
        let orderDiscounts = (try? container.decodeIfPresent([DiscountRow].self, forKey: .orderDiscounts)) ?? []
        let shippingDiscounts = (try? container.decodeIfPresent([DiscountRow].self, forKey: .shippingDiscounts)) ?? []
        let addressLines = address
            .split(whereSeparator: \.isNewline)
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }

        self.init(
            name: try container.lossyString(forKey: .name),
            customerName: container.lossyNonEmptyString(forKey: .customer) ?? "Guest",
            email: container.lossyNonEmptyString(forKey: .email),
            phone: container.lossyNonEmptyString(forKey: .phone),
            placedDate: placedDate,
            grandTotal: container.lossyDoubleIfPresent(forKey: .payableTotal) ?? container.lossyDouble(forKey: .grandTotal),
            paidAmount: container.lossyDouble(forKey: .paidAmount),
            currency: container.lossyNonEmptyString(forKey: .currency) ?? "USD",
            isPaid: isPaid,
            isCOD: container.lossyBool(forKey: .isCOD),
            paymentStateKey: payment.key,
            paymentLabel: OrderPaymentKey.pillLabel(key: payment.key, fallback: payment.label, wording: wording),
            fulfilmentStateKey: state.key,
            fulfilmentLabel: state.fulfilmentLabel,
            tabStatus: OrderTabFilter.resolve(stateKey: state.key, paymentKey: payment.key),
            shippingAddressLines: addressLines,
            items: (try? container.decodeIfPresent([OrderLineItem].self, forKey: .items)) ?? [],
            packages: (try? container.decodeIfPresent([OrderPackage].self, forKey: .packages)) ?? [],
            canMarkPaid: canRecordPayment && Self.unpaidKeys.contains(payment.key) && state.key != "cancelled",
            canShip: container.lossyBool(forKey: .canFulfil),
            discounts: orderDiscounts.map { $0.discount(titled: "Discount") } + shippingDiscounts.map { $0.discount(titled: "Shipping discount") },
            wording: wording
        )
    }

    static let unpaidKeys: Set<String> = ["pending", "partially_paid", "cod"]

    /// Outstanding balance, used as the default amount when marking the order paid.
    public var amountDue: Double {
        max(0, grandTotal - paidAmount)
    }

    /// True while the order still waits for the owner to confirm it (draft Sales Order).
    public var needsConfirmation: Bool {
        fulfilmentStateKey == "confirmation_pending"
    }

    public var itemCount: Int {
        items.reduce(0) { $0 + $1.quantity }
    }

    /// Courier of the most recent shipped package.
    public var carrier: String? {
        packages.last { $0.courier != nil }?.courier
    }

    /// Tracking number of the most recent shipped package.
    public var trackingNumber: String? {
        packages.last { $0.trackingNumber != nil }?.trackingNumber
    }

    static func makePlacedDateLabel(_ date: Date?) -> String {
        guard let date else { return "" }
        let day = CommeraDateParser.dayGroupLabel(for: date)
        let calendar = Calendar.current
        let hasTime = calendar.component(.hour, from: date) != 0 || calendar.component(.minute, from: date) != 0
        return hasTime ? "\(day), \(CommeraDateParser.timeLabel(for: date))" : day
    }
}
