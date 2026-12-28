import SwiftUI

/// Original floating glass navigation pill (Home, Orders, Products, Menu)
/// using the exact Commera prototype vector icons.
struct FloatingTabBarView: View {
    @Binding var selectedTab: AppTab

    @Namespace private var activeTabNamespace
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 10) {
            HStack(spacing: 0) {
                ForEach(AppTab.allCases) { tab in
                    let isSelected = selectedTab == tab

                    Button {
                        selectTab(tab)
                    } label: {
                        VStack(spacing: 3) {
                            Image(tab.iconResource)
                                .resizable()
                                .scaledToFit()
                                .frame(width: 24, height: 24)

                            Text(tab.title)
                                .font(.caption)
                                .fontWeight(isSelected ? .semibold : .medium)
                                .lineLimit(1)
                                .minimumScaleFactor(0.75)
                        }
                        .foregroundStyle(isSelected ? CommeraTheme.Colors.hot : CommeraTheme.Colors.ink)
                        .frame(maxWidth: .infinity)
                        .frame(height: 54)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(CommeraTheme.Colors.tint)
                                    .matchedGeometryEffect(id: "activeTabPill", in: activeTabNamespace)
                            }
                        }
                        .contentShape(.capsule)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
            .padding(5)
            .background(.ultraThinMaterial, in: .capsule)
            .overlay {
                Capsule()
                    .strokeBorder(CommeraTheme.Colors.line.opacity(0.75), lineWidth: 1)
            }
            .shadow(color: .black.opacity(0.08), radius: 14, y: 4)
        }
        .padding(.horizontal, 14)
        .padding(.top, 14)
        .padding(.bottom, 4)
        .background {
            LinearGradient(
                stops: [
                    .init(color: CommeraTheme.Colors.paper.opacity(0), location: 0),
                    .init(color: CommeraTheme.Colors.paper.opacity(0.88), location: 0.45),
                    .init(color: CommeraTheme.Colors.paper, location: 0.95)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea(edges: .bottom)
        }
    }

    private func selectTab(_ tab: AppTab) {
        if reduceMotion {
            selectedTab = tab
        } else {
            withAnimation(.snappy(duration: 0.28)) {
                selectedTab = tab
            }
        }
    }
}

#Preview {
    @Previewable @State var selectedTab: AppTab = .home
    ZStack(alignment: .bottom) {
        CommeraTheme.Colors.paper.ignoresSafeArea()
        FloatingTabBarView(selectedTab: $selectedTab)
    }
}
