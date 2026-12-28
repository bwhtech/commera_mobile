import CommeraCore
import SwiftUI

/// Top-selling product row rendered in the Home Top Products grouped panel.
struct TopProductRowView: View {
    let product: TopProductMetric
    let currencyCode: String
    let action: () -> Void

    private var subtitle: String {
        if let optionLabel = product.optionLabel, !optionLabel.isEmpty {
            return "\(optionLabel) · \(product.unitsSold) sold"
        }
        return "\(product.unitsSold) sold"
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                AuthenticatedImageView(
                    path: product.imagePath,
                    swatchHex: product.swatchHex,
                    cornerRadius: 12
                )
                .frame(width: 48, height: 48)
                .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 2) {
                    Text(product.title)
                        .font(.body.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.ink)
                        .lineLimit(1)

                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .lineLimit(1)
                }

                Spacer(minLength: CommeraTheme.Spacing.sm)

                Text(product.revenue, format: .currency(code: currencyCode).precision(.fractionLength(0)))
                    .fixedSize()
                    .font(.body.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .monospacedDigit()
            }
            .padding(.vertical, 10)
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}

#Preview {
    TopProductRowView(
        product: TopProductMetric(
            id: "dutch-oven",
            title: "Dutch Oven",
            optionLabel: "Tomato",
            unitsSold: 12,
            revenue: 1560,
            swatchHex: "#c8553d"
        ),
        currencyCode: "USD"
    ) {}
    .padding()
    .environment(AppSessionStore())
}
