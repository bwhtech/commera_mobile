import CommeraCore
import SwiftUI

/// Prototype Notifications sheet (`sheet:alerts`): newest order, lowest-stock size, next payout
/// and a Notification settings shortcut. Row taps dismiss the sheet, then call the matching callback,
/// so presenters should open follow-up sheets from their `onDismiss`.
struct NotificationsSheet: View {
    var onSelectOrder: (String) -> Void = { _ in }
    var onSelectLowStock: (String) -> Void = { _ in }
    var onOpenSettings: () -> Void = {}

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss

    @State private var viewModel = NotificationsViewModel()
    @State private var isShowingPayout = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                MerchantSheetHeaderView(title: "Notifications") {
                    dismiss()
                }

                if viewModel.notifications.isEmpty && !viewModel.hasLoaded {
                    CommeraLoadingView(title: "Loading notifications", boxSize: 72)
                } else {
                    VStack(spacing: 0) {
                        ForEach(viewModel.notifications) { notification in
                            row(for: notification)
                            Divider()
                                .merchantHairline()
                        }

                        NotificationRowView(
                            title: "Notification settings",
                            iconResource: .commeraIconSettings2,
                            iconColor: CommeraTheme.Colors.ink,
                            badgeFill: CommeraTheme.Colors.light
                        ) {
                            dismissThen(onOpenSettings)
                        }
                    }
                }
            }
            .padding(.horizontal, CommeraTheme.Spacing.xl)
            .padding(.top, CommeraTheme.Spacing.xl)
            .padding(.bottom, CommeraTheme.Spacing.lg)
        }
        .scrollBounceBehavior(.basedOnSize)
        .presentationDetents([.height(355), .medium])
        .presentationCornerRadius(28)
        .presentationDragIndicator(.visible)
        .presentationBackground(CommeraTheme.Colors.paper)
        .task(id: sessionStore.activeStore?.siteOrigin) {
            await viewModel.load(from: sessionStore)
        }
        .sheet(isPresented: $isShowingPayout) {
            PayoutSheet(summary: viewModel.payout)
        }
    }

    private func row(for notification: MerchantNotification) -> some View {
        let style = badgeStyle(for: notification.kind)
        return NotificationRowView(
            title: notification.title,
            subtitle: notification.subtitle,
            iconResource: style.icon,
            iconColor: style.color,
            badgeFill: style.fill,
            isUnread: notification.isUnread
        ) {
            open(notification)
        }
    }

    private func badgeStyle(for kind: MerchantNotificationKind) -> (icon: ImageResource, color: Color, fill: Color) {
        switch kind {
        case .newOrder: (.commeraIconOrders, CommeraTheme.Colors.brand, CommeraTheme.Colors.tint)
        case .lowStock: (.commeraIconPackage, CommeraTheme.Colors.warn, CommeraTheme.Colors.yellow)
        case .payout: (.commeraIconWallet, CommeraTheme.Colors.good, CommeraTheme.Colors.mint)
        }
    }

    private func open(_ notification: MerchantNotification) {
        viewModel.markRead(notification)
        switch notification.kind {
        case .newOrder:
            guard let orderID = notification.targetOrderID else { return }
            dismissThen { onSelectOrder(orderID) }
        case .lowStock:
            guard let skuCode = notification.targetSKUCode else { return }
            dismissThen { onSelectLowStock(skuCode) }
        case .payout:
            isShowingPayout = true
        }
    }

    private func dismissThen(_ action: () -> Void) {
        dismiss()
        action()
    }
}

#Preview {
    Text("Home")
        .sheet(isPresented: .constant(true)) {
            NotificationsSheet()
        }
        .environment(AppSessionStore())
}
