import SwiftUI

/// Bottom-pinned CTA area for `.safeAreaInset(edge: .bottom)`: the grouped surface fades in
/// behind the button so scrolled cards slide softly underneath it.
struct OrderBottomActionBar<Content: View>: View {
    let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        VStack(spacing: CommeraTheme.Spacing.sm) {
            content
        }
        .padding(.horizontal, CommeraTheme.Spacing.xl)
        .padding(.top, 28)
        .padding(.bottom, CommeraTheme.Spacing.sm)
        .background {
            LinearGradient(
                stops: [
                    .init(color: CommeraTheme.Colors.surface.opacity(0), location: 0),
                    .init(color: CommeraTheme.Colors.surface, location: 0.45)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea(edges: .bottom)
        }
    }
}

#Preview {
    ScrollView {
        Color.white.frame(height: 900)
    }
    .background(CommeraTheme.Colors.surface)
    .safeAreaInset(edge: .bottom) {
        OrderBottomActionBar {
            OrderPrimaryButton(title: "Ship order") {}
        }
    }
}
