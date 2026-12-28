import CommeraCore
import SwiftUI

/// `Items (N)` / `To ship (N)` card listing order lines.
struct OrderItemsCard: View {
    let title: String
    let items: [OrderLineItem]
    let currency: String

    var body: some View {
        OrderPanel(spacing: 6) {
            Text(title)
                .font(.title3.bold())
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            ForEach(items) { item in
                OrderLineItemRowView(item: item, currency: currency)
            }
        }
    }
}

#Preview {
    OrderItemsCard(
        title: "Items (3)",
        items: OrderPreviewData.detail.items,
        currency: "USD"
    )
    .padding()
    .background(CommeraTheme.Colors.paper)
    .environment(AppSessionStore())
}
