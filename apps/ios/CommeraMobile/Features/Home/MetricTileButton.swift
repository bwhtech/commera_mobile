import CommeraCore
import SwiftUI

/// Secondary KPI column below the Home sales chart (prototype `.metrics .col`);
/// tapping swaps the active chart metric. Sits directly on the page.
struct MetricTileButton: View {
    let metric: MetricSummary
    var showsTrend = true
    let onSelect: () -> Void

    var body: some View {
        if metric.series.isEmpty {
            figures
                .accessibilityElement(children: .combine)
        } else {
            Button(action: onSelect) { figures }
                .buttonStyle(.plain)
                .accessibilityHint("Shows \(metric.label) on the chart")
        }
    }

    private var figures: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(metric.label)
                .font(.subheadline)
                .foregroundStyle(CommeraTheme.Colors.sub)
                .lineLimit(1)

            Text(metric.formattedValue)
                .font(.title3.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .contentTransition(.numericText())

            TrendBadgeView(deltaPercent: metric.deltaPercent ?? 0)
                .opacity(showsTrend && metric.deltaPercent != nil ? 1 : 0)
        }
        .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
        .contentShape(.rect)
    }
}

#Preview {
    MetricTileButton(
        metric: MetricSummary(
            kind: .totalSales,
            label: "Orders",
            value: 38,
            formattedValue: "38",
            deltaPercent: 12,
            series: [],
            priorSeries: []
        )
    ) {}
    .padding()
}
