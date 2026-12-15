import SwiftUI

struct CommeraLoadingView: View {
    enum Illustration {
        case storefront
        case catalogShuffle
        case onTheMove
    }

    let title: String
    var illustration: Illustration = .storefront
    var size: Double = 112

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @State private var start = Date.now

    var body: some View {
        VStack(spacing: CommeraTheme.Spacing.md) {
            TimelineView(.animation(minimumInterval: 1.0 / 60, paused: reduceMotion || scenePhase != .active)) { timeline in
                let elapsed = reduceMotion ? 0 : max(0, timeline.date.timeIntervalSince(start))
                switch illustration {
                case .storefront:
                    StorefrontLoader(elapsed: elapsed)
                case .catalogShuffle:
                    CatalogShuffleLoader(elapsed: elapsed)
                case .onTheMove:
                    OnTheMoveLoader(elapsed: elapsed)
                }
            }
            .frame(width: size, height: size)
            .accessibilityHidden(true)

            Text(title)
                .font(.headline.bold())
                .foregroundStyle(CommeraTheme.Colors.ink)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, CommeraTheme.Spacing.xl)
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    VStack {
        CommeraLoadingView(title: "Loading store")
        CommeraLoadingView(title: "Loading catalog", illustration: .catalogShuffle)
        CommeraLoadingView(title: "Loading orders", illustration: .onTheMove)
        CommeraLoadingView(title: "Loading notifications", size: 72)
    }
    .padding()
    .background(CommeraTheme.Colors.surface)
}
