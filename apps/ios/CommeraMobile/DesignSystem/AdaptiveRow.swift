import SwiftUI

/// Side by side, or stacked at accessibility sizes so text is never squeezed out.
struct AdaptiveRow<Content: View>: View {
    var alignment = VerticalAlignment.firstTextBaseline
    let spacing: CGFloat
    @ViewBuilder let content: Content

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let layout = typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: CommeraTheme.Spacing.xs))
            : AnyLayout(HStackLayout(alignment: alignment, spacing: spacing))
        layout { content }
    }
}

#Preview {
    AdaptiveRow(spacing: CommeraTheme.Spacing.md) {
        Text("Olivia Bennett")
        Text("$176")
    }
}
