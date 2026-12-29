import CommeraCore
import SwiftUI

/// One ordered line: rounded thumbnail, bold title, muted `Variant · Qty N`, trailing amount.
struct OrderLineItemRowView: View {
    let item: OrderLineItem
    let currency: String

    var body: some View {
        HStack(spacing: 14) {
            AuthenticatedImageView(path: item.imagePath, swatchHex: item.swatchHex, cornerRadius: 12)
                .frame(width: 68, height: 68)

            AdaptiveRow(alignment: .center, spacing: CommeraTheme.Spacing.sm) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(item.title)
                        .font(.headline)
                        .foregroundStyle(CommeraTheme.Colors.ink)

                    Text(subtitle)
                        .font(.footnote)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .lineLimit(2)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Text(item.amount, format: .currency(code: currency))
                    .fixedSize()
                    .font(.body)
                    .monospacedDigit()
                    .foregroundStyle(CommeraTheme.Colors.ink)
            }
        }
        .padding(.vertical, CommeraTheme.Spacing.sm)
        .accessibilityElement(children: .combine)
    }

    private var subtitle: String {
        let quantity = String(localized: "Qty \(item.quantity)").replacing(" ", with: "\u{00A0}")
        guard let variant = item.variantLabel else { return quantity }
        return "\(variant) · \(quantity)"
    }
}

#Preview {
    OrderLineItemRowView(item: OrderPreviewData.detail.items[0], currency: "USD")
        .padding()
        .environment(AppSessionStore())
}
