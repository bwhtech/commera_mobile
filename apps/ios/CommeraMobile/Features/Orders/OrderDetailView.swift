import CommeraCore
import SwiftUI

/// Order detail (prototype `03-order-detail`): header with pills, Items / Customer / Ship to /
/// Shipment cards on the grouped canvas, and one pinned primary action.
///
/// `Mark as paid` opens `MarkPaidSheet`; `Ship order` calls `onShipOrder` so the caller can push
/// `OrdersRoute.ship`. `onOrderUpdated` reports every change made here (payment, confirmation).
/// The order reloads each time the screen reappears, e.g. after returning from Ship order.
struct OrderDetailView: View {
    let orderID: String
    let onShipOrder: (OrderDetail) -> Void
    var onOrderUpdated: (OrderDetail) -> Void = { _ in }

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss
    @State private var order: OrderDetail?
    @State private var errorMessage: String?
    @State private var toastMessage: String?
    @State private var isShowingMarkPaidSheet = false
    @State private var packageToDeliver: OrderPackage?
    @State private var deliveringPackageID: String?
    @State private var isConfirming = false
    @State private var reloadToken = 0

    var body: some View {
        ScrollView {
            content
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.top, CommeraTheme.Spacing.sm)
                .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .background(CommeraTheme.Colors.surface)
        .navigationTitle("Order details")
        .navigationBarTitleDisplayMode(.inline)
        .commeraBackButton()
        .toolbarBackground(CommeraTheme.Colors.surface, for: .navigationBar)
        .refreshable {
            await loadOrder()
        }
        .task(id: reloadToken) {
            await loadOrder()
        }
        .toastBanner(message: $toastMessage, bottomPadding: CommeraTheme.Spacing.md)
        .safeAreaInset(edge: .bottom) {
            if let order {
                OrderBottomActionBar {
                    let action = OrderDetailAction(order: order)
                    let buttonTitle = action == .ship && !order.packages.isEmpty
                        ? String(localized: "Ship remaining")
                        : action.title
                    let buttonBusy = isConfirming || deliveringPackageID != nil
                    OrderPrimaryButton(title: buttonTitle, isLoading: buttonBusy) {
                        perform(action, for: order)
                    }
                }
            }
        }
        .sheet(isPresented: $isShowingMarkPaidSheet) {
            if let order {
                MarkPaidSheet(order: order, repository: sessionStore.makeOrdersRepository()) { updated in
                    didUpdate(updated, message: "Payment recorded")
                }
            }
        }
        .sheet(item: $packageToDeliver) { package in
            if let order {
                MarkDeliveredSheet(
                    order: order,
                    package: package,
                    repository: sessionStore.makeOrdersRepository()
                ) { updated in
                    didUpdate(updated, message: "Package \(package.packageNumber) marked as delivered")
                }
            }
        }
    }

    @ViewBuilder
    private var content: some View {
        if let order {
            VStack(alignment: .leading, spacing: 15) {
                OrderHeaderView(order: order)
                    .padding(.horizontal, CommeraTheme.Spacing.xs)
                    .padding(.bottom, CommeraTheme.Spacing.xs)

                if order.packages.isEmpty {
                    OrderItemsCard(
                        title: String(localized: "Items (\(order.itemCount))"),
                        items: order.items,
                        currency: order.currency,
                        total: order.grandTotal,
                        statusText: order.fulfilmentStateKey == "cancelled" ? "Cancelled" : "To ship",
                        statusTone: order.fulfilmentStateKey == "cancelled" ? .red : .gold
                    )
                } else {
                    let remainingItems = unfulfilledItems(of: order)
                    let remainingUnits = remainingItems.reduce(0) { $0 + $1.quantity }

                    if !remainingItems.isEmpty, order.fulfilmentStateKey != "cancelled" {
                        OrderItemsCard(
                            title: String(localized: "To ship (\(remainingUnits))"),
                            items: remainingItems,
                            currency: order.currency,
                            statusText: "To ship",
                            statusTone: .gold
                        )
                    }

                    ForEach(order.packages) { package in
                        OrderPackageCard(
                            package: package,
                            orderItems: order.items,
                            currency: order.currency,
                            fallbackToAllItems: order.packages.count == 1 && remainingItems.isEmpty,
                            isMarkingDelivered: deliveringPackageID == package.deliveryNote,
                            onMarkDelivered: package.canMarkDelivered ? {
                                triggerMarkDelivered(package, for: order)
                            } : nil
                        )
                    }

                    OrderPanel(spacing: 8) {
                        HStack {
                            Text("Order total")
                            Spacer()
                            Text(order.grandTotal, format: .currency(code: order.currency))
                                .monospacedDigit()
                        }
                        .font(.headline)
                        .foregroundStyle(CommeraTheme.Colors.ink)
                    }
                }

                OrderCustomerCard(order: order)

                OrderShipToCard(addressLines: order.shippingAddressLines)
            }
        } else if let errorMessage {
            OrdersLoadErrorView(message: errorMessage) {
                self.errorMessage = nil
                reloadToken += 1
            }
        } else {
            CommeraLoadingView(title: "Loading order", illustration: .onTheMove)
                .padding(.top, 60)
        }
    }

    private func unfulfilledItems(of order: OrderDetail) -> [OrderLineItem] {
        order.items.compactMap { item in
            let remaining = item.quantity - item.deliveredQuantity
            guard remaining > 0 else { return nil }
            let amount = item.quantity > 0
                ? (item.amount * Double(remaining)) / Double(item.quantity)
                : item.rate * Double(remaining)
            return OrderLineItem(
                id: item.id,
                itemCode: item.itemCode,
                title: item.title,
                variantLabel: item.variantLabel,
                imagePath: item.imagePath,
                swatchHex: item.swatchHex,
                quantity: remaining,
                deliveredQuantity: item.deliveredQuantity,
                rate: item.rate,
                amount: amount
            )
        }
    }

    private func loadOrder() async {
        do {
            let loaded = try await sessionStore.makeOrdersRepository().fetchOrder(id: orderID)
            guard !Task.isCancelled else { return }
            order = loaded
            errorMessage = nil
        } catch {
            guard !Task.isCancelled else { return }
            if order == nil {
                errorMessage = OrdersErrorMessage.message(for: error)
            } else {
                toastMessage = OrdersErrorMessage.message(for: error)
            }
        }
    }

    private func perform(_ action: OrderDetailAction, for order: OrderDetail) {
        switch action {
        case .confirm:
            Task { await confirm(order) }
        case .markPaid:
            isShowingMarkPaidSheet = true
        case .ship:
            onShipOrder(order)
        case .markDelivered(let package):
            triggerMarkDelivered(package, for: order)
        case .done:
            dismiss()
        }
    }

    private func triggerMarkDelivered(_ package: OrderPackage, for order: OrderDetail) {
        if order.isCOD && order.amountDue > 0 {
            packageToDeliver = package
        } else {
            Task { await markDelivered(package, for: order) }
        }
    }

    private func markDelivered(_ package: OrderPackage, for order: OrderDetail) async {
        deliveringPackageID = package.deliveryNote
        defer { deliveringPackageID = nil }
        do {
            let updated = try await sessionStore.makeOrdersRepository().markPackageDelivered(
                orderID: order.name,
                deliveryNote: package.deliveryNote
            )
            didUpdate(updated, message: "Package \(package.packageNumber) marked as delivered")
        } catch {
            toastMessage = OrdersErrorMessage.message(for: error)
        }
    }

    private func confirm(_ order: OrderDetail) async {
        isConfirming = true
        defer { isConfirming = false }
        do {
            let updated = try await sessionStore.makeOrdersRepository().confirmOrder(id: order.name)
            didUpdate(updated, message: "Order confirmed")
        } catch {
            toastMessage = OrdersErrorMessage.message(for: error)
        }
    }

    private func didUpdate(_ updated: OrderDetail, message: String) {
        order = updated
        toastMessage = message
        onOrderUpdated(updated)
    }
}

#Preview {
    NavigationStack {
        OrderDetailView(orderID: "1048") { _ in }
    }
    .environment(AppSessionStore())
}
