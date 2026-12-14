import CommeraCore
import SwiftUI

/// Original visual direction Home dashboard (prototype `home`): store header with notifications bell,
/// sales card with period picker, interactive comparison chart and secondary KPI columns,
/// the Needs attention queue, and Top products.
struct HomeView: View {
    @Environment(AppSessionStore.self) private var sessionStore

    let onSelectOrdersTab: () -> Void
    let onSelectProductsTab: () -> Void
    let onOpenStoreSwitcher: () -> Void
    let onOpenPushSettings: () -> Void
    /// Orders to ship → `.toShip`, Unpaid orders → `.unpaid`. Called before `onSelectOrdersTab`.
    var onSelectOrdersFilter: (OrderTabFilter) -> Void = { _ in }
    /// Low stock row. Called before `onSelectProductsTab`.
    var onSelectLowStock: () -> Void = {}
    /// Bell button. When `nil`, Home presents `NotificationsSheet` itself.
    var onOpenNotifications: (() -> Void)? = nil
    /// Order tapped in the Home-presented `NotificationsSheet`. Called before `onSelectOrdersTab`.
    var onOpenOrder: (String) -> Void = { _ in }

    @State private var isShowingSalesPeriod = false
    @State private var isShowingNotifications = false
    @State private var hasUnreadNotifications = true
    @State private var actionAfterNotifications: (() -> Void)?

    private var activeMetric: MetricSummary? {
        sessionStore.homeMetrics?.metric(for: sessionStore.selectedMetricKind)
            ?? sessionStore.homeMetrics?.metrics.first
    }

    private var secondaryMetrics: [MetricSummary] {
        guard let allMetrics = sessionStore.homeMetrics?.metrics, let activeMetric else { return [] }
        return allMetrics.filter { $0.kind != activeMetric.kind }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
                header

                if let payload = sessionStore.homeMetrics, let activeMetric {
                    salesCard(payload: payload, activeMetric: activeMetric)
                    attentionSection(payload: payload)
                    topProductsSection(payload: payload)
                } else if let errorText = sessionStore.metricsErrorMessage {
                    errorState(errorText)
                } else {
                    CommeraLoadingView(
                        title: "Loading store metrics",
                        subtitle: "Connecting to \(sessionStore.activeStore?.storeName ?? "your store")..."
                    )
                    .padding(.top, 48)
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.top, CommeraTheme.Spacing.sm)
            .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .background(CommeraTheme.Colors.surface)
        .navigationTitle("Home")
        .toolbarVisibility(.hidden, for: .navigationBar)
        .refreshable {
            await sessionStore.loadMetrics()
        }
        .sheet(isPresented: $isShowingSalesPeriod) {
            SalesPeriodSheet(selectedRange: sessionStore.selectedRange, onSelect: selectRange)
        }
        .sheet(isPresented: $isShowingNotifications, onDismiss: runActionAfterNotifications) {
            NotificationsSheet(
                onSelectOrder: { orderID in
                    actionAfterNotifications = {
                        onOpenOrder(orderID)
                        onSelectOrdersTab()
                    }
                },
                onSelectLowStock: { _ in
                    actionAfterNotifications = {
                        onSelectLowStock()
                        onSelectProductsTab()
                    }
                },
                onOpenSettings: {
                    actionAfterNotifications = onOpenPushSettings
                }
            )
        }
    }

    // MARK: Header

    private var header: some View {
        HStack(spacing: CommeraTheme.Spacing.md) {
            Button(action: onOpenStoreSwitcher) {
                HStack(spacing: CommeraTheme.Spacing.md) {
                    CommeraMarkView(size: 32)

                    Text(sessionStore.activeStore?.storeName ?? "Commera")
                        .font(.title2.bold())
                        .foregroundStyle(CommeraTheme.Colors.ink)
                        .lineLimit(1)

                    Image(systemName: "chevron.down")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(CommeraTheme.Colors.ink)
                }
                .frame(minHeight: 44)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Switch store, \(sessionStore.activeStore?.storeName ?? "Commera")")

            Spacer(minLength: 0)

            IconCircleButton(
                title: "Notifications",
                icon: .commeraIconBell,
                showsUnreadDot: hasUnreadNotifications,
                isOnGroupedBackground: true,
                action: openNotifications
            )
        }
    }

    // MARK: Sales card

    private func salesCard(payload: HomeMetricsPayload, activeMetric: MetricSummary) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(activeMetric.label)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)

                Spacer()

                Button {
                    isShowingSalesPeriod = true
                } label: {
                    HStack(spacing: CommeraTheme.Spacing.xs) {
                        Text(sessionStore.selectedRange.displayLabel)
                        Image(systemName: "chevron.down")
                            .font(.caption.bold())
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .padding(.horizontal, CommeraTheme.Spacing.md)
                    .frame(minHeight: 34)
                    .background(CommeraTheme.Colors.light, in: .capsule)
                    .frame(minHeight: 44)
                    .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Sales period, \(sessionStore.selectedRange.displayLabel)")
            }

            HStack(alignment: .firstTextBaseline, spacing: CommeraTheme.Spacing.md) {
                Text(activeMetric.formattedValue)
                    .font(.largeTitle.bold())
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .contentTransition(.numericText())

                TrendBadgeView(deltaPercent: activeMetric.deltaPercent)
            }

            SalesMetricChartView(
                metric: activeMetric,
                axisLabels: payload.axisLabels
            )

            Divider()
                .merchantHairline()
                .padding(.top, CommeraTheme.Spacing.xs)

            HStack(spacing: 0) {
                ForEach(Array(secondaryMetrics.enumerated()), id: \.element.id) { index, metric in
                    if index > 0 {
                        Rectangle()
                            .fill(CommeraTheme.Colors.line)
                            .frame(width: 1)
                            .padding(.horizontal, CommeraTheme.Spacing.md)
                    }

                    MetricTileButton(metric: metric) {
                        selectMetric(metric.kind)
                    }
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, CommeraTheme.Spacing.xs)
        }
        .padding(.horizontal, CommeraTheme.Spacing.lg)
        .padding(.vertical, 14)
        .merchantCard()
    }

    // MARK: Needs attention

    private func attentionSection(payload: HomeMetricsPayload) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
            sectionTitle("Needs attention")

            VStack(spacing: 0) {
                AttentionRowView(
                    title: "Orders to ship",
                    iconResource: .commeraIconTruck,
                    iconColor: CommeraTheme.Colors.brand,
                    badgeFill: CommeraTheme.Colors.tint,
                    trailingValue: "\(payload.attention.ordersToShip)"
                ) {
                    openOrders(.toShip)
                }
                Divider()
                    .merchantHairline()
                AttentionRowView(
                    title: "Unpaid orders",
                    iconResource: .commeraIconCreditCard,
                    iconColor: CommeraTheme.Colors.cool,
                    badgeFill: CommeraTheme.Colors.ice,
                    trailingValue: "\(payload.attention.unpaidOrders)"
                ) {
                    openOrders(.unpaid)
                }
                Divider()
                    .merchantHairline()
                AttentionRowView(
                    title: "Low stock",
                    iconResource: .commeraIconPackage,
                    iconColor: CommeraTheme.Colors.warn,
                    badgeFill: CommeraTheme.Colors.yellow,
                    trailingValue: "\(payload.attention.lowStock)",
                    action: openLowStock
                )
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.vertical, CommeraTheme.Spacing.xs)
            .merchantCard()
        }
        .padding(.top, CommeraTheme.Spacing.sm)
    }

    // MARK: Top products

    private func topProductsSection(payload: HomeMetricsPayload) -> some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
            HStack {
                sectionTitle("Top products")
                Spacer()
                Button("View all", action: onSelectProductsTab)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.brand)
                    .frame(minHeight: 44)
            }

            if !payload.topProducts.isEmpty {
                VStack(spacing: 0) {
                    ForEach(payload.topProducts) { product in
                        TopProductRowView(
                            product: product,
                            currencyCode: payload.currency,
                            action: onSelectProductsTab
                        )
                        if product.id != payload.topProducts.last?.id {
                            Divider()
                                .merchantHairline()
                        }
                    }
                }
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.vertical, CommeraTheme.Spacing.xs)
                .merchantCard()
            }
        }
        .padding(.top, CommeraTheme.Spacing.sm)
    }

    private func sectionTitle(_ title: String) -> some View {
        Text(title)
            .font(.title3.bold())
            .foregroundStyle(CommeraTheme.Colors.ink)
            .padding(.horizontal, CommeraTheme.Spacing.xs)
            .accessibilityAddTraits(.isHeader)
    }

    // MARK: Error

    private func errorState(_ errorText: String) -> some View {
        ContentUnavailableView {
            Label("Unable to reach store", systemImage: "wifi.exclamationmark")
                .foregroundStyle(CommeraTheme.Colors.bad)
        } description: {
            Text(errorText)
        } actions: {
            HStack(spacing: CommeraTheme.Spacing.md) {
                Button("Retry", action: retryLoad)
                    .buttonStyle(.borderedProminent)
                Button("Switch store", action: onOpenStoreSwitcher)
                    .buttonStyle(.bordered)
            }
        }
        .padding(.top, 48)
    }

    // MARK: Actions

    private func openNotifications() {
        hasUnreadNotifications = false
        if let onOpenNotifications {
            onOpenNotifications()
        } else {
            isShowingNotifications = true
        }
    }

    private func runActionAfterNotifications() {
        let action = actionAfterNotifications
        actionAfterNotifications = nil
        action?()
    }

    private func openOrders(_ filter: OrderTabFilter) {
        onSelectOrdersFilter(filter)
        onSelectOrdersTab()
    }

    private func openLowStock() {
        onSelectLowStock()
        onSelectProductsTab()
    }

    private func selectRange(_ range: MetricsRange) {
        Task {
            await sessionStore.selectRange(range)
        }
    }

    private func selectMetric(_ kind: MetricKind) {
        withAnimation(.snappy) {
            sessionStore.selectedMetricKind = kind
        }
    }

    private func retryLoad() {
        Task {
            await sessionStore.loadMetrics()
        }
    }
}

#Preview {
    @Previewable @State var sessionStore = AppSessionStore()

    NavigationStack {
        HomeView(
            onSelectOrdersTab: {},
            onSelectProductsTab: {},
            onOpenStoreSwitcher: {},
            onOpenPushSettings: {}
        )
    }
    .environment(sessionStore)
    .environment(PushNotificationManager())
    .task {
        await sessionStore.loadMetrics()
    }
}
