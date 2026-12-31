import SwiftUI

/// Grey shapes in the layout of the page that is loading.
struct LoadingSkeletonView: View {
    enum Layout {
        case rows
        case home
    }

    let title: String
    var layout: Layout = .rows
    var rows = 6

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isDimmed = false

    var body: some View {
        VStack(alignment: .leading, spacing: 24) {
            switch layout {
            case .rows:
                ForEach(0 ..< rows, id: \.self) { _ in row(photoSize: 56) }
            case .home:
                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
                    block().frame(width: 88, height: 14)
                    block().frame(width: 184, height: 36)
                    block(radius: CommeraTheme.Radii.control).frame(height: 176)
                    HStack {
                        ForEach(0 ..< 3, id: \.self) { _ in
                            lines(width: 72).frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                }
                block().frame(width: 152, height: 20)
                ForEach(0 ..< 3, id: \.self) { _ in row(photoSize: 52) }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .opacity(isDimmed ? 0.5 : 1)
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.9).repeatForever(), value: isDimmed)
        .onAppear { isDimmed = !reduceMotion }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
    }

    private func row(photoSize: Double) -> some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            block(radius: CommeraTheme.Radii.control).frame(width: photoSize, height: photoSize)
            lines()
            Spacer()
            block().frame(width: 48, height: 14)
        }
    }

    private func lines(width: Double = 136) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
            block().frame(width: width, height: 14)
            block().frame(width: width * 0.65, height: 12)
        }
    }

    private func block(radius: Double = 6) -> some View {
        RoundedRectangle(cornerRadius: radius).fill(CommeraTheme.Colors.line)
    }
}

private struct FadeInAfterLoading: ViewModifier {
    let isLoading: Bool

    func body(content: Content) -> some View {
        content.keyframeAnimator(initialValue: 1.0, trigger: isLoading) { view, opacity in
            view.opacity(isLoading ? 1 : opacity)
        } keyframes: { _ in
            MoveKeyframe(0)
            CubicKeyframe(1, duration: 0.2)
        }
    }
}

extension View {
    func fadesInAfter(isLoading: Bool) -> some View {
        modifier(FadeInAfterLoading(isLoading: isLoading))
    }
}

#Preview {
    LoadingSkeletonView(title: "Loading store", layout: .home)
        .padding()
}
