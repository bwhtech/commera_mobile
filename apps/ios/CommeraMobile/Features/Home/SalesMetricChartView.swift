import Charts
import CommeraCore
import SwiftUI

/// Smooth Commera orange line/area chart with dashed previous-period comparison line.
struct SalesMetricChartView: View {
    let metric: MetricSummary
    let axisLabels: [String]

    @State private var selectedIndex: Int?

    private var points: [SalesChartPoint] {
        metric.series.indices.map { index in
            let prior = index < metric.priorSeries.count ? metric.priorSeries[index] : 0
            return SalesChartPoint(
                id: index,
                index: index,
                currentValue: metric.series[index],
                priorValue: prior
            )
        }
    }

    var body: some View {
        VStack(spacing: CommeraTheme.Spacing.sm) {
            Chart(points) { point in
                LineMark(
                    x: .value("Time", point.index),
                    y: .value("Previous", point.priorValue),
                    series: .value("Series", "Previous")
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(CommeraTheme.Colors.sub.opacity(0.45))
                .lineStyle(StrokeStyle(lineWidth: 1.8, lineCap: .round, dash: [4, 5]))

                AreaMark(
                    x: .value("Time", point.index),
                    y: .value("Current", point.currentValue)
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(
                    LinearGradient(
                        colors: [
                            CommeraTheme.Colors.brand.opacity(0.24),
                            CommeraTheme.Colors.brand.opacity(0.01)
                        ],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                )

                LineMark(
                    x: .value("Time", point.index),
                    y: .value("Current", point.currentValue),
                    series: .value("Series", "Current")
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(CommeraTheme.Colors.brand)
                .lineStyle(StrokeStyle(lineWidth: 3, lineCap: .round))

                if let activeIndex = selectedIndex ?? points.last?.index,
                   point.index == activeIndex {
                    PointMark(
                        x: .value("Time", point.index),
                        y: .value("Current", point.currentValue)
                    )
                    .symbol {
                        ZStack {
                            Circle()
                                .fill(CommeraTheme.Colors.brand.opacity(0.20))
                                .frame(width: 20, height: 20)
                            Circle()
                                .fill(CommeraTheme.Colors.paper)
                                .frame(width: 12, height: 12)
                            Circle()
                                .fill(CommeraTheme.Colors.brand)
                                .frame(width: 7.5, height: 7.5)
                        }
                    }
                }
            }
            .chartXSelection(value: $selectedIndex)
            .chartXAxis(.hidden)
            .chartYAxis {
                AxisMarks(values: .automatic(desiredCount: 4)) { _ in
                    AxisGridLine(stroke: StrokeStyle(lineWidth: 1, dash: [3, 4]))
                        .foregroundStyle(CommeraTheme.Colors.line)
                }
            }
            .chartYScale(domain: 0 ... 105)
            .frame(height: 112)
            .accessibilityLabel("\(metric.label) trend chart")

            HStack {
                ForEach(axisLabels, id: \.self) { label in
                    Text(label)
                        .font(.footnote)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                    if label != axisLabels.last {
                        Spacer()
                    }
                }
            }
        }
    }
}

#Preview {
    SalesMetricChartView(
        metric: MetricSummary(
            kind: .totalSales,
            label: "Total sales",
            value: 4286.5,
            formattedValue: "$4,286.50",
            deltaPercent: 18.6,
            series: [7, 10, 9, 24, 30, 26, 22, 32, 48, 49, 44, 55, 72, 70, 62, 69, 83, 81, 75, 92, 98],
            priorSeries: [9, 15, 12, 17, 14, 31, 34, 32, 28, 34, 52, 48, 54, 46, 47, 63, 59, 61, 72, 64, 69]
        ),
        axisLabels: ["12 AM", "3 AM", "6 AM", "9 AM"]
    )
    .padding()
}
