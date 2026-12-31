import SwiftUI

/// Notifications sheet row: tinted rounded icon badge, title, muted subtitle and chevron.
struct NotificationRowView: View {
    let title: String
    var subtitle: String?
    let iconResource: ImageResource
    let iconColor: Color
    let badgeFill: Color
    var isUnread = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Image(iconResource)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 20, height: 20)
                    .foregroundStyle(iconColor)
                    .frame(width: 34, height: 34)
                    .background(badgeFill, in: .rect(cornerRadius: CommeraTheme.Radii.badge))
                    .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .font(.body.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.ink)
                        .lineLimit(1)

                    if let subtitle {
                        Text(subtitle)
                            .font(.subheadline)
                            .foregroundStyle(CommeraTheme.Colors.sub)
                            .lineLimit(1)
                    }
                }

                Spacer(minLength: CommeraTheme.Spacing.sm)

                if isUnread {
                    Circle()
                        .fill(CommeraTheme.Colors.brand)
                        .frame(width: 8, height: 8)
                        .accessibilityHidden(true)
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
        .buttonStyle(.plain)
        .accessibilityValue(isUnread ? "Unread" : "")
    }
}

#Preview {
    NotificationRowView(
        title: "New order #1048",
        subtitle: "Olivia Bennett · $176.00",
        iconResource: .commeraIconOrders,
        iconColor: CommeraTheme.Colors.brand,
        badgeFill: CommeraTheme.Colors.tint,
        isUnread: true
    ) {}
    .padding()
}
