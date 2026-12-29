import CommeraCore
import SwiftUI

/// Original visual direction Home dashboard (prototype `home`): store header with notifications bell,
/// sales with interactive chart and secondary KPI columns,
/// the Needs attention queue, and Top products.
struct HomeView: View {
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(NotificationsViewModel.self) private var notifications

    let onSelectOrdersTab: () -> Void
    let onSelectProductsTab: () -> Void
    let onOpenStoreSwitcher: () -> Void
    let onOpenPushSettings: () -> Void
    /// Orders to ship → `.toShip`, Unpaid orders → `.unpaid`. Called before `onSelectOrdersTab`.
    var onSelectOrdersFilter: (OrderTabFilter) -> Void = { _ in }
    let onOpenSearch: () -> Void
    /// Top product row: opens the product search on that title.
    let onSelectTopProduct: (String) -> Void
    /// Low stock row. Called before `onSelectProductsTab`.
    var onSelectLowStock: () -> Void = {}
    /// Order tapped in the Home-presented `NotificationsSheet`. Called before `onSelectOrdersTab`.
    var onOpenOrder: (String) -> Void = { _ in }

    @State private var isShowingNotifications = false
    @State private var actionAfterNotifications: (() -> Void)?

    private var activeMetric: MetricSummary? {
        sessionStore.homeMetrics?.metric(for: sessionStore.selectedMetricKind)
            ?? sessionStore.homeMetrics?.metrics.first
    }

    private var secondaryMetrics: [MetricSummary] {
        guard let allMetrics = sessionStore.homeMetrics?.metrics, let activeMetric else { return [] }
        return allMetrics.filter { $0.kind != activeMetric.kind && $0.label != "Low stock" }
    }

    var body: some View {
        VStack(spacing: 0) {
            header
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.vertical, CommeraTheme.Spacing.xs)

            ScrollView {
                VStack(alignment: .leading, spacing: CommeraTheme.Spacing.xl) {
                    content
                }
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.top, CommeraTheme.Spacing.sm)
                .padding(.bottom, CommeraTheme.Spacing.xl)
            }
            .refreshable {
                await sessionStore.loadMetrics()
            }
            .overlay(alignment: .top) {
                LinearGradient(colors: [CommeraTheme.Colors.paper, CommeraTheme.Colors.paper.opacity(0)], startPoint: .top, endPoint: .bottom)
                    .frame(height: CommeraTheme.Spacing.sm)
                    .allowsHitTesting(false)
            }
        }
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Home")
        .toolbarVisibility(.hidden, for: .navigationBar)
        .task(id: sessionStore.homeMetrics) {
            await notifications.load(from: sessionStore)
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

    @ViewBuilder
    private var content: some View {
        if let payload = sessionStore.homeMetrics, let activeMetric {
            salesSection(payload: payload, activeMetric: activeMetric)

            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                sectionTitle("Needs attention")
                AttentionSectionView(payload: payload, onOpenOrders: openOrders, onOpenLowStock: openLowStock)
            }

            if !payload.topProducts.isEmpty {
                topProductsSection(payload: payload)
            }
        } else if let errorText = sessionStore.metricsErrorMessage {
            StateNoticeView(title: "Couldn't load your store", message: errorText, actionTitle: "Try again") {
                Task { await sessionStore.loadMetrics() }
            }
            Button("Switch store", action: onOpenStoreSwitcher)
                .foregroundStyle(CommeraTheme.Colors.ink)
                .frame(maxWidth: .infinity, minHeight: 44)
        } else {
            CommeraLoadingView(title: "Loading store")
                .padding(.top, 48)
        }
    }

    // MARK: Header

    private var header: some View {
        HStack(spacing: CommeraTheme.Spacing.xs) {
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

            IconCircleButton(title: "Search store", icon: .commeraIconSearch, action: onOpenSearch)

            IconCircleButton(
                title: "Notifications",
                icon: .commeraIconBell,
                dotDescription: notifications.hasUnread ? "Unread" : nil
            ) {
                isShowingNotifications = true
            }
        }
    }

    // MARK: Sales

    private func salesSection(payload: HomeMetricsPayload, activeMetric: MetricSummary) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(activeMetric.label)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)

                Spacer()

                if !activeMetric.series.isEmpty {
                    Text(payload.range.displayLabel)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }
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

            if !activeMetric.series.isEmpty {
                SalesMetricChartView(
                    metric: activeMetric,
                    axisLabels: payload.axisLabels
                )
            }

            Divider()
                .merchantHairline()
                .padding(.top, CommeraTheme.Spacing.xs)

            AdaptiveRow(alignment: .center, spacing: 0) {
                ForEach(Array(secondaryMetrics.enumerated()), id: \.element.id) { index, metric in
                    if index > 0 && !typeSize.isAccessibilitySize {
                        Rectangle()
                            .fill(CommeraTheme.Colors.line)
                            .frame(width: 1)
                            .padding(.horizontal, CommeraTheme.Spacing.md)
                    }

                    MetricTileButton(metric: metric) {
                        selectMetric(metric.kind)
                    }
                    .padding(.bottom, typeSize.isAccessibilitySize ? CommeraTheme.Spacing.md : 0)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .padding(.top, CommeraTheme.Spacing.xs)
        }
        .merchantSection()
    }

    // MARK: Top products

    private func topProductsSection(payload: HomeMetricsPayload) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                sectionTitle("Top products")
                Spacer()
                Button("View all", action: onSelectProductsTab)
                    .font(.body.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.hot)
                    .frame(minHeight: 44)
            }

            VStack(spacing: 0) {
                ForEach(payload.topProducts) { product in
                    if product.id != payload.topProducts.first?.id {
                        Divider()
                            .merchantHairline()
                    }
                    TopProductRowView(product: product, currencyCode: payload.currency) {
                        onSelectTopProduct(product.title)
                    }
                }
            }
        }
    }

    private func sectionTitle(_ title: String) -> some View {
        Text(title)
            .font(.title3.bold())
            .foregroundStyle(CommeraTheme.Colors.ink)
            .accessibilityAddTraits(.isHeader)
    }

    // MARK: Actions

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

    private func selectMetric(_ kind: MetricKind) {
        withAnimation(.snappy) {
            sessionStore.selectedMetricKind = kind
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
            onOpenPushSettings: {},
            onOpenSearch: {},
            onSelectTopProduct: { _ in }
        )
    }
    .environment(sessionStore)
    .environment(PushNotificationManager())
    .environment(NotificationsViewModel())
    .task {
        await sessionStore.loadMetrics()
    }
}
