import SwiftUI

/// Change against the previous period as a small tinted pill: `+18.6%`, `-3.7%`, or a gray `0%`.
struct TrendBadgeView: View {
    let deltaPercent: Double

    private var isFlat: Bool {
        abs(deltaPercent) < 0.05
    }

    var body: some View {
        StatusPillView(
            text: (isFlat ? 0 : deltaPercent / 100).formatted(.percent.precision(.fractionLength(0 ... 1)).sign(strategy: .always(includingZero: false))),
            tone: isFlat ? .gray : deltaPercent > 0 ? .green : .red,
            showsDot: false
        )
        .monospacedDigit()
        .accessibilityLabel(isFlat ? "No change" : "\(deltaPercent > 0 ? "Up" : "Down") \(abs(deltaPercent).formatted()) percent")
    }
}

#Preview {
    HStack(spacing: 20) {
        TrendBadgeView(deltaPercent: 18.6)
        TrendBadgeView(deltaPercent: -3.7)
    }
    .padding()
}
