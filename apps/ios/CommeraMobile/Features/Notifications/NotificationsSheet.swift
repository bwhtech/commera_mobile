import CommeraCore
import SwiftUI

/// Prototype Notifications sheet (`sheet:alerts`): newest order, lowest-stock size
/// and a Notification settings shortcut. Row taps dismiss the sheet, then call the matching callback,
/// so presenters should open follow-up sheets from their `onDismiss`.
struct NotificationsSheet: View {
    var onSelectOrder: (String) -> Void = { _ in }
    var onSelectLowStock: (String) -> Void = { _ in }
    var onOpenSettings: () -> Void = {}

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss

    @Environment(NotificationsViewModel.self) private var viewModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: CommeraTheme.Spacing.lg) {
                MerchantSheetHeaderView(title: "Notifications") {
                    dismiss()
                }

                if viewModel.notifications.isEmpty && !viewModel.hasLoaded {
                    LoadingSkeletonView(title: "Loading notifications", rows: 2)
                } else {
                    VStack(spacing: 0) {
                        if viewModel.hasFailed {
                            StateNoticeView(
                                title: "Couldn't load notifications",
                                message: "Check your connection and try again.",
                                actionTitle: "Try again"
                            ) {
                                Task { await viewModel.load(from: sessionStore) }
                            }
                        } else if viewModel.notifications.isEmpty {
                            StateNoticeView(title: "All caught up", message: "New orders and low stock will appear here.")
                        }

                        ForEach(viewModel.notifications) { notification in
                            row(for: notification)
                            Divider()
                                .merchantHairline()
                        }

                        Button {
                            dismissThen(onOpenSettings)
                        } label: {
                            MenuRowLabel(title: "Notification settings", icon: .commeraIconSettings2)
                        }
                        .buttonStyle(.plain)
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
        .onDisappear(perform: viewModel.markAllRead)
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
        case .newOrder: (.commeraIconOrders, CommeraTheme.Colors.hot, CommeraTheme.Colors.tint)
        case .lowStock: (.commeraIconPackage, CommeraTheme.Colors.warn, CommeraTheme.Colors.yellow)
        }
    }

    private func open(_ notification: MerchantNotification) {
        switch notification.kind {
        case .newOrder:
            guard let orderID = notification.targetOrderID else { return }
            dismissThen { onSelectOrder(orderID) }
        case .lowStock:
            guard let skuCode = notification.targetSKUCode else { return }
            dismissThen { onSelectLowStock(skuCode) }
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
        .environment(NotificationsViewModel())
}
