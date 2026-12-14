import SwiftUI

/// Floating dark capsule toast from the prototype (`.toast`), e.g. "Payment recorded".
struct ToastBannerView: View {
    let message: String

    var body: some View {
        Text(message)
            .font(.subheadline)
            .foregroundStyle(CommeraTheme.Colors.paper)
            .lineLimit(2)
            .multilineTextAlignment(.center)
            .padding(.horizontal, 17)
            .padding(.vertical, 11)
            .background(CommeraTheme.Colors.ink, in: .rect(cornerRadius: 22))
            .shadow(color: .black.opacity(0.08), radius: 15, y: 3)
            .accessibilityAddTraits(.isStaticText)
    }
}

#Preview {
    ToastBannerView(message: "Order #1048 shipped")
        .padding()
}
