import Foundation

/// One row in the Notifications sheet, deep-linking to an order or a SKU.
public struct MerchantNotification: Codable, Sendable, Equatable, Hashable, Identifiable {
    public let id: String
    public let kind: MerchantNotificationKind
    public let title: String
    public let subtitle: String
    public let targetOrderID: String?
    public let targetSKUCode: String?
    public var isUnread: Bool

    public init(
        id: String,
        kind: MerchantNotificationKind,
        title: String,
        subtitle: String,
        targetOrderID: String? = nil,
        targetSKUCode: String? = nil,
        isUnread: Bool = true
    ) {
        self.id = id
        self.kind = kind
        self.title = title
        self.subtitle = subtitle
        self.targetOrderID = targetOrderID
        self.targetSKUCode = targetSKUCode
        self.isUnread = isUnread
    }

    enum CodingKeys: String, CodingKey {
        case id
        case kind
        case title
        case subtitle
        case targetOrderID = "target_order_id"
        case targetSKUCode = "target_sku_code"
        case isUnread = "is_unread"
    }

    /// Notification for the newest order in a list.
    public static func newOrder(_ order: OrderListItem, isUnread: Bool = true) -> MerchantNotification {
        MerchantNotification(
            id: "order-\(order.id)",
            kind: .newOrder,
            title: "New order \(order.displayNumber)",
            subtitle: "\(order.customerName) · \(order.grandTotal.formatted(.currency(code: order.currency)))",
            targetOrderID: order.id,
            isUnread: isUnread
        )
    }

    /// Notification for a size running low.
    public static func lowStock(_ sku: FlatInventorySKU, isUnread: Bool = true) -> MerchantNotification {
        MerchantNotification(
            id: "stock-\(sku.itemCode)",
            kind: .lowStock,
            title: "\(sku.productTitle) low stock",
            subtitle: "\(sku.variantSubtitle) · \(sku.stock) in stock",
            targetSKUCode: sku.itemCode,
            isUnread: isUnread
        )
    }

    /// Notification for an upcoming payout.
    public static func payout(_ summary: PayoutSummary, isUnread: Bool = false) -> MerchantNotification {
        MerchantNotification(
            id: "payout-\(summary.scheduledDateLabel)",
            kind: .payout,
            title: "Payout scheduled",
            subtitle: "\(summary.amount.formatted(.currency(code: summary.currency))) · \(summary.scheduledDateLabel)",
            isUnread: isUnread
        )
    }
}
