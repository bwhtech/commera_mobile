import SwiftUI

/// Three solid cards trade places in a shallow arc, one per beat.
struct CatalogShuffleLoader: View {
    let elapsed: TimeInterval

    private static let cards: [ImageResource] = [.loaderShirt, .loaderHeadphones, .loaderPlant]

    var body: some View {
        let beat = elapsed / 1.4
        let index = Int(beat) % Self.cards.count
        let phase = beat - floor(beat)
        // Start moving even on fast loads, then rest on the next product.
        let slideEnd = 0.64
        let t = min(1, phase / slideEnd)
        let rest = max(0, phase - slideEnd) / (1 - slideEnd)
        let progress = t * t * (3 - 2 * t)
        let arc = sin(.pi * progress)

        GeometryReader { geometry in
            ZStack {
                Ellipse()
                    .fill(.black.opacity(0.14))
                    .frame(width: 112, height: 14)
                    .blur(radius: 6)
                    .scaleEffect(x: 1 + 0.4 * arc, y: 1)
                    .offset(y: 77)

                ZStack {
                    // Change drawing order only when the departing card clears the stack.
                    card(index, depth: 2 * progress, arc: arc, departing: true)
                        .zIndex(progress < 0.5 ? 2 : -1)
                    card(index + 2, depth: 2 - progress, arc: arc)
                    card(index + 1, depth: 1 - progress, arc: arc)
                }
                .offset(y: -2 * sin(phase * 2 * .pi))

                Image(systemName: "sparkle")
                    .font(.system(size: 19))
                    .foregroundStyle(.orange)
                    .scaleEffect(sin(rest * .pi))
                    .offset(x: -77, y: -46 - 10 * rest)
            }
            .frame(width: 200, height: 200)
            .scaleEffect(geometry.size.width / 200, anchor: .topLeading)
        }
    }

    private func card(_ index: Int, depth: Double, arc: Double, departing: Bool = false) -> some View {
        let x = -11 + 12 * depth + (departing ? -51 : 47 - 4 * depth) * arc
        let y = 5 - 9 * depth + (departing ? -12 : 7) * arc
        let tilt = -5 + 7 * depth - (departing ? 10 * arc : 0)

        return Image(Self.cards[index % Self.cards.count])
            .resizable()
            .frame(width: 110, height: 132)
            .shadow(color: .black.opacity(0.10), radius: 3, y: 2)
            .scaleEffect(1 - 0.055 * depth - 0.12 * arc)
            .rotation3DEffect(.degrees(-9 - 14 * arc), axis: (x: 0.25, y: 1, z: 0), perspective: 0.35)
            .rotationEffect(.degrees(tilt))
            .offset(x: x, y: y)
    }
}
