import CommeraCore
import SwiftUI

/// Top of the order and shipping screens: when, who and how much, then how far along the order is.
struct OrderSummaryView: View {
    let order: OrderDetail

    var body: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xs) {
            Text(order.placedDateLabel)
                .font(.body)
                .foregroundStyle(CommeraTheme.Colors.sub)

            AdaptiveRow(spacing: CommeraTheme.Spacing.md) {
                Text(order.customerName)
                    .font(.largeTitle.bold())
                    .kerning(-0.6)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityAddTraits(.isHeader)
                Text(order.grandTotal, format: .currency(code: order.currency))
                    .font(.title2.bold())
                    .monospacedDigit()
            }
            .foregroundStyle(CommeraTheme.Colors.ink)

            if ["cancelled", "returned"].contains(order.fulfilmentStateKey) {
                OrderStatusPillsView(
                    isPaid: order.isPaid,
                    paymentLabel: order.paymentLabel,
                    fulfilmentStateKey: order.fulfilmentStateKey,
                    fulfilmentLabel: order.fulfilmentLabel
                )
            } else {
                progress
                    .padding(.top, CommeraTheme.Spacing.md)
            }
        }
    }

    private var steps: [Step] {
        let isAllPacked = !order.packages.isEmpty && order.items.allSatisfy { $0.deliveredQuantity >= $0.quantity }
        let isDelivered = ["delivered", "closed"].contains(order.fulfilmentStateKey)
            || isAllPacked && order.packages.allSatisfy { $0.status == "delivered" }
        let isShipped = isDelivered
            || ["shipped", "fulfilled"].contains(order.fulfilmentStateKey)
            || isAllPacked && order.packages.allSatisfy { $0.isShipped && !$0.isHeld }
        let payment = Step(label: order.paymentLabel, isDone: order.isPaid, isPayment: true)
        let shipping = Step(label: isShipped ? "Shipped" : order.fulfilmentLabel, isDone: isShipped)
        let delivery = Step(label: isDelivered ? "Delivered" : "To deliver", isDone: isDelivered)
        return order.isCOD ? [shipping, delivery, payment] : [payment, shipping, delivery]
    }

    private var progress: some View {
        let steps = steps
        let current = steps.firstIndex { !$0.isDone }
        return HStack(alignment: .top, spacing: CommeraTheme.Spacing.sm) {
            ForEach(steps.indices, id: \.self) { index in
                let step = steps[index]
                let isCurrent = index == current
                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                    Capsule()
                        .fill(step.isDone ? CommeraTheme.Colors.good
                            : !isCurrent ? CommeraTheme.Colors.line
                            : step.isPayment ? CommeraTheme.Colors.bad : CommeraTheme.Colors.brand)
                        .frame(height: 5)
                    Text(step.label)
                        .font(.subheadline.weight(.medium))
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .foregroundStyle(step.isDone ? CommeraTheme.Colors.ink
                            : !isCurrent ? CommeraTheme.Colors.sub
                            : step.isPayment ? CommeraTheme.Colors.bad : CommeraTheme.Colors.hot)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
                .accessibilityValue(step.isDone ? "Done" : isCurrent ? "Current step" : "Not yet")
            }
        }
    }
}

private struct Step {
    let label: String
    let isDone: Bool
    var isPayment = false
}

#Preview {
    OrderSummaryView(order: OrderPreviewData.detail)
        .padding()
}
