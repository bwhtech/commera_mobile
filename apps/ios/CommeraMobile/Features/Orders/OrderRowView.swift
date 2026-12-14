import CommeraCore
import SwiftUI

/// One Orders list row (`.order-row`): number + time and total, customer · item count, then
/// payment and fulfilment pills.
struct OrderRowView: View {
    let order: OrderListItem
    /// Time for date sorts, day for `Highest total`.
    let caption: String

    var body: some View {
        VStack(alignment: .leading, spacing: 9) {
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text(order.displayNumber)
                    .font(.headline.weight(.bold))
                    .tracking(-0.5)
                    .foregroundStyle(CommeraTheme.Colors.ink)

                if !caption.isEmpty {
                    Text(caption)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .lineLimit(1)
                }

                Spacer(minLength: CommeraTheme.Spacing.sm)

                Text(order.grandTotal, format: .currency(code: order.currency))
                    .font(.headline.weight(.bold))
                    .tracking(-0.4)
                    .monospacedDigit()
                    .foregroundStyle(CommeraTheme.Colors.ink)
            }

            HStack(spacing: 6) {
                Text(order.customerName)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .lineLimit(1)
                Text(verbatim: "·")
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
                Text("^[\(order.itemCount) item](inflect: true)")
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .fixedSize()
            }
            .font(.body)

            OrderStatusPillsView(
                isPaid: order.isPaid,
                paymentLabel: order.paymentLabel,
                tabStatus: order.tabStatus,
                fulfilmentStateKey: order.fulfilmentStateKey,
                fulfilmentLabel: order.fulfilmentLabel
            )
        }
        .padding(.vertical, 17)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    OrderRowView(
        order: OrderListItem(
            name: "1048",
            customerName: "Olivia Bennett",
            placedDate: .now,
            timeLabel: "9:38 AM",
            grandTotal: 176,
            currency: "USD",
            itemCount: 3,
            isPaid: true,
            paymentLabel: "Paid",
            fulfilmentStateKey: "to_fulfil",
            fulfilmentLabel: "Unfulfilled",
            tabStatus: .toShip
        ),
        caption: "9:38 AM"
    )
    .padding(.horizontal, 20)
}
