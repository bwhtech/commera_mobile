import SwiftUI

/// Plain green/red percentage delta (`↗ 18.6%` / `↘ 3.7%`) matching the prototype `.trend`.
struct TrendBadgeView: View {
    let deltaPercent: Double
    var font: Font = .subheadline.bold()

    private var isPositive: Bool {
        deltaPercent >= 0
    }

    var body: some View {
        HStack(spacing: 3) {
            Image(systemName: isPositive ? "arrow.up.right" : "arrow.down.right")
                .imageScale(.small)
                .fontWeight(.heavy)
            Text(abs(deltaPercent) / 100.0, format: .percent.precision(.fractionLength(0 ... 1)))
                .monospacedDigit()
        }
        .font(font)
        .foregroundStyle(isPositive ? CommeraTheme.Colors.good : CommeraTheme.Colors.bad)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(isPositive ? "Up \(abs(deltaPercent).formatted()) percent" : "Down \(abs(deltaPercent).formatted()) percent")
    }
}

#Preview {
    HStack(spacing: 20) {
        TrendBadgeView(deltaPercent: 18.6)
        TrendBadgeView(deltaPercent: -3.7)
    }
    .padding()
}
