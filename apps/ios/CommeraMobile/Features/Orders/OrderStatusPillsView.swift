import CommeraCore
import SwiftUI

/// Payment + fulfilment pills shared by the Orders list, order detail and Ship order screens,
/// aligned with Commera desktop status wording (`To ship`, `Packing`, `Partly shipped`, `Shipped`,
/// `Delivered`, `Cancelled`, `Returned`).
struct OrderStatusPillsView: View {
    let isPaid: Bool
    let paymentLabel: String
    let tabStatus: OrderTabFilter
    var fulfilmentStateKey: String? = nil
    var fulfilmentLabel: String? = nil

    var body: some View {
        HStack(spacing: 7) {
            StatusPillView(text: paymentLabel, tone: isPaid ? .green : .gray)
            StatusPillView(text: fulfilmentText, tone: fulfilmentTone)
        }
    }

    private var fulfilmentText: String {
        switch fulfilmentStateKey {
        case "confirmation_pending": return "Confirmation pending"
        case "partly_fulfilled", "partially_fulfilled": return "Partly shipped"
        case "processing", "in_progress": return "Packing"
        case "delivered", "closed": return "Delivered"
        case "shipped", "fulfilled": return "Shipped"
        case "cancelled": return "Cancelled"
        case "returned": return "Returned"
        case "to_fulfil", "unfulfilled", "awaiting_payment": return "To ship"
        default:
            switch tabStatus {
            case .shipped: return "Shipped"
            case .closed: return "Delivered"
            default: return "To ship"
            }
        }
    }

    private var fulfilmentTone: StatusPillTone {
        switch fulfilmentStateKey {
        case "delivered", "closed": return .green
        case "shipped", "fulfilled", "processing", "in_progress": return .blue
        case "cancelled": return .red
        case "returned": return .gray
        case "partly_fulfilled", "partially_fulfilled", "confirmation_pending", "to_fulfil", "unfulfilled", "awaiting_payment":
            return .gold
        default:
            switch tabStatus {
            case .shipped: return .blue
            case .closed: return .green
            default: return .gold
            }
        }
    }
}

#Preview {
    VStack(alignment: .leading, spacing: 12) {
        OrderStatusPillsView(isPaid: true, paymentLabel: "Paid", tabStatus: .toShip)
        OrderStatusPillsView(isPaid: true, paymentLabel: "Paid", tabStatus: .shipped)
        OrderStatusPillsView(isPaid: false, paymentLabel: "Unpaid", tabStatus: .unpaid)
        OrderStatusPillsView(isPaid: true, paymentLabel: "Paid", tabStatus: .closed)
    }
    .padding()
}
