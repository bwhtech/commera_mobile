import Foundation

/// Live metrics repository backed by a real Commera Frappe site.
/// Prefers `mobile.get_metrics` when available and seamlessly falls back to existing
/// `orders.get_overview` + `catalog.get_top_products` endpoints so stock Commera sites work out of the box.
/// The fallback also reads `orders.get_orders(page_length=1).tab_counts` for real To ship / Unpaid counts
/// and `analytics.get_revenue_report` for a real daily sales curve when the store has revenue.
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
        } catch CommeraAPIError.offline {
            throw CommeraAPIError.offline
        } catch {
            // Fall back to existing Commera admin endpoints present on every Commera bench.
            async let homeTask = client.request(.getHome, as: AdminHomeResponse.self)
            async let overviewTask = client.request(.getOverview, as: AdminOverviewResponse.self)
            async let topProductsTask = client.request(.getTopProducts, as: AdminTopProductsResponse.self)
            async let orderCountsTask = client.request(.orders(pageLength: 1), as: OrderListPage.self)
            async let revenueTask = client.request(.revenueReport(days: 30), as: AdminRevenueReport.self)
            async let visitsTask = client.request(.storefrontReport(days: 30), as: AdminStorefrontReport.self)

            let home = try? await homeTask
            let overview = try await overviewTask
            let topProducts = try? await topProductsTask
            let orderCounts = try? await orderCountsTask
            let revenueReport = try? await revenueTask
            let visitsReport = try? await visitsTask

            return Self.composePayload(
                store: store,
                resolvedStoreName: home?.storeName,
                range: range,
                overview: overview,
                topProducts: topProducts,
                orderCounts: orderCounts,
                revenueReport: revenueReport,
                visitsReport: visitsReport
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
        revenueReport: AdminRevenueReport? = nil,
        visitsReport: AdminStorefrontReport? = nil
    ) -> HomeMetricsPayload {
        let revenue = overview.stat(forKey: "revenue")?.value ?? 0
        let revenueDelta = overview.stat(forKey: "revenue")?.delta
        let orders = overview.stat(forKey: "orders")?.value ?? 0
        let ordersDelta = overview.stat(forKey: "orders")?.delta
        let toShip = Int(overview.stat(forKey: "to_fulfil")?.value ?? 0)
        let productsLive = overview.stat(forKey: "products_live")?.value ?? 0
        let productsLiveDelta = overview.stat(forKey: "products_live")?.delta

        let currency = overview.currency.isEmpty ? store.currencyCode : overview.currency
        let revenueCurve = revenueReport.flatMap(Self.makeRevenueCurve)
        let salesSeries = revenueCurve?.sales ?? []
        let ordersSeries = revenueCurve?.orders ?? []

        let metrics = [
            MetricSummary(
                kind: .totalSales,
                label: "Revenue",
                value: revenue,
                formattedValue: revenue.formatted(.storeCurrency(currency)),
                deltaPercent: revenueDelta,
                series: salesSeries,
                priorSeries: [],
                days: revenueReport?.months.map { MetricDay(label: $0.label, value: $0.revenue, formattedValue: $0.revenue.formatted(.storeCurrency(currency))) }
            ),
            MetricSummary(
                kind: .orders,
                label: "Orders",
                value: orders,
                formattedValue: Int(orders).formatted(.number),
                deltaPercent: ordersDelta,
                series: ordersSeries,
                priorSeries: [],
                days: revenueReport?.months.map { MetricDay(label: $0.label, value: Double($0.orders), formattedValue: $0.orders.formatted(.number)) }
            ),
            makeVisits(visitsReport, matching: revenueReport) ?? MetricSummary(
                kind: .sessions,
                label: "Products live",
                value: productsLive,
                formattedValue: Int(productsLive).formatted(.number),
                deltaPercent: productsLiveDelta,
                series: [],
                priorSeries: []
            )
        ].withAverageOrder(currency: currency)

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
                unpaidOrders: orderCounts?.count(for: .unpaid) ?? 0,
                lowStock: overview.runningLowTotal
            ),
            topProducts: mappedTopProducts,
            salesToday: revenueReport?.months.last?.revenue
        )
    }

    /// Daily revenue and order curves scaled into the Home chart's 0–100 domain. The curves are empty when the store has no revenue yet.
    static func makeRevenueCurve(
        _ report: AdminRevenueReport
    ) -> (sales: [Double], orders: [Double], axisLabels: [String])? {
        guard report.months.count >= 2 else { return nil }

        let sales = report.hasRevenue ? scaled(report.months.map(\.revenue)) : []
        let orders = report.hasRevenue ? scaled(report.months.map { Double($0.orders) }) : []

        let labels = report.months.map(\.label)
        let lastIndex = labels.count - 1
        let axisLabels = [0, lastIndex / 3, (lastIndex * 2) / 3, lastIndex].map { labels[$0] }

        return (sales, orders, axisLabels)
    }

    /// `nil` when the store has no visits recorded or its server can't send them per day.
    private static func makeVisits(_ report: AdminStorefrontReport?, matching revenue: AdminRevenueReport?) -> MetricSummary? {
        guard let report, report.stats.sessions.value > 0, report.days.map(\.label) == revenue?.months.map(\.label) else { return nil }
        let (value, previous) = (report.stats.sessions.value, report.stats.sessions.previous)
        return MetricSummary(
            kind: .sessions,
            label: "Visits",
            value: value,
            formattedValue: Int(value).formatted(.number),
            deltaPercent: previous > 0 ? (value - previous) / previous * 100 : nil,
            series: scaled(report.days.map { Double($0.sessions) }),
            priorSeries: [],
            days: report.days.map { MetricDay(label: $0.label, value: Double($0.sessions), formattedValue: $0.sessions.formatted(.number)) }
        )
    }

    static func scaled(_ values: [Double]) -> [Double] {
        let peak = values.max() ?? 0
        guard peak > 0 else { return values.map { _ in 8 } }
        return values.map { min(98, max(4, $0 / peak * 94 + 4)) }
    }
}
