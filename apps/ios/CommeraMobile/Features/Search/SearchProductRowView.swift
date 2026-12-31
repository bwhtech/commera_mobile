import CommeraCore
import SwiftUI

/// Product found by search: photo, title and price, then option and stock. Hold it to restock a size.
struct SearchProductRowView: View {
    let listing: ProductListing
    let onRestock: (FlatInventorySKU) -> Void

    var body: some View {
        NavigationLink(value: ProductsRoute.edit(listingID: listing.id, focusSKU: nil)) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                AuthenticatedImageView(path: listing.imagePath, swatchHex: listing.swatchHex)
                    .frame(width: 64, height: 64)
                    .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 2) {
                    HStack(alignment: .firstTextBaseline, spacing: CommeraTheme.Spacing.md) {
                        Text(listing.title)
                            .lineLimit(1)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text(ProductPriceFormatter.string(listing.price, currency: listing.currency))
                            .monospacedDigit()
                    }
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)

                    Text("\(listing.subtitle) · \(Text(listing.lowStockSummary).foregroundStyle(listing.stockTone.textColor))")
                        .font(.body)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .lineLimit(2)
                }
            }
            .padding(.vertical, CommeraTheme.Spacing.md)
            .contentShape(.rect)
            .accessibilityElement(children: .combine)
        }
        .navigationLinkIndicatorVisibility(.hidden)
        .restockMenu(for: listing, onRestock: onRestock)
        .plainListRow()
    }
}
