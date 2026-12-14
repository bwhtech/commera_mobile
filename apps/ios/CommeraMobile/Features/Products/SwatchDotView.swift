import SwiftUI

/// Small colour swatch dot (prototype `.swatch-dot`) with a hairline ring so pale colours stay visible.
struct SwatchDotView: View {
    let hex: String
    var size: Double = 10

    var body: some View {
        Circle()
            .fill(ColorHexParser.color(from: hex))
            .overlay {
                Circle().strokeBorder(.black.opacity(0.14), lineWidth: 1)
            }
            .frame(width: size, height: size)
            .accessibilityHidden(true)
    }
}

#Preview {
    HStack {
        SwatchDotView(hex: "#c94a32")
        SwatchDotView(hex: "#2b2d31")
        SwatchDotView(hex: "#efe6d2", size: 14)
    }
    .padding()
}
