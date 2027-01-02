import Foundation

/// One shipment (non-return Delivery Note) inside `orders.get_order.packages`:
/// `{ id, no, status, held?, lines?, tracking{courier, number, url}?, fulfilled_at?, delivered_at? }`.
public struct OrderPackage: Decodable, Sendable, Equatable, Hashable, Identifiable {
    public let deliveryNote: String
    public let packageNumber: Int
    /// `in_progress`, `fulfilled` or `delivered`.
    public let status: String
    public let isHeld: Bool
    public let lines: [OrderPackageLine]
    public let courier: String?
    public let trackingNumber: String?
    public let trackingURL: String?
    public let fulfilledAt: Date?
    public let deliveredAt: Date?

    public var id: String { deliveryNote }

    public init(
        deliveryNote: String,
        packageNumber: Int,
        status: String,
        isHeld: Bool = false,
        lines: [OrderPackageLine] = [],
        courier: String? = nil,
        trackingNumber: String? = nil,
        trackingURL: String? = nil,
        fulfilledAt: Date? = nil,
        deliveredAt: Date? = nil
    ) {
        self.deliveryNote = deliveryNote
        self.packageNumber = packageNumber
        self.status = status
        self.isHeld = isHeld
        self.lines = lines
        self.courier = courier
        self.trackingNumber = trackingNumber
        self.trackingURL = trackingURL
        self.fulfilledAt = fulfilledAt
        self.deliveredAt = deliveredAt
    }

    enum CodingKeys: String, CodingKey {
        case id
        case no
        case status
        case held
        case lines
        case tracking
        case fulfilledAt = "fulfilled_at"
        case deliveredAt = "delivered_at"
    }

    enum TrackingKeys: String, CodingKey {
        case courier
        case number
        case url
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        let tracking = try? container.nestedContainer(keyedBy: TrackingKeys.self, forKey: .tracking)
        let isHeld: Bool
        if let heldBool = try? container.decodeIfPresent(Bool.self, forKey: .held) {
            isHeld = heldBool
        } else if let heldDict = try? container.decodeIfPresent([String: CommeraJSONValue].self, forKey: .held) {
            isHeld = !heldDict.isEmpty
        } else {
            isHeld = false
        }
        self.init(
            deliveryNote: try container.lossyString(forKey: .id),
            packageNumber: container.lossyInt(forKey: .no, default: 1),
            status: container.lossyNonEmptyString(forKey: .status) ?? "fulfilled",
            isHeld: isHeld,
            lines: (try? container.decodeIfPresent([OrderPackageLine].self, forKey: .lines)) ?? [],
            courier: tracking?.lossyNonEmptyString(forKey: .courier),
            trackingNumber: tracking?.lossyNonEmptyString(forKey: .number),
            trackingURL: tracking?.lossyNonEmptyString(forKey: .url),
            fulfilledAt: CommeraDateParser.parse(container.lossyStringIfPresent(forKey: .fulfilledAt)),
            deliveredAt: CommeraDateParser.parse(container.lossyStringIfPresent(forKey: .deliveredAt))
        )
    }

    public func statusLabel(_ wording: OrderWording) -> String {
        if isHeld { return "On hold" }
        switch status {
        case "in_progress": return "Packing"
        case "delivered": return wording.delivered
        default: return wording.shipped
        }
    }

    public var isShipped: Bool {
        status != "in_progress"
    }

    public var canMarkDelivered: Bool {
        status == "fulfilled" && !isHeld
    }

    public var unitCount: Int {
        lines.reduce(0) { $0 + $1.quantity }
    }
}
