import Foundation

/// Mutable demo order state held by `DemoOrdersRepository`.
struct DemoOrderRecord: Sendable, Equatable {
    let number: Int
    let customerName: String
    let placedDate: Date
    let timeLabel: String
    let dayGroupLabel: String
    var lines: [OrderLineItem]
    let addressLines: [String]
    let email: String
    var status: OrderTabFilter
    var paidAmount: Double
    var packages: [OrderPackage]

    var name: String { String(number) }

    var total: Double {
        lines.reduce(0) { $0 + $1.amount }
    }

    var isPaid: Bool {
        status != .unpaid
    }

    var itemCount: Int {
        lines.reduce(0) { $0 + $1.quantity }
    }

    var isPartiallyShipped: Bool {
        let hasShipped = lines.contains { $0.deliveredQuantity > 0 }
        let hasRemaining = lines.contains { $0.deliveredQuantity < $0.quantity }
        return hasShipped && hasRemaining
    }

    var stateKey: String {
        switch status {
        case .unpaid: "awaiting_payment"
        case .shipped: "shipped"
        case .closed: "delivered"
        default: isPartiallyShipped ? "partly_fulfilled" : "to_fulfil"
        }
    }

    /// Desktop-aligned fulfilment pill: "To ship", "Partly shipped", "Shipped", or "Delivered".
    var fulfilmentLabel: String {
        switch status {
        case .shipped: "Shipped"
        case .closed: "Delivered"
        default: isPartiallyShipped ? "Partly shipped" : "To ship"
        }
    }

    var itemSummary: String {
        lines.map { line in
            line.quantity > 1 ? "\(line.title) ×\(line.quantity)" : line.title
        }
        .formatted()
    }

    var searchableText: String {
        (["#\(number)", customerName] + lines.flatMap { [$0.title, $0.variantLabel ?? ""] }).joined(separator: " ")
    }
}
