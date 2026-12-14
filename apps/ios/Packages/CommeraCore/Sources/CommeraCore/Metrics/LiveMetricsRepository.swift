import Foundation

/// Live metrics repository backed by a real Commera Frappe site.
/// Prefers `mobile.get_metrics` when available and seamlessly falls back to existing
/// `orders.get_overview` + `catalog.get_top_products` endpoints so stock Commera sites work out of the box.
/// The fallback also reads `orders.get_orders(page_length=1).tab_counts` for real To ship / Unpaid counts
/// and `analytics.get_revenue_report` for a real monthly sales curve when the store has revenue.
public struct LiveMetricsRepository: MetricsRepositoryProtocol {
    private let clientFactory: @Sendable (StoreAccount) throws -> any CommeraAPIClientProtocol

    public init(clientFactory: @escaping @Sendable (StoreAccount) throws -> any CommeraAPIClientProtocol) {
        self.clientFactory = clientFactory
    }

    public func fetchMetrics(for store: StoreAccount, range: MetricsRange) async throws -> HomeMetricsPayload {
        let client = try clientFactory(store)
        let compactEndpoint = CommeraEndpoint(
            methodPath: "mobile.get_metrics",
            queryItems: [URLQueryItem(name: "range", value: range.rawValue)]
        )

        do {
            return try await client.request(compactEndpoint, as: HomeMetricsPayload.self)
        } catch CommeraAPIError.unauthorized {
            throw CommeraAPIError.unauthorized
        } catch {
            // Fall back to existing Commera admin endpoints present on every Commera bench.
            async let homeTask = client.request(.getHome, as: AdminHomeResponse.self)
            async let overviewTask = client.request(.getOverview, as: AdminOverviewResponse.self)
            async let topProductsTask = client.request(.getTopProducts, as: AdminTopProductsResponse.self)
            async let orderCountsTask = client.request(.orders(pageLength: 1), as: OrderListPage.self)
            async let revenueTask = client.request(.revenueReport(months: 12), as: AdminRevenueReport.self)

            let home = try? await homeTask
            let overview = try await overviewTask
            let topProducts = try? await topProductsTask
            let orderCounts = try? await orderCountsTask
            let revenueReport = try? await revenueTask

            return Self.composePayload(
                store: store,
                resolvedStoreName: home?.storeName,
                range: range,
                overview: overview,
                topProducts: topProducts,
                orderCounts: orderCounts,
                revenueReport: revenueReport
            )
        }
    }

    static func composePayload(
        store: StoreAccount,
        resolvedStoreName: String? = nil,
        range: MetricsRange,
        overview: AdminOverviewResponse,
        topProducts: AdminTopProductsResponse?,
        orderCounts: OrderListPage? = nil,
        revenueReport: AdminRevenueReport? = nil
    ) -> HomeMetricsPayload {
        let revenue = overview.stat(forKey: "revenue")?.value ?? 0
        let revenueDelta = overview.stat(forKey: "revenue")?.delta ?? 0
        let orders = overview.stat(forKey: "orders")?.value ?? 0
        let ordersDelta = overview.stat(forKey: "orders")?.delta ?? 0
        let toShip = Int(overview.stat(forKey: "to_fulfil")?.value ?? 0)
        let productsLive = overview.stat(forKey: "products_live")?.value ?? 0
        let productsLiveDelta = overview.stat(forKey: "products_live")?.delta ?? 0

        let currency = overview.currency.isEmpty ? store.currencyCode : overview.currency
        let flatSeries = Array(repeating: revenue > 0 ? 55.0 : 8.0, count: 12)
        let priorSeries = Array(repeating: revenue > 0 ? 42.0 : 8.0, count: 12)
        let revenueCurve = revenueReport.flatMap(Self.makeRevenueCurve)
        let salesSeries = revenueCurve?.sales ?? flatSeries
        let salesPriorSeries = revenueCurve?.salesPrior ?? priorSeries
        let ordersSeries = revenueCurve?.orders ?? flatSeries
        let ordersPriorSeries = revenueCurve?.ordersPrior ?? priorSeries

        let metrics = [
            MetricSummary(
                kind: .totalSales,
                label: "Revenue (\(overview.windowDays)d)",
                value: revenue,
                formattedValue: revenue.formatted(.currency(code: currency)),
                deltaPercent: revenueDelta,
                series: salesSeries,
                priorSeries: salesPriorSeries
            ),
            MetricSummary(
                kind: .orders,
                label: "Orders",
                value: orders,
                formattedValue: Int(orders).formatted(.number),
                deltaPercent: ordersDelta,
                series: ordersSeries,
                priorSeries: ordersPriorSeries
            ),
            MetricSummary(
                kind: .sessions,
                label: "Products live",
                value: productsLive,
                formattedValue: Int(productsLive).formatted(.number),
                deltaPercent: productsLiveDelta,
                series: flatSeries,
                priorSeries: priorSeries
            ),
            MetricSummary(
                kind: .conversion,
                label: "Low stock",
                value: Double(overview.runningLowTotal),
                formattedValue: overview.runningLowTotal.formatted(.number),
                deltaPercent: 0,
                series: flatSeries,
                priorSeries: priorSeries
            )
        ]

        let mappedTopProducts = (topProducts?.products ?? []).prefix(5).map { item in
            TopProductMetric(
                id: item.name,
                title: item.title,
                optionLabel: item.stock.map { "\(Int($0)) in stock" },
                unitsSold: item.units,
                revenue: item.revenue,
                swatchHex: "#ef6c13",
                imagePath: item.image
            )
        }

        let displayStoreName: String
        if let resolvedStoreName, !resolvedStoreName.isEmpty {
            displayStoreName = resolvedStoreName
        } else {
            displayStoreName = store.storeName
        }

        return HomeMetricsPayload(
            storeName: displayStoreName,
            currency: currency,
            range: range,
            axisLabels: revenueCurve?.axisLabels ?? ["Start", "", "", "Today"],
            metrics: metrics,
            attention: AttentionCounts(
                ordersToShip: orderCounts?.count(for: .toShip) ?? toShip,
                unpaidOrders: orderCounts?.count(for: .unpaid) ?? overview.needsAttentionTotal,
                lowStock: overview.runningLowTotal
            ),
            topProducts: mappedTopProducts
        )
    }

    /// Monthly revenue and order curves scaled into the Home chart's 0–100 domain, with the prior period
    /// drawn as the same shape scaled by the previous window's total. `nil` when the store has no revenue yet.
    static func makeRevenueCurve(
        _ report: AdminRevenueReport
    ) -> (sales: [Double], salesPrior: [Double], orders: [Double], ordersPrior: [Double], axisLabels: [String])? {
        guard report.hasRevenue, report.months.count >= 2 else { return nil }

        let revenues = report.months.map(\.revenue)
        let orderCounts = report.months.map { Double($0.orders) }
        let revenueRatio = report.revenueTotal > 0 ? report.revenuePrevious / report.revenueTotal : 0
        let ordersRatio = report.ordersTotal > 0 ? report.ordersPrevious / report.ordersTotal : 0

        let (sales, salesPrior) = scaledPair(current: revenues, prior: revenues.map { $0 * revenueRatio })
        let (orders, ordersPrior) = scaledPair(current: orderCounts, prior: orderCounts.map { $0 * ordersRatio })

        let labels = report.months.map(\.label)
        let lastIndex = labels.count - 1
        let axisLabels = [0, lastIndex / 3, (lastIndex * 2) / 3, lastIndex].map { labels[$0] }

        return (sales, salesPrior, orders, ordersPrior, axisLabels)
    }

    private static func scaledPair(current: [Double], prior: [Double]) -> ([Double], [Double]) {
        let peak = max(current.max() ?? 0, prior.max() ?? 0)
        guard peak > 0 else {
            return (current.map { _ in 8 }, prior.map { _ in 8 })
        }
        let scale: (Double) -> Double = { min(98, max(4, $0 / peak * 94 + 4)) }
        return (current.map(scale), prior.map(scale))
    }
}
