import CommeraCore
import SwiftUI

/// `Items (N)` / `To ship (N)` card listing order lines, with an optional status badge.
struct OrderItemsCard: View {
    let title: String
    let items: [OrderLineItem]
    let currency: String
    var statusText: String? = nil
    var statusTone: StatusPillTone = .gold

    var body: some View {
        OrderPanel(spacing: 6) {
            HStack(alignment: .center, spacing: CommeraTheme.Spacing.sm) {
                Text(title)
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .accessibilityAddTraits(.isHeader)

                Spacer(minLength: CommeraTheme.Spacing.sm)

                if let statusText {
                    StatusPillView(text: statusText, tone: statusTone)
                }
            }

            ForEach(items) { item in
                if item.id != items.first?.id {
                    OrderHairlineDivider()
                }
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
    .background(CommeraTheme.Colors.surface)
    .environment(AppSessionStore())
}
