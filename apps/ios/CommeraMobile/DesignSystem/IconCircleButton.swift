import SwiftUI

/// Round toolbar button from the prototype (`.round`): a 40pt light disc inside a 44pt tap target,
/// with an optional brand unread dot (`.unread`).
struct IconCircleButton: View {
    let title: String
    let icon: ImageResource
    var showsUnreadDot = false
    /// Use on grouped (surface) backgrounds, where the disc is paper with a soft shadow.
    var isOnGroupedBackground = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(icon)
                .resizable()
                .scaledToFit()
                .frame(width: 22, height: 22)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(width: 40, height: 40)
                .background {
                    Circle()
                        .fill(isOnGroupedBackground ? CommeraTheme.Colors.paper : CommeraTheme.Colors.light)
                        .shadow(color: .black.opacity(isOnGroupedBackground ? 0.07 : 0), radius: 1.5, y: 1)
                }
                .overlay(alignment: .topTrailing) {
                    if showsUnreadDot {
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
        .accessibilityValue(showsUnreadDot ? "Unread" : "")
    }
}

#Preview {
    HStack {
        IconCircleButton(title: "Notifications", icon: .commeraIconBell, showsUnreadDot: true) {}
        IconCircleButton(title: "Sort", icon: .commeraIconArrowDownUp) {}
        IconCircleButton(title: "Filter", icon: .commeraIconListFilter, isOnGroupedBackground: true) {}
    }
    .padding()
    .background(CommeraTheme.Colors.surface)
}
