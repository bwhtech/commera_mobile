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
        .padding(.horizontal, CommeraTheme.Spacing.lg)
        .padding(.top, CommeraTheme.Spacing.lg)
        .padding(.bottom, CommeraTheme.Spacing.sm)
        .background {
            LinearGradient(
                stops: [
                    .init(color: CommeraTheme.Colors.paper.opacity(0), location: 0),
                    .init(color: CommeraTheme.Colors.paper, location: 0.2)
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
    .background(CommeraTheme.Colors.paper)
    .safeAreaInset(edge: .bottom) {
        OrderBottomActionBar {
            PrimaryCapsuleButton(title: "Ship order") {}
        }
    }
}
