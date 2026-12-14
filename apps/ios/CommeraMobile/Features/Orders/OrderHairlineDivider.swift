import SwiftUI

/// 1px `--line` rule between order rows and card lines.
struct OrderHairlineDivider: View {
    var body: some View {
        Rectangle()
            .fill(CommeraTheme.Colors.line)
            .frame(height: 1)
            .accessibilityHidden(true)
    }
}

#Preview {
    OrderHairlineDivider()
        .padding()
}
