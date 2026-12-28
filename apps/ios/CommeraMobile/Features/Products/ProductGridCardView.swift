import CommeraCore
import SwiftUI

/// Grid card for one listing (prototype `.product`): rounded photo with an attention flag,
/// bold title, colour swatch + option, and price with a toned stock note.
struct ProductGridCardView: View {
    let listing: ProductListing

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            AuthenticatedImageView(
                path: listing.imagePath,
                swatchHex: listing.swatchHex,
                cornerRadius: 16
            )
            .aspectRatio(1.16, contentMode: .fit)
            .frame(maxWidth: .infinity)
            .overlay(alignment: .topLeading) {
                if let flag = listing.flagLabel {
                    StatusPillView(text: flag, tone: listing.stockTone.pillTone, showsDot: false)
                        .padding(CommeraTheme.Spacing.sm)
                }
            }
            .padding(.bottom, 10)

            Text(listing.title)
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .lineLimit(1)

            HStack(spacing: 6) {
                if let swatchHex = listing.swatchHex {
                    SwatchDotView(hex: swatchHex)
                }
                Text(listing.subtitle)
                    .lineLimit(1)
            }
            .font(.subheadline)
            .foregroundStyle(CommeraTheme.Colors.sub)
            .padding(.top, 4)

            priceLine
                .padding(.top, 4)
        }
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }

    private var price: String {
        ProductPriceFormatter.string(listing.price, currency: listing.currency)
    }

    private var stockLine: String? {
        guard listing.totalStock > 0 else { return nil }
        if !listing.hasMultipleSizes || listing.lowStockSizes.isEmpty { return "\(listing.totalStock) in stock" }
        let scope = listing.lowStockSizes.contains(where: \.isOutOfStock) ? "in other sizes" : "across all sizes"
        return "\(listing.totalStock) \(scope)"
    }

    @ViewBuilder
    private var priceLine: some View {
        if listing.isOnSale, let defaultRate = listing.defaultRate {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 5) {
                    Text(ProductPriceFormatter.string(listing.price, currency: listing.currency))
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    Text(ProductPriceFormatter.string(defaultRate, currency: listing.currency))
                        .strikethrough()
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .accessibilityLabel("was \(ProductPriceFormatter.string(defaultRate, currency: listing.currency))")
                }
                Text(listing.lowStockSummary)
                    .foregroundStyle(listing.stockTone.textColor)
                    .lineLimit(1)
            }
            .font(.subheadline)
            .monospacedDigit()
        } else {
            Text([price, stockLine].compactMap { $0 }.joined(separator: " · "))
                .lineLimit(2)
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .monospacedDigit()
        }
    }
}

#Preview {
    let listings = DemoCatalogSeed.makeListings()
    LazyVGrid(columns: [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)], spacing: 24) {
        ForEach(listings.prefix(4)) { listing in
            ProductGridCardView(listing: listing)
        }
    }
    .padding(20)
    .environment(AppSessionStore())
}
