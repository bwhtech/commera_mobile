import SwiftUI

extension EnvironmentValues {
    /// Whether the bottom bar is out of the way while scrolling down.
    @Entry var isTabBarHidden: Binding<Bool> = .constant(false)
}

extension View {
    /// Pins `header` to the top and lets the page scroll behind it.
    func glassHeader(hidesOnScroll: Bool = false, @ViewBuilder _ header: () -> some View) -> some View {
        modifier(GlassHeader(hidesOnScroll: hidesOnScroll, header: header()))
    }

    @ViewBuilder
    fileprivate func withoutSystemTopBlur() -> some View {
        if #available(iOS 26.0, *) {
            scrollEdgeEffectHidden(true, for: .top)
        } else {
            self
        }
    }

    @ViewBuilder
    func glassButton(in shape: some Shape) -> some View {
        if #available(iOS 26.0, *) {
            glassEffect(.regular.interactive(), in: shape)
        } else {
            background(CommeraTheme.Colors.light, in: shape)
        }
    }
}

private struct GlassHeader<Header: View>: ViewModifier {
    let hidesOnScroll: Bool
    let header: Header

    @Environment(\.isTabBarHidden) private var isTabBarHidden
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.accessibilityVoiceOverEnabled) private var isVoiceOverOn
    @State private var screenHeight: CGFloat = 0
    @State private var headerHeight: CGFloat = 1
    @State private var position: CGFloat = 0
    /// How far the header has moved up, following the page.
    @State private var lift: CGFloat = 0

    func body(content: Content) -> some View {
        content
            .withoutSystemTopBlur()
            .safeAreaInset(edge: .top, spacing: 0) { frostedHeader }
            .onGeometryChange(for: CGFloat.self) { page in
                page.size.height + page.safeAreaInsets.top + page.safeAreaInsets.bottom
            } action: { height in
                screenHeight = height
            }
            .onScrollGeometryChange(for: CGFloat.self) { [screenHeight] page in
                let end = page.contentSize.height - screenHeight
                return max(min(page.contentOffset.y, end) + page.contentInsets.top, 0)
            } action: { _, newPosition in
                follow(newPosition)
            }
            .onScrollPhaseChange { _, phase in
                if phase == .idle { settle() }
            }
            .onDisappear {
                lift = 0
                isTabBarHidden.wrappedValue = false
            }
    }

    private var frostedHeader: some View {
        header
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { headerHeight = $0 }
            .opacity(1 - 1.5 * lift / headerHeight)
            .offset(y: -lift)
            .background {
                Rectangle()
                    .fill(.ultraThinMaterial)
                    .opacity(min((position - lift) / 16, 1) * (1 - lift / headerHeight))
                    .padding(.bottom, lift)
                    .ignoresSafeArea(edges: .top)
            }
    }

    private func follow(_ newPosition: CGFloat) {
        let canHide = hidesOnScroll && horizontalSizeClass == .compact && !isVoiceOverOn
        lift = canHide ? min(max(lift + newPosition - position, 0), headerHeight, newPosition) : 0
        position = newPosition
        hideTabBar(lift > headerHeight / 2)
    }

    private func settle() {
        let hides = lift > headerHeight / 2 && position >= headerHeight
        withAnimation(.easeOut(duration: 0.2)) { lift = hides ? headerHeight : 0 }
        hideTabBar(hides)
    }

    private func hideTabBar(_ isHidden: Bool) {
        guard isTabBarHidden.wrappedValue != isHidden else { return }
        withAnimation(.easeOut(duration: 0.2)) { isTabBarHidden.wrappedValue = isHidden }
    }
}
