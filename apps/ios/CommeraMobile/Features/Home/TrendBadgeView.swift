import SwiftUI

/// Change against the previous period as small colored text: `+18.6%`, `-3.7%`, or a gray `0%`.
struct TrendBadgeView: View {
    let deltaPercent: Double

    private var isFlat: Bool {
        abs(deltaPercent) < 0.05
    }

    var body: some View {
        Text((isFlat ? 0 : deltaPercent / 100).formatted(.percent.precision(.fractionLength(0 ... 1)).sign(strategy: .always(includingZero: false))))
            .font(.footnote.weight(.semibold))
            .foregroundStyle(isFlat ? CommeraTheme.Colors.sub : deltaPercent > 0 ? CommeraTheme.Colors.good : CommeraTheme.Colors.bad)
            .monospacedDigit()
            .accessibilityLabel(isFlat ? "No change" : "\(deltaPercent > 0 ? "Up" : "Down") \(abs(deltaPercent).formatted(.number.precision(.fractionLength(0 ... 1)))) percent")
    }
}

#Preview {
    HStack(spacing: 20) {
        TrendBadgeView(deltaPercent: 18.6)
        TrendBadgeView(deltaPercent: -3.7)
    }
    .padding()
}
