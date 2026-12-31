import CommeraCore
import SwiftUI

/// Centred empty or error message with an optional way forward.
struct StateNoticeView: View {
    let title: String
    let message: String
    var actionTitle: String?
    var action: () -> Void = {}

    var body: some View {
        let isOffline = message == CommeraAPIError.offline.userMessage
        VStack(spacing: 6) {
            if isOffline {
                Image(systemName: "wifi.slash")
                    .font(.title)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .padding(.bottom, CommeraTheme.Spacing.xs)
                    .accessibilityHidden(true)
            }
            Text(isOffline ? String(localized: "No connection") : title)
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .accessibilityAddTraits(.isHeader)

            Text(message)
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)

            if let actionTitle {
                Button(actionTitle, action: action)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.hot)
                    .frame(minHeight: 44)
                    .contentShape(.rect)
                    .buttonStyle(.plain)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.vertical, 56)
    }
}

#Preview {
    StateNoticeView(title: "No matching orders", message: "Try changing your filters.", actionTitle: "Clear filters")
}
