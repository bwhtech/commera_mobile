import SwiftUI

/// Full-width dark capsule call to action (prototype `.cta`), with an inline spinner while working.
struct PrimaryCapsuleButton: View {
    let title: String
    var isLoading = false
    let action: () -> Void

    @Environment(\.isEnabled) private var isEnabled

    private var isActive: Bool {
        isEnabled || isLoading
    }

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
            .foregroundStyle(isActive ? CommeraTheme.Colors.paper : CommeraTheme.Colors.sub)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(isActive ? CommeraTheme.Colors.ink : CommeraTheme.Colors.light, in: .capsule)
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
        PrimaryCapsuleButton(title: "Save changes") {}
        PrimaryCapsuleButton(title: "Save changes", isLoading: true) {}
        PrimaryCapsuleButton(title: "Save changes") {}
            .disabled(true)
    }
    .padding()
}
