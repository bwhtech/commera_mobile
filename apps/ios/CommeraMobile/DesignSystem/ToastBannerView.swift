import SwiftUI

struct ToastMessage: Equatable {
    let text: String
    var isSuccess = true
}

/// Floating dark capsule toast from the prototype (`.toast`), e.g. "Payment recorded".
struct ToastBannerView: View {
    let message: ToastMessage

    var body: some View {
        HStack(spacing: CommeraTheme.Spacing.sm) {
            if message.isSuccess {
                Image(systemName: "checkmark.circle.fill")
                    .foregroundStyle(CommeraTheme.Colors.paper, CommeraTheme.Colors.good)
                    .accessibilityHidden(true)
            }
            Text(message.text)
        }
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
    ToastBannerView(message: ToastMessage(text: "Order #1048 shipped"))
        .padding()
}
