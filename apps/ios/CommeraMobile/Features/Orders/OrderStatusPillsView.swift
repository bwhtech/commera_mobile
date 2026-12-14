import CommeraCore
import SwiftUI

/// Payment + fulfilment pills shared by the Orders list, order detail and Ship order screens:
/// `● Paid` (green) or `● Unpaid` (gray), then `○ Unfulfilled` (gold) or `● Shipped` / `● Closed` (blue).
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
        case "partly_fulfilled": return "Partly shipped"
        case "processing": return "Packing"
        case "delivered": return "Delivered"
        case "shipped": return "Shipped"
        case "cancelled": return "Cancelled"
        case "returned": return "Returned"
        default:
            switch tabStatus {
            case .shipped: return "Shipped"
            case .closed: return "Closed"
            default: return "Unfulfilled"
            }
        }
    }

    private var fulfilmentTone: StatusPillTone {
        switch fulfilmentStateKey {
        case "delivered": return .green
        case "shipped", "processing": return .blue
        case "cancelled", "returned": return .red
        case "partly_fulfilled": return .gold
        default:
            return tabStatus == .shipped || tabStatus == .closed ? .blue : .gold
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
