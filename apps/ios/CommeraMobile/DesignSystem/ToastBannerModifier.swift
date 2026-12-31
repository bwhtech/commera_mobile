import SwiftUI

/// Shows `ToastBannerView` above the floating tab bar while `message` is non-nil, announces it to
/// VoiceOver, and clears it after `duration`.
struct ToastBannerModifier: ViewModifier {
    @Binding var message: ToastMessage?
    var duration: Duration = .seconds(2.4)
    var bottomPadding: Double = 106

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        content
            .overlay(alignment: .bottom) {
                if let message {
                    ToastBannerView(message: message)
                        .padding(.horizontal, CommeraTheme.Spacing.lg)
                        .padding(.bottom, bottomPadding)
                        .transition(reduceMotion ? .opacity : .move(edge: .bottom).combined(with: .opacity))
                        .allowsHitTesting(false)
                }
            }
            .animation(reduceMotion ? .none : .snappy, value: message)
            .task(id: message) {
                await present()
            }
    }

    private func present() async {
        guard let message else { return }
        AccessibilityNotification.Announcement(message.text).post()
        do {
            try await Task.sleep(for: duration)
        } catch {
            return
        }
        if self.message == message {
            self.message = nil
        }
    }
}

extension View {
    /// Presents a prototype toast while `message` is set; it clears itself after a moment.
    func toastBanner(message: Binding<ToastMessage?>, bottomPadding: Double = 106) -> some View {
        modifier(ToastBannerModifier(message: message, bottomPadding: bottomPadding))
    }
}
