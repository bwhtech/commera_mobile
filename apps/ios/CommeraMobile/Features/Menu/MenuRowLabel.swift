import SwiftUI

/// Content of one Menu row: plain icon, title, and chevron or browser arrow.
struct MenuRowLabel: View {
    let title: String
    let icon: ImageResource
    var opensBrowser = false

    var body: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(width: 22, height: 22)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(width: 34)
                .accessibilityHidden(true)

            Text(title)
                .font(.body.weight(.medium))
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(maxWidth: .infinity, alignment: .leading)

            Image(systemName: opensBrowser ? "arrow.up.right.square" : "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityLabel("Opens in browser")
                .accessibilityHidden(!opensBrowser)
        }
        .padding(.vertical, 11)
        .frame(minHeight: 48)
        .contentShape(.rect)
    }
}

#Preview {
    MenuRowLabel(title: "Privacy policy", icon: .commeraIconReceiptText, opensBrowser: true)
        .padding()
}
