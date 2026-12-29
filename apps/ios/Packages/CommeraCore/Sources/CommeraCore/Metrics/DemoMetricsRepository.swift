import Foundation

/// Deterministic demo metrics matching the interactive Original prototype for offline preview and tests.
public struct DemoMetricsRepository: MetricsRepositoryProtocol {
    public init() {}

    public func fetchMetrics(for store: StoreAccount, range: MetricsRange) async throws -> HomeMetricsPayload {
        let isSecondaryStore = store.siteOrigin == StoreAccount.hearthAndKilnDemo.siteOrigin
        let scale = isSecondaryStore ? 0.72 : 1.0

        let axisLabels: [String] = switch range {
        case .today: ["12 AM", "3 AM", "6 AM", "9 AM"]
        case .yesterday: ["12 AM", "8 AM", "4 PM", "11 PM"]
        case .last7Days: ["Dec 8", "Dec 10", "Dec 12", "Dec 14"]
        case .last30Days: ["Nov 15", "Nov 25", "Dec 5", "Dec 14"]
        }

        let (sales, salesDelta, orders, ordersDelta, sessions, sessionsDelta, conversion, conversionDelta):
            (Double, Double, Int, Double, Int, Double, Double, Double) = switch range {
        case .today:
            (4286.50 * scale, 18.6, Int(round(38 * scale)), 12.0, Int(round(1248 * scale)), 8.4, 3.05, 3.2)
        case .yesterday:
            (5621.00 * scale, 6.5, Int(round(52 * scale)), 4.0, Int(round(1721 * scale)), 8.0, 3.02, -3.7)
        case .last7Days:
            (32856.00 * scale, 12.4, Int(round(302 * scale)), 8.0, Int(round(10413 * scale)), 11.0, 2.90, -2.7)
        case .last30Days:
            (128420.00 * scale, 23.8, Int(round(1142 * scale)), 16.0, Int(round(36405 * scale)), 12.0, 3.14, 3.6)
        }

        let rangeSeed = Double(MetricsRange.allCases.firstIndex(of: range) ?? 0) * 4.0 + (isSecondaryStore ? 3.0 : 0.0)

        let metrics = [
            MetricSummary(
                kind: .totalSales,
                label: "Total sales",
                value: sales,
                formattedValue: sales.formatted(.currency(code: store.currencyCode)),
                deltaPercent: salesDelta,
                series: Self.makeSeries(seed: rangeSeed, prior: false),
                priorSeries: Self.makeSeries(seed: rangeSeed, prior: true),
                days: Self.makeDays(seed: rangeSeed, total: sales) { $0.formatted(.currency(code: store.currencyCode)) }
            ),
            MetricSummary(
                kind: .orders,
                label: "Orders",
                value: Double(orders),
                formattedValue: orders.formatted(.number),
                deltaPercent: ordersDelta,
                series: Self.makeSeries(seed: rangeSeed + 1, prior: false),
                priorSeries: Self.makeSeries(seed: rangeSeed + 1, prior: true),
                days: Self.makeDays(seed: rangeSeed + 1, total: Double(orders)) { Int($0.rounded()).formatted(.number) }
            ),
            MetricSummary(
                kind: .sessions,
                label: "Sessions",
                value: Double(sessions),
                formattedValue: sessions.formatted(.number),
                deltaPercent: sessionsDelta,
                series: Self.makeSeries(seed: rangeSeed + 2, prior: false),
                priorSeries: Self.makeSeries(seed: rangeSeed + 2, prior: true),
                days: Self.makeDays(seed: rangeSeed + 2, total: Double(sessions)) { Int($0.rounded()).formatted(.number) }
            ),
            MetricSummary(
                kind: .conversion,
                label: "Conversion",
                value: conversion,
                formattedValue: "\((conversion / 100.0).formatted(.percent.precision(.fractionLength(2))))",
                deltaPercent: conversionDelta,
                series: Self.makeSeries(seed: rangeSeed + 3, prior: false),
                priorSeries: Self.makeSeries(seed: rangeSeed + 3, prior: true),
                days: Self.makeDays(seed: rangeSeed + 3, total: conversion * 30) { ($0 / 100).formatted(.percent.precision(.fractionLength(2))) }
            )
        ]

        let attention = isSecondaryStore
            ? AttentionCounts(ordersToShip: 3, unpaidOrders: 1, lowStock: 4)
            : AttentionCounts(ordersToShip: 6, unpaidOrders: 2, lowStock: 5)

        let units: [Int] = switch range {
        case .today: [12, 9, 8]
        case .yesterday: [18, 11, 7]
        case .last7Days: [64, 48, 35]
        case .last30Days: [201, 188, 121]
        }

        let topProducts = isSecondaryStore
            ? [
                TopProductMetric(id: "SAV-EVERYDAY-MUG-WHITE", title: "Everyday Mug", optionLabel: "White", unitsSold: units[0], revenue: Double(units[0]) * 18, swatchHex: "#eceae4", imagePath: "mug"),
                TopProductMetric(id: "SAV-WOOD-STOOL-GREY", title: "Wood Stool", optionLabel: "Grey", unitsSold: units[1], revenue: Double(units[1]) * 79, swatchHex: "#b9bcc0", imagePath: "stool"),
                TopProductMetric(id: "SAV-AMBER-CANDLE", title: "Amber Candle", optionLabel: nil, unitsSold: units[2], revenue: Double(units[2]) * 28, swatchHex: "#e8e0cc", imagePath: "candle")
            ]
            : [
                TopProductMetric(id: "SAV-STUDIO-CHAIR-BLACK", title: "Studio Chair", optionLabel: "Black", unitsSold: units[0], revenue: Double(units[0]) * 189, swatchHex: "#2b2d30", imagePath: "chair"),
                TopProductMetric(id: "SAV-DOME-PENDANT-BRASS", title: "Dome Pendant", optionLabel: "Brass", unitsSold: units[1], revenue: Double(units[1]) * 145, swatchHex: "#b0894f", imagePath: "pendant"),
                TopProductMetric(id: "SAV-ROUND-VASE-IVORY", title: "Round Vase", optionLabel: "Ivory", unitsSold: units[2], revenue: Double(units[2]) * 68, swatchHex: "#e8e0d2", imagePath: "vase")
            ]

        return HomeMetricsPayload(
            storeName: store.storeName,
            currency: store.currencyCode,
            range: range,
            axisLabels: axisLabels,
            metrics: metrics,
            attention: attention,
            topProducts: topProducts,
            salesToday: 4286.50 * scale
        )
    }

    private static func makeDays(seed: Double, total: Double, format: (Double) -> String) -> [MetricDay] {
        let series = makeSeries(seed: seed, prior: false)
        let sum = series.reduce(0, +)
        return series.enumerated().map { index, value in
            MetricDay(label: index < 16 ? "Nov \(index + 15)" : "Dec \(index - 15)", formattedValue: format(total * value / sum))
        }
    }

    private static func makeSeries(seed: Double, prior: Bool) -> [Double] {
        let base: [Double] = prior
            ? [9, 15, 12, 17, 14, 31, 34, 32, 28, 34, 52, 48, 54, 46, 47, 63, 59, 61, 72, 64, 69]
            : [7, 9, 10, 10, 20, 27, 29, 27, 24, 24, 31, 41, 48, 49, 46, 48, 56, 67, 71, 69, 64, 65, 71, 81, 82, 80, 75, 86, 94, 98]
        let effectiveSeed = seed + (prior ? 9.0 : 0.0)
        return base.enumerated().map { index, value in
            let offset = effectiveSeed == 0 ? 0 : sin(effectiveSeed * 1.6 * Double(index)) * 10.0
            return min(99, max(3, value + offset))
        }
    }
}
