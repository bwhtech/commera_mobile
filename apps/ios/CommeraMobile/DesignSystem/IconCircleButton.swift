import SwiftUI

/// Round toolbar button from the prototype (`.round`): a 40pt light disc inside a 44pt tap target,
/// with an optional brand dot (`.unread`).
struct IconCircleButton: View {
    let title: String
    let icon: ImageResource
    /// Shows the brand dot and tells VoiceOver what it means, e.g. "Unread" or "On".
    var dotDescription: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(width: 22, height: 22)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(width: 40, height: 40)
                .background(CommeraTheme.Colors.light, in: .circle)
                .overlay(alignment: .topTrailing) {
                    if dotDescription != nil {
                        Circle()
                            .fill(CommeraTheme.Colors.brand)
                            .stroke(CommeraTheme.Colors.paper, lineWidth: 1.5)
                            .frame(width: 9, height: 9)
                            .offset(x: -5, y: 5)
                            .accessibilityHidden(true)
                    }
                }
                .frame(width: 44, height: 44)
                .contentShape(.circle)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .accessibilityValue(dotDescription ?? "")
    }
}

#Preview {
    HStack {
        IconCircleButton(title: "Notifications", icon: .commeraIconBell, dotDescription: "Unread") {}
        IconCircleButton(title: "Sort", icon: .commeraIconArrowDownUp) {}
        IconCircleButton(title: "Filter", icon: .commeraIconListFilter) {}
    }
    .padding()
    .background(CommeraTheme.Colors.paper)
}
