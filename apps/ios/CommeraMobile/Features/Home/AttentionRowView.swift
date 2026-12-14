import SwiftUI

/// Tappable prototype `.line` row: tinted icon badge, title, bold ink count and chevron.
struct AttentionRowView: View {
    let title: String
    let iconResource: ImageResource
    let iconColor: Color
    let badgeFill: Color
    let trailingValue: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            AttentionRowLabel(
                title: title,
                iconResource: iconResource,
                iconColor: iconColor,
                badgeFill: badgeFill,
                trailingValue: trailingValue
            )
        }
        .buttonStyle(.plain)
    }
}

#Preview {
    VStack(spacing: 0) {
        AttentionRowView(
            title: "Orders to ship",
            iconResource: .commeraIconTruck,
            iconColor: CommeraTheme.Colors.brand,
            badgeFill: CommeraTheme.Colors.tint,
            trailingValue: "6"
        ) {}
        Divider()
        AttentionRowView(
            title: "Unpaid orders",
            iconResource: .commeraIconCreditCard,
            iconColor: CommeraTheme.Colors.cool,
            badgeFill: CommeraTheme.Colors.ice,
            trailingValue: "2"
        ) {}
    }
    .padding()
}
