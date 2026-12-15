import CommeraCore
import SwiftUI

/// Original Menu tab (prototype `menu`): store card, notifications, operations and payouts,
/// plus long-tail store dashboard WebView pages, as white grouped cards on the surface canvas.
struct MenuView: View {
    @Environment(AppSessionStore.self) private var sessionStore

    let onOpenStoreSwitcher: () -> Void
    let onOpenSignIn: () -> Void
    let onOpenDestination: (DashboardDestination) -> Void
    var onOpenScanner: () -> Void = {}
    var onOpenLowStock: () -> Void = {}
    /// Notifications row. When `nil`, Menu presents `NotificationsSheet` itself.
    var onOpenNotifications: (() -> Void)? = nil
    /// Order tapped in the Menu-presented `NotificationsSheet`.
    var onOpenOrder: (String) -> Void = { _ in }

    @State private var isShowingNotifications = false
    @State private var isShowingPayout = false
    @State private var isShowingPushSettings = false
    @State private var actionAfterNotifications: (() -> Void)?

    private var lowStockValue: String {
        sessionStore.homeMetrics.map { "\($0.attention.lowStock)" } ?? ""
    }

    private var payout: PayoutSummary {
        PayoutSummary.storeDemo(for: sessionStore.activeStore)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                storeCard
                notificationsCard
                operationsCard
                AppearanceCardView()
                dashboardSection
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.top, CommeraTheme.Spacing.sm)
            .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .background(CommeraTheme.Colors.surface)
        .navigationTitle("Menu")
        .navigationBarTitleDisplayMode(.large)
        .sheet(isPresented: $isShowingNotifications, onDismiss: runActionAfterNotifications) {
            NotificationsSheet(
                onSelectOrder: { orderID in
                    actionAfterNotifications = { onOpenOrder(orderID) }
                },
                onSelectLowStock: { _ in
                    actionAfterNotifications = onOpenLowStock
                },
                onOpenSettings: {
                    actionAfterNotifications = { isShowingPushSettings = true }
                }
            )
        }
        .sheet(isPresented: $isShowingPayout) {
            PayoutSheet(summary: payout)
        }
        .sheet(isPresented: $isShowingPushSettings) {
            NavigationStack {
                PushSettingsView()
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Done") {
                                isShowingPushSettings = false
                            }
                        }
                    }
            }
        }
    }

    // MARK: Cards

    private var storeCard: some View {
        Button(action: onOpenStoreSwitcher) {
            HStack(spacing: CommeraTheme.Spacing.md) {
                CommeraMarkView(size: 38)

                VStack(alignment: .leading, spacing: 1) {
                    Text(sessionStore.activeStore?.storeName ?? "Commera")
                        .font(.headline.bold())
                        .foregroundStyle(CommeraTheme.Colors.ink)
                        .lineLimit(1)

                    Text("Store details")
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.sub)
                }

                Spacer(minLength: CommeraTheme.Spacing.sm)

                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, CommeraTheme.Spacing.lg)
            .padding(.vertical, CommeraTheme.Spacing.lg)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .merchantCard()
        .accessibilityHint("Switch store")
    }

    private var notificationsCard: some View {
        VStack(spacing: 0) {
            AttentionRowView(
                title: "Notifications",
                iconResource: .commeraIconBell,
                iconColor: CommeraTheme.Colors.brand,
                badgeFill: CommeraTheme.Colors.tint,
                trailingValue: "",
                action: openNotifications
            )
            rowDivider
            NavigationLink(value: MenuRoute.pushSettings) {
                AttentionRowLabel(
                    title: "Notification settings",
                    iconResource: .commeraIconSettings2,
                    iconColor: CommeraTheme.Colors.ink,
                    badgeFill: CommeraTheme.Colors.light
                )
            }
            .buttonStyle(.plain)
        }
        .groupedCardPadding()
    }

    private var operationsCard: some View {
        VStack(spacing: 0) {
            AttentionRowView(
                title: "Scan inventory",
                iconResource: .commeraIconScanBarcode,
                iconColor: CommeraTheme.Colors.cool,
                badgeFill: CommeraTheme.Colors.ice,
                trailingValue: "",
                action: onOpenScanner
            )
            rowDivider
            AttentionRowView(
                title: "Low stock",
                iconResource: .commeraIconPackage,
                iconColor: CommeraTheme.Colors.warn,
                badgeFill: CommeraTheme.Colors.yellow,
                trailingValue: lowStockValue,
                action: onOpenLowStock
            )
            rowDivider
            AttentionRowView(
                title: "Next payout",
                iconResource: .commeraIconWallet,
                iconColor: CommeraTheme.Colors.good,
                badgeFill: CommeraTheme.Colors.mint,
                trailingValue: payout.formattedAmount
            ) {
                isShowingPayout = true
            }
        }
        .groupedCardPadding()
    }

    private var dashboardSection: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.sm) {
            Text("Store dashboard")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(CommeraTheme.Colors.sub)
                .padding(.horizontal, CommeraTheme.Spacing.xs)
                .padding(.top, CommeraTheme.Spacing.sm)
                .accessibilityAddTraits(.isHeader)

            VStack(spacing: 0) {
                dashboardRow("Flow", icon: .commeraIconFlow, destination: .flow)
                rowDivider
                dashboardRow("Customers", icon: .commeraIconCustomers, destination: .customers)
                rowDivider
                dashboardRow("Discounts", icon: .commeraIconDiscounts, destination: .discounts)
                rowDivider
                dashboardRow("Full analytics", icon: .commeraIconAnalytics, destination: .analytics)
                rowDivider
                dashboardRow("Store settings", icon: .commeraIconStorefront, destination: .storeSettings)
                rowDivider
                AttentionRowView(
                    title: "Connect Frappe store",
                    iconResource: .commeraIconPlus,
                    iconColor: CommeraTheme.Colors.brand,
                    badgeFill: CommeraTheme.Colors.tint,
                    trailingValue: "",
                    action: onOpenSignIn
                )
                rowDivider
                dashboardRow("WebView Bridge Playground", icon: .commeraIconLayoutGrid, destination: .bridgePlayground)
            }
            .groupedCardPadding()
        }
    }

    // MARK: Building blocks

    private var rowDivider: some View {
        Divider()
            .merchantHairline()
    }

    private func dashboardRow(_ title: String, icon: ImageResource, destination: DashboardDestination) -> some View {
        AttentionRowView(
            title: title,
            iconResource: icon,
            iconColor: CommeraTheme.Colors.ink,
            badgeFill: CommeraTheme.Colors.light,
            trailingValue: ""
        ) {
            onOpenDestination(destination)
        }
    }

    // MARK: Actions

    private func openNotifications() {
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
}

#Preview {
    NavigationStack {
        MenuView(
            onOpenStoreSwitcher: {},
            onOpenSignIn: {},
            onOpenDestination: { _ in }
        )
    }
    .environment(AppSessionStore())
    .environment(PushNotificationManager())
}
