import CommeraCore
import SwiftUI

/// Low stock tab row for one size (prototype `skuRow`): thumbnail and details open the editor focused on
/// this size; the trailing `0 Sold out +` / `3 left +` pill opens the stock sheet.
struct LowStockSKURowView: View {
    let sku: FlatInventorySKU
    let onRestock: () -> Void

    var body: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            NavigationLink(value: ProductsRoute.edit(listingID: sku.variantName, focusSKU: sku.itemCode)) {
                HStack(spacing: CommeraTheme.Spacing.md) {
                    AuthenticatedImageView(path: sku.imagePath, swatchHex: sku.swatchHex)
                        .frame(width: 56, height: 56)

                    VStack(alignment: .leading, spacing: 4) {
                        Text(sku.productTitle)
                            .font(.headline)
                            .foregroundStyle(CommeraTheme.Colors.ink)
                            .lineLimit(1)

                        HStack(spacing: 6) {
                            if let swatchHex = sku.swatchHex, sku.optionLabel != nil {
                                SwatchDotView(hex: swatchHex)
                            }
                            Text(subtitle)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                        }
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .combine)
            .accessibilityHint("Opens the product editor")

            restockButton
        }
        .padding(.vertical, CommeraTheme.Spacing.md)
    }

    private var restockButton: some View {
        Button(action: onRestock) {
            HStack(spacing: 6) {
                Text(sku.stock, format: .number)
                    .font(.headline)
                    .monospacedDigit()
                Text(sku.isOutOfStock ? "Sold out" : "left")
                    .font(.subheadline.weight(.medium))
                Image(.commeraIconPlus)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 15, height: 15)
                    .padding(.leading, 2)
            }
            .foregroundStyle(tone.foreground)
            .padding(.horizontal, 14)
            .frame(minWidth: 96, minHeight: 38)
            .background(tone.background, in: .rect(cornerRadius: 12))
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(sku.isOutOfStock ? "Sold out" : "\(sku.stock) left")
        .accessibilityHint("Adjust stock")
    }

    private var tone: StatusPillTone {
        sku.isOutOfStock ? .red : .gold
    }

    /// `Onyx · 26 cm · $136`, or `Single item · $58`.
    private var subtitle: String {
        var parts = [sku.variantSubtitle]
        if let saleRate = sku.saleRate {
            parts.append(ProductPriceFormatter.string(saleRate, currency: sku.currency))
        }
        return parts.joined(separator: " · ")
    }
}

#Preview {
    NavigationStack {
        VStack(spacing: 0) {
            ForEach(DemoCatalogSeed.makeSKUs().filter(\.isLowStock).prefix(4)) { sku in
                LowStockSKURowView(sku: sku) {}
                Divider()
            }
        }
        .padding(.horizontal, 20)
    }
    .environment(AppSessionStore())
}
