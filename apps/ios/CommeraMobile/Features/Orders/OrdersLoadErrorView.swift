import CommeraCore
import SwiftUI

/// Shown when an order fails to load and there is nothing cached to display.
struct OrdersLoadErrorView: View {
    let message: String
    let onRetry: () -> Void

    var body: some View {
        if message == CommeraAPIError.offline.userMessage {
            StateNoticeView(title: "Couldn't load order", message: message, actionTitle: "Try again", action: onRetry)
        } else {
            notice
        }
    }

    private var notice: some View {
        VStack(spacing: 10) {
            Image(.commeraIconTriangleAlert)
                .resizable()
                .scaledToFit()
                .frame(width: 29, height: 29)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)

            Text("Couldn't load order")
                .font(.headline)
                .foregroundStyle(CommeraTheme.Colors.ink)

            Text(message)
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .multilineTextAlignment(.center)

            Button("Try again", action: onRetry)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(CommeraTheme.Colors.hot)
                .frame(minHeight: 44)
                .buttonStyle(.plain)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 65)
        .padding(.horizontal, 10)
    }
}

#Preview {
    OrdersLoadErrorView(message: CommeraAPIError.offline.userMessage) {}
}
