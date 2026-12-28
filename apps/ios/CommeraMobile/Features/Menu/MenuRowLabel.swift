import SwiftUI

/// Content of one Menu row: plain icon, title, optional value and chevron.
struct MenuRowLabel: View {
    let title: String
    let icon: ImageResource
    var value = ""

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

            if !value.isEmpty {
                Text(value)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .monospacedDigit()
            }

            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)
        }
        .padding(.vertical, 11)
        .frame(minHeight: 48)
        .contentShape(.rect)
    }
}

#Preview {
    MenuRowLabel(title: "Low stock", icon: .commeraIconPackage, value: "7")
        .padding()
}
