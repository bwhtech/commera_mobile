import SwiftUI

/// Payment + fulfilment pills for orders that left the normal flow (`Cancelled`, `Returned`).
struct OrderStatusPillsView: View {
    let isPaid: Bool
    let paymentLabel: String
    let fulfilmentStateKey: String
    let fulfilmentLabel: String

    var body: some View {
        HStack(spacing: 7) {
            StatusPillView(text: paymentLabel, tone: isPaid ? .green : .gray)
            StatusPillView(text: fulfilmentLabel, tone: fulfilmentStateKey == "cancelled" ? .red : .gray)
        }
    }
}

#Preview {
    OrderStatusPillsView(isPaid: true, paymentLabel: "Paid", fulfilmentStateKey: "cancelled", fulfilmentLabel: "Cancelled")
        .padding()
}
