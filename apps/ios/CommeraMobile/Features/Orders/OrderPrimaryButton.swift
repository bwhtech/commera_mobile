import SwiftUI

/// Full-width dark capsule CTA (`.primary`), with an inline spinner while `isLoading`.
struct OrderPrimaryButton: View {
    let title: String
    var isLoading = false
    let action: () -> Void

    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            ZStack {
                Text(title)
                    .opacity(isLoading ? 0 : 1)

                if isLoading {
                    ProgressView()
                        .tint(CommeraTheme.Colors.paper)
                }
            }
            .font(.headline)
            .foregroundStyle(CommeraTheme.Colors.paper)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(CommeraTheme.Colors.ink, in: .capsule)
            .opacity(isEnabled ? 1 : 0.4)
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .allowsHitTesting(!isLoading)
        .accessibilityLabel(title)
        .accessibilityValue(isLoading ? "In progress" : "")
    }
}

#Preview {
    VStack {
        OrderPrimaryButton(title: "Ship order") {}
        OrderPrimaryButton(title: "Mark as shipped", isLoading: true) {}
        OrderPrimaryButton(title: "Confirm payment") {}
            .disabled(true)
    }
    .padding()
}
