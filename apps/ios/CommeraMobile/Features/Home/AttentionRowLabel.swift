import SwiftUI

/// Content of a prototype `.line` row: tinted rounded icon badge, title, optional bold value and chevron.
/// Shared by Home attention rows, Menu rows and `NavigationLink` rows.
struct AttentionRowLabel: View {
    let title: String
    let iconResource: ImageResource
    let iconColor: Color
    let badgeFill: Color
    var trailingValue = ""

    var body: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            Image(iconResource)
                .resizable()
                .scaledToFit()
                .frame(width: 20, height: 20)
                .foregroundStyle(iconColor)
                .frame(width: 34, height: 34)
                .background(badgeFill, in: .rect(cornerRadius: CommeraTheme.Radii.badge))
                .accessibilityHidden(true)

            Text(title)
                .font(.body.weight(.medium))
                .foregroundStyle(CommeraTheme.Colors.ink)
                .lineLimit(1)

            Spacer(minLength: CommeraTheme.Spacing.sm)

            if !trailingValue.isEmpty {
                Text(trailingValue)
                    .font(.body.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .monospacedDigit()
            }

            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)
        }
        .padding(.vertical, 11)
        .frame(minHeight: 44)
        .contentShape(.rect)
    }
}

#Preview {
    AttentionRowLabel(
        title: "Low stock",
        iconResource: .commeraIconPackage,
        iconColor: CommeraTheme.Colors.warn,
        badgeFill: CommeraTheme.Colors.yellow,
        trailingValue: "7"
    )
    .padding()
}
