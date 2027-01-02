import SwiftUI

extension View {
    /// Says that the page shows saved data because the store can't be reached or refused with `error`.
    func savedDataBanner(isShown: Bool, error: String? = nil) -> some View {
        safeAreaInset(edge: .bottom, spacing: 0) {
            if isShown {
                Label(error ?? String(localized: "No connection. Showing saved data."), systemImage: error == nil ? "wifi.slash" : "exclamationmark.circle")
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, CommeraTheme.Spacing.sm)
                    .background(CommeraTheme.Colors.paper)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeOut(duration: 0.2), value: isShown)
    }
}
