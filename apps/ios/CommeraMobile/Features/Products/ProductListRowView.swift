import CommeraCore
import SwiftUI

/// List-mode row for one listing (prototype `.product-line`): thumbnail, title, swatch + option + price,
/// inline size stock chips, a `Draft` pill when unpublished, and a chevron.
struct ProductListRowView: View {
    let listing: ProductListing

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
                    (listing.hasMultipleSizes ? Text(subtitle) : Text("\(subtitle) · \(Text(listing.lowStockSummary).foregroundStyle(listing.stockTone.textColor))"))
                        .lineLimit(1)
                }
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)

                if listing.hasMultipleSizes {
                    ViewThatFits(in: .horizontal) {
                        ForEach([4, 3, 2, 1], id: \.self, content: sizeChips)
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

    private func sizeChips(_ count: Int) -> some View {
        HStack(spacing: 4) {
            ForEach(listing.sizes.prefix(count)) { size in
                SizeStockChipView(size: size)
            }
            if listing.sizes.count > count {
                Text("+\(listing.sizes.count - count)")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .fixedSize()
            }
        }
    }

    /// `Tomato · $128`.
    private var subtitle: String {
        var parts: [String] = []
        if let optionLabel = listing.optionLabel {
            parts.append(optionLabel)
        }
        parts.append(ProductPriceFormatter.string(listing.price, currency: listing.currency))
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
