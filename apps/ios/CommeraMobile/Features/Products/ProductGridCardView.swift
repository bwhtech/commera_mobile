import CommeraCore
import SwiftUI

/// Grid item for one listing: tall photo, title and price, option and stock, then a stock warning.
struct ProductGridCardView: View {
    let listing: ProductListing
    let photoNamespace: Namespace.ID

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            AuthenticatedImageView(
                path: listing.imagePath,
                swatchHex: listing.swatchHex,
                cornerRadius: CommeraTheme.Radii.card
            )
            .aspectRatio(0.82, contentMode: .fit)
            .matchedTransitionSource(id: listing.id, in: photoNamespace)
            .padding(.bottom, CommeraTheme.Spacing.sm)

            HStack(alignment: .firstTextBaseline, spacing: CommeraTheme.Spacing.sm) {
                Text(listing.title)
                    .lineLimit(2)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(ProductPriceFormatter.string(listing.price, currency: listing.currency))
                    .monospacedDigit()
            }
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(CommeraTheme.Colors.ink)

            HStack(alignment: .firstTextBaseline, spacing: CommeraTheme.Spacing.sm) {
                Text(listing.totalStock > 0 ? "\(listing.subtitle) · \(listing.totalStockLabel.replacing(" ", with: "\u{00A0}"))" : listing.subtitle)
                    .lineLimit(2)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if listing.isOnSale, let defaultRate = listing.defaultRate {
                    let fullPrice = ProductPriceFormatter.string(defaultRate, currency: listing.currency)
                    Text(fullPrice)
                        .strikethrough()
                        .monospacedDigit()
                        .accessibilityLabel("was \(fullPrice)")
                }
            }
            .font(.subheadline)
            .foregroundStyle(CommeraTheme.Colors.sub)

            if let flag = listing.flagLabel {
                Text(flag)
                    .font(.subheadline)
                    .foregroundStyle(listing.stockTone.textColor)
            }
        }
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    @Previewable @Namespace var photoNamespace
    let listings = DemoCatalogSeed.makeListings()
    LazyVGrid(columns: [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)], spacing: 24) {
        ForEach(listings.prefix(4)) { listing in
            ProductGridCardView(listing: listing, photoNamespace: photoNamespace)
        }
    }
    .padding(20)
    .environment(AppSessionStore())
}
