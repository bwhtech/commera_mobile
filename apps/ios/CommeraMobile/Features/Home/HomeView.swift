import CommeraCore
import SwiftUI

/// Original visual direction Home dashboard (prototype `home`): store header with notifications bell,
/// sales with interactive chart and secondary KPI columns,
/// the Needs attention queue, and Top products.
struct HomeView: View {
    @Environment(\.dynamicTypeSize) private var typeSize
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(NotificationsViewModel.self) private var notifications
    @ScaledMetric(relativeTo: .largeTitle) private var totalSize = 44

    @AppStorage("commera.homeRange") private var range = MetricsRange.last30Days

    let onOpenStoreSwitcher: () -> Void
    var onOpenOrders: (OrderTabFilter) -> Void = { _ in }
    var onOpenProducts: (ProductTabFilter) -> Void = { _ in }
    let onOpenSearch: () -> Void
    /// Top product row: opens the product search on that title.
    let onSelectTopProduct: (String) -> Void
    /// Order tapped in the Home-presented `NotificationsSheet`.
    var onOpenOrder: (String) -> Void = { _ in }

    @State private var isShowingNotifications = false
    @State private var selectedDayIndex: Int?
    @State private var actionAfterNotifications: (() -> Void)?

    private var payload: HomeMetricsPayload? {
        sessionStore.homeMetrics?.showing(range)
    }

    private var activeMetric: MetricSummary? {
        payload?.metric(for: sessionStore.selectedMetricKind) ?? payload?.metrics.first
    }

    private var selectedDay: MetricDay? {
        guard let selectedDayIndex, let days = activeMetric?.days, days.indices.contains(selectedDayIndex) else { return nil }
        return days[selectedDayIndex]
    }

    private var secondaryMetrics: [MetricSummary] {
        guard let allMetrics = payload?.metrics, let activeMetric else { return [] }
        return allMetrics.filter { $0.kind != activeMetric.kind }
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
            .fadesInAfter(isLoading: sessionStore.homeMetrics == nil && sessionStore.metricsErrorMessage == nil)
            .savedDataBanner(
                isShown: sessionStore.homeMetrics != nil && (sessionStore.isStoreUnreachable || sessionStore.metricsErrorMessage != nil),
                error: sessionStore.metricsErrorMessage
            )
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
                    actionAfterNotifications = { onOpenOrder(orderID) }
                },
                onSelectLowStock: { _ in
                    actionAfterNotifications = { onOpenProducts(.lowStock) }
                }
            )
        }
    }

    @ViewBuilder
    private var content: some View {
        if let payload, let activeMetric {
            salesSection(payload: payload, activeMetric: activeMetric)

            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
                sectionTitle("Needs attention")
                AttentionSectionView(payload: payload, onOpenOrders: onOpenOrders, onOpenLowStock: { onOpenProducts(.lowStock) })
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
            LoadingSkeletonView(title: "Loading store", layout: .home)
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
            AdaptiveRow(spacing: CommeraTheme.Spacing.md) {
                Text(activeMetric.label)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .id(activeMetric.kind)
                    .transition(.metricSwap)
                    .frame(maxWidth: .infinity, alignment: .leading)

                if !activeMetric.series.isEmpty || activeMetric.days != nil {
                    rangeMenu(payload: payload)
                }
            }

            AdaptiveRow(spacing: CommeraTheme.Spacing.md) {
                Text(selectedDay?.formattedValue ?? activeMetric.formattedValue)
                    .font(.system(size: totalSize, weight: .bold))
                    .kerning(-1)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .contentTransition(.numericText())

                TrendBadgeView(deltaPercent: activeMetric.deltaPercent ?? 0)
                    .opacity(selectedDay == nil && activeMetric.deltaPercent != nil && payload.range != .today ? 1 : 0)
                    .id(activeMetric.kind)
                    .transition(.metricSwap)
            }

            if !activeMetric.series.isEmpty {
                SalesMetricChartView(
                    metric: activeMetric,
                    axisLabels: payload.axisLabels,
                    selectedIndex: $selectedDayIndex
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

                    MetricTileButton(metric: metric, showsTrend: payload.range == .last30Days || payload.range == .last7Days && metric.days != nil) {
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

    private func rangeMenu(payload: HomeMetricsPayload) -> some View {
        Menu {
            Picker("Period", selection: $range.animation(.snappy)) {
                ForEach(MetricsRange.homeChoices) { choice in
                    Text(choice.displayLabel).tag(choice)
                }
            }
        } label: {
            HStack(spacing: CommeraTheme.Spacing.xs) {
                Text(selectedDay?.label ?? payload.range.displayLabel)
                    .font(.subheadline)
                Image(systemName: "chevron.down")
                    .font(.caption.weight(.semibold))
                    .opacity(selectedDay == nil && activeMetric?.days != nil ? 1 : 0)
                    .accessibilityHidden(true)
            }
            .foregroundStyle(CommeraTheme.Colors.sub)
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .padding(.vertical, -12)
        .disabled(activeMetric?.days == nil)
        .sensoryFeedback(.selection, trigger: range)
    }

    // MARK: Top products

    private func topProductsSection(payload: HomeMetricsPayload) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                sectionTitle("Top products")
                Spacer()
                Button("View all") { onOpenProducts(.all) }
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
            .font(.title2.bold())
            .foregroundStyle(CommeraTheme.Colors.ink)
            .accessibilityAddTraits(.isHeader)
    }

    // MARK: Actions

    private func runActionAfterNotifications() {
        let action = actionAfterNotifications
        actionAfterNotifications = nil
        action?()
    }

    private func selectMetric(_ kind: MetricKind) {
        withAnimation(.snappy) {
            sessionStore.selectedMetricKind = kind
        }
    }
}

private extension AnyTransition {
    static let metricSwap = asymmetric(
        insertion: .opacity.animation(.easeOut(duration: 0.18).delay(0.08)),
        removal: .opacity.animation(.easeOut(duration: 0.08))
    )
}

#Preview {
    @Previewable @State var sessionStore = AppSessionStore()

    NavigationStack {
        HomeView(
            onOpenStoreSwitcher: {},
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
