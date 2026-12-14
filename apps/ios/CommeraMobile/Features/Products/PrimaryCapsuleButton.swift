import SwiftUI

/// Full-width dark capsule call to action (prototype `.cta`), with an inline spinner while working.
struct PrimaryCapsuleButton: View {
    let title: String
    var isLoading = false
    let action: () -> Void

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
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .disabled(isLoading)
        .accessibilityLabel(title)
    }
}

#Preview {
    VStack {
        PrimaryCapsuleButton(title: "Save changes") {}
        PrimaryCapsuleButton(title: "Save changes", isLoading: true) {}
    }
    .padding()
}
