import SwiftUI

/// Inline red error line (`.error`, `role="alert"`) for failed order actions.
struct OrderErrorBanner: View {
    let message: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            Image(.commeraIconTriangleAlert)
                .resizable()
                .scaledToFit()
                .frame(width: 14, height: 14)
                .accessibilityHidden(true)

            Text(message)
                .font(.subheadline)
                .fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(CommeraTheme.Colors.bad)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
        .onAppear {
            AccessibilityNotification.Announcement(message).post()
        }
    }
}

#Preview {
    OrderErrorBanner(message: "This order is already paid in full.")
        .padding()
}
