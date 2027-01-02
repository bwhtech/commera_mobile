import CommeraCore
import SwiftUI

/// One order in a `List`: photo, customer and total, what was bought, then number, time and status.
/// Hold for quick actions, or swipe left to ship, record a payment or deliver.
struct OrderRowView: View {
    let order: OrderListItem
    /// Time for date sorts, day for `Highest total`.
    let caption: String
    let onOpen: (OrdersRoute) -> Void

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Button {
            onOpen(.detail(orderID: order.name))
        } label: {
            label
        }
        .buttonStyle(.plain)
        .contextMenu {
            nextStepButton
            Button("Copy order number", systemImage: "doc.on.doc") {
                UIPasteboard.general.string = order.displayNumber
            }
        }
        .swipeActions(edge: .trailing) {
            nextStepButton
                .tint(CommeraTheme.Colors.swipeAction)
        }
        .plainListRow()
    }

    @ViewBuilder
    private var nextStepButton: some View {
        if order.isReadyToShip {
            Button("\(order.wording.verb) order", systemImage: "shippingbox") {
                onOpen(.ship(orderID: order.name))
            }
        }
        if order.tabStatus == .unpaid {
            Button("Mark as paid", systemImage: "banknote") {
                onOpen(.detail(orderID: order.name, isRecordingPayment: true))
            }
        }
        if order.tabStatus == .shipped {
            Button(order.wording.markDelivered, systemImage: "checkmark.circle") {
                onOpen(.detail(orderID: order.name))
            }
        }
    }

    private var label: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            if order.itemSummary != nil {
                AuthenticatedImageView(path: order.imagePath, swatchHex: order.swatchHex)
                    .frame(width: 64, height: 64)
                    .accessibilityHidden(true)
            }

            VStack(alignment: .leading, spacing: 2) {
                AdaptiveRow(spacing: CommeraTheme.Spacing.md) {
                    Text(order.customerName)
                        .lineLimit(typeSize.isAccessibilitySize ? 2 : 1)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(ProductPriceFormatter.string(order.grandTotal, currency: order.currency))
                        .monospacedDigit()
                }
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)

                (order.itemSummary.map { Text($0) } ?? Text("^[\(order.itemCount) item](inflect: true)"))
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .lineLimit(typeSize.isAccessibilitySize ? 2 : 1)

                AdaptiveRow(spacing: CommeraTheme.Spacing.md) {
                    Text([order.displayNumber, caption].filter { !$0.isEmpty }.joined(separator: " · "))
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(status.text)
                        .fontWeight(status.color == CommeraTheme.Colors.sub ? .regular : .semibold)
                        .foregroundStyle(status.color)
                        .layoutPriority(1)
                }
                .font(.footnote)
            }
        }
        .padding(.vertical, CommeraTheme.Spacing.md)
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }

    private var status: (text: String, color: Color) {
        if order.tabStatus == .unpaid { return (order.paymentLabel, CommeraTheme.Colors.bad) }
        let color = order.tabStatus == .toShip ? CommeraTheme.Colors.hot : CommeraTheme.Colors.sub
        let owesPayment = !order.isPaid && order.fulfilmentStateKey != "cancelled"
        return (owesPayment ? "\(order.paymentLabel) · \(order.fulfilmentLabel)" : order.fulfilmentLabel, color)
    }
}
