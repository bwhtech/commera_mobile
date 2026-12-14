import CommeraCore
import SwiftUI

/// Colour switcher pill in the editor's sibling rail (prototype `.color-pill`): ink when active,
/// paper with a hairline border otherwise.
struct SiblingVariantPill: View {
    let listing: ProductListing
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 7) {
                if let swatchHex = listing.swatchHex {
                    SwatchDotView(hex: swatchHex, size: 11)
                }
                Text(listing.optionLabel ?? listing.title)
                    .lineLimit(1)
            }
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(isSelected ? CommeraTheme.Colors.paper : CommeraTheme.Colors.ink)
            .padding(.horizontal, 14)
            .frame(minHeight: 38)
            .background(isSelected ? CommeraTheme.Colors.ink : CommeraTheme.Colors.paper, in: .capsule)
            .overlay {
                Capsule()
                    .strokeBorder(CommeraTheme.Colors.line, lineWidth: isSelected ? 0 : 1)
            }
            .frame(minHeight: 44)
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#Preview {
    let listings = DemoCatalogSeed.makeListings()
    HStack {
        SiblingVariantPill(listing: listings[0], isSelected: true) {}
        SiblingVariantPill(listing: listings[1], isSelected: false) {}
    }
    .padding()
    .background(CommeraTheme.Colors.surface)
}
