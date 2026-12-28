import CommeraCore
import SwiftUI

/// Order detail / Ship order heading: large `#1048`, muted placed date, status pills beneath.
struct OrderHeaderView: View {
    let order: OrderDetail

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline, spacing: CommeraTheme.Spacing.md) {
                Text(order.displayNumber)
                    .font(.largeTitle.weight(.bold))
                    .tracking(-1.2)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .accessibilityAddTraits(.isHeader)

                Spacer(minLength: CommeraTheme.Spacing.sm)

                Text(order.placedDateLabel)
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .multilineTextAlignment(.trailing)
            }

            HStack {
                OrderStatusPillsView(
                    isPaid: order.isPaid,
                    paymentLabel: order.paymentLabel,
                    tabStatus: order.tabStatus,
                    fulfilmentStateKey: order.fulfilmentStateKey,
                    fulfilmentLabel: order.fulfilmentLabel
                )
                Spacer(minLength: CommeraTheme.Spacing.sm)
                Text(order.grandTotal, format: .currency(code: order.currency))
                    .font(.title3.bold())
                    .monospacedDigit()
                    .foregroundStyle(CommeraTheme.Colors.ink)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

#Preview {
    OrderHeaderView(order: OrderPreviewData.detail)
        .padding()
        .background(CommeraTheme.Colors.surface)
}
