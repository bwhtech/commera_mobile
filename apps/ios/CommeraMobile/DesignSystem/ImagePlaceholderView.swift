import SwiftUI

/// Fallback artwork while a product photo loads, is missing, or the device is offline: a soft tile in
/// the listing's swatch colour with a centred swatch dot, or a neutral tile with a package glyph.
struct ImagePlaceholderView: View {
    let swatchHex: String?

    var body: some View {
        ZStack {
            if let swatchHex {
                Rectangle()
                    .fill(ColorHexParser.color(from: swatchHex).opacity(0.22))
                Circle()
                    .fill(ColorHexParser.color(from: swatchHex))
                    .frame(width: 18, height: 18)
                    .overlay {
                        Circle().strokeBorder(.black.opacity(0.14), lineWidth: 1)
                    }
            } else {
                Rectangle()
                    .fill(CommeraTheme.Colors.light)
                Image(.commeraIconPackage)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }
        }
        .accessibilityHidden(true)
    }
}

#Preview {
    HStack {
        ImagePlaceholderView(swatchHex: "#c94a32")
            .frame(width: 52, height: 52)
            .clipShape(.rect(cornerRadius: 12))
        ImagePlaceholderView(swatchHex: nil)
            .frame(width: 52, height: 52)
            .clipShape(.rect(cornerRadius: 12))
    }
}
