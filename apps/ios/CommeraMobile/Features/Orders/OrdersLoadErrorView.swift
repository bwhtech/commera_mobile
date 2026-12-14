import SwiftUI

/// Shown when the first Orders load fails and there is nothing cached to display.
struct OrdersLoadErrorView: View {
    let message: String
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            Image(.commeraIconTriangleAlert)
                .resizable()
                .scaledToFit()
                .frame(width: 29, height: 29)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .accessibilityHidden(true)

            Text("Couldn't load orders")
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
    OrdersLoadErrorView(message: "You're offline. Check your connection and try again.") {}
}
