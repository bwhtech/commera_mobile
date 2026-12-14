import SwiftUI

/// Animated Commera delivery box opening loading state (4-frame Nano Banana illustration sequence).
/// Cycles smoothly across closed → lifting → open with warm glow → settling, with full Reduce Motion support.
struct CommeraLoadingView: View {
    let title: String
    var subtitle: String? = nil
    var boxSize: Double = 112

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private let frames: [ImageResource] = [
        .commeraBoxLoad1,
        .commeraBoxLoad2,
        .commeraBoxLoad3,
        .commeraBoxLoad4
    ]

    var body: some View {
        VStack(spacing: CommeraTheme.Spacing.md) {
            if reduceMotion {
                Image(.commeraBoxLoad3)
                    .resizable()
                    .scaledToFit()
                    .frame(width: boxSize, height: boxSize)
                    .accessibilityHidden(true)
            } else {
                TimelineView(.periodic(from: .now, by: 0.36)) { timeline in
                    let step = Int(timeline.date.timeIntervalSinceReferenceDate / 0.36) % frames.count
                    let verticalOffset: Double = switch step {
                    case 1: -5
                    case 2: -7
                    case 3: -2
                    default: 0
                    }

                    let shadowScale: Double = switch step {
                    case 1: 0.86
                    case 2: 0.80
                    case 3: 0.92
                    default: 1.0
                    }

                    ZStack(alignment: .bottom) {
                        Ellipse()
                            .fill(.black.opacity(0.10))
                            .frame(width: boxSize * 0.56, height: boxSize * 0.12)
                            .blur(radius: 4)
                            .scaleEffect(shadowScale)
                            .offset(y: -4)

                        ZStack {
                            ForEach(frames.indices, id: \.self) { index in
                                Image(frames[index])
                                    .resizable()
                                    .scaledToFit()
                                    .opacity(index == step ? 1 : 0)
                            }
                        }
                        .frame(width: boxSize, height: boxSize)
                        .offset(y: verticalOffset)
                    }
                    .animation(.easeInOut(duration: 0.24), value: step)
                }
                .accessibilityHidden(true)
            }

            VStack(spacing: CommeraTheme.Spacing.xs) {
                Text(title)
                    .font(.headline.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)

                if let subtitle {
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                        .multilineTextAlignment(.center)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, CommeraTheme.Spacing.xl)
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    CommeraLoadingView(
        title: "Loading orders",
        subtitle: "Syncing your store queue..."
    )
    .padding()
    .background(CommeraTheme.Colors.surface)
}
