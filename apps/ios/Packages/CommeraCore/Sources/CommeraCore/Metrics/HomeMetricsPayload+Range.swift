import Foundation

extension HomeMetricsPayload {
    /// The same store figures for a shorter range, worked out from the daily values already loaded.
    public func showing(_ range: MetricsRange) -> HomeMetricsPayload {
        let count = range == .today ? 1 : 7
        guard range != .last30Days, let days = metric(for: .totalSales)?.days, days.count >= 14, days.allSatisfy({ $0.value != nil }) else { return self }
        return HomeMetricsPayload(
            storeName: storeName,
            currency: currency,
            range: range,
            axisLabels: days.suffix(7).enumerated().filter { $0.offset.isMultiple(of: 2) }.map(\.element.label),
            metrics: metrics.filter { $0.kind != .conversion }.map { $0.showing(lastDays: count, currency: currency) }.withAverageOrder(currency: currency),
            attention: attention,
            topProducts: topProducts,
            salesToday: salesToday
        )
    }
}

private extension MetricSummary {
    func showing(lastDays count: Int, currency: String) -> MetricSummary {
        guard let days, !days.isEmpty else { return self }
        let values = days.compactMap(\.value)
        let current = values.suffix(count).reduce(0, +)
        let previous = values.dropLast(count).suffix(count).reduce(0, +)
        return MetricSummary(
            kind: kind,
            label: label,
            value: current,
            formattedValue: kind == .totalSales ? current.formatted(.storeCurrency(currency)) : Int(current.rounded()).formatted(.number),
            deltaPercent: previous > 0 ? (current - previous) / previous * 100 : nil,
            series: series.isEmpty ? [] : LiveMetricsRepository.scaled(Array(values.suffix(7))),
            priorSeries: [],
            days: days.suffix(7)
        )
    }
}

extension [MetricSummary] {
    /// Adds revenue per order after Orders, with its change worked out from the other two changes.
    func withAverageOrder(currency: String) -> [MetricSummary] {
        guard let sales = first(where: { $0.kind == .totalSales }), let index = firstIndex(where: { $0.kind == .orders }) else { return self }
        let orders = self[index]
        let average = orders.value > 0 ? sales.value / orders.value : 0
        let days = zip(sales.days ?? [], orders.days ?? []).map { sales, orders in
            let value = (orders.value ?? 0) > 0 ? (sales.value ?? 0) / (orders.value ?? 1) : 0
            return MetricDay(label: sales.label, value: value, formattedValue: value > 0 ? value.formatted(.storeCurrency(currency)) : "No orders")
        }
        var change: Double?
        if average > 0, let salesChange = sales.deltaPercent, let ordersChange = orders.deltaPercent, ordersChange > -100 {
            change = ((100 + salesChange) / (100 + ordersChange) - 1) * 100
        }
        var metrics = self
        metrics.insert(
            MetricSummary(
                kind: .conversion,
                label: "Average order",
                value: average,
                formattedValue: average.formatted(.storeCurrency(currency)),
                deltaPercent: change,
                series: sales.series.isEmpty ? [] : LiveMetricsRepository.scaled(days.compactMap(\.value)),
                priorSeries: [],
                days: days.isEmpty ? nil : days
            ),
            at: index + 1
        )
        return metrics
    }
}
