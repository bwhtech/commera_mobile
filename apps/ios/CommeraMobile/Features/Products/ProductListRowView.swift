import CommeraCore
import SwiftUI

/// List-mode row for one listing (prototype `.product-line`): thumbnail, title, swatch + option + price,
/// inline size stock chips, a `Draft` pill when unpublished, and a chevron.
struct ProductListRowView: View {
    let listing: ProductListing

    private let maxVisibleChips = 4

    var body: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            AuthenticatedImageView(path: listing.imagePath, swatchHex: listing.swatchHex)
                .frame(width: 56, height: 56)

            VStack(alignment: .leading, spacing: 5) {
                Text(listing.title)
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .lineLimit(1)

                HStack(spacing: 6) {
                    if let swatchHex = listing.swatchHex {
                        SwatchDotView(hex: swatchHex)
                    }
                    Text(subtitle)
                        .lineLimit(1)
                        .foregroundStyle(listing.hasMultipleSizes ? CommeraTheme.Colors.sub : listing.stockTone.textColor)
                }
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)

                if listing.hasMultipleSizes {
                    HStack(spacing: 4) {
                        ForEach(listing.sizes.prefix(maxVisibleChips)) { size in
                            SizeStockChipView(size: size)
                        }
                        if listing.sizes.count > maxVisibleChips {
                            Text("+\(listing.sizes.count - maxVisibleChips)")
                                .font(.caption.weight(.medium))
                                .foregroundStyle(CommeraTheme.Colors.sub)
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if !listing.isPublished {
                StatusPillView(text: "Draft", tone: .gray, showsDot: false)
            }

            Image(.commeraIconChevronRight)
                .resizable()
                .scaledToFit()
                .frame(width: 16, height: 16)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)
        }
        .padding(.vertical, CommeraTheme.Spacing.md)
        .frame(minHeight: 44)
        .contentShape(.rect)
        .accessibilityElement(children: .combine)
    }

    /// `Tomato · $128`, plus the stock note for single-size listings (prototype list `subParts`).
    private var subtitle: String {
        var parts: [String] = []
        if let optionLabel = listing.optionLabel {
            parts.append(optionLabel)
        }
        parts.append(ProductPriceFormatter.string(listing.price, currency: listing.currency))
        if !listing.hasMultipleSizes {
            parts.append(listing.lowStockSummary)
        }
        return parts.joined(separator: " · ")
    }
}

#Preview {
    VStack(spacing: 0) {
        ForEach(DemoCatalogSeed.makeListings().prefix(5)) { listing in
            ProductListRowView(listing: listing)
            Divider()
        }
    }
    .padding(.horizontal, 20)
    .environment(AppSessionStore())
}
