import CommeraCore
import SwiftUI

/// Order detail (prototype `03-order-detail`): header with pills, Items / Customer / Ship to /
/// Shipment sections, and one pinned primary action.
///
/// `Mark as paid` opens `MarkPaidSheet`; `Ship order` calls `onShipOrder` so the caller can push
/// `OrdersRoute.ship`. `onOrderUpdated` reports every change made here (payment, confirmation).
/// The order reloads each time the screen reappears, e.g. after returning from Ship order.
struct OrderDetailView: View {
    let orderID: String
    var isRecordingPayment = false
    let onShipOrder: (OrderDetail) -> Void
    var onOrderUpdated: (OrderDetail) -> Void = { _ in }

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dismiss) private var dismiss
    @State private var order: OrderDetail?
    @State private var isSaved = false
    @State private var errorMessage: String?
    @State private var toastMessage: ToastMessage?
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
        .background(CommeraTheme.Colors.paper)
        .navigationTitle(order?.displayNumber ?? "Order details")
        .navigationBarTitleDisplayMode(.inline)
        .refreshable {
            await loadOrder()
        }
        .task(id: [reloadToken, sessionStore.reconnects]) {
            await loadOrder()
        }
        .toastBanner(message: $toastMessage, bottomPadding: CommeraTheme.Spacing.md)
        .safeAreaInset(edge: .bottom) {
            if let order, !isSaved {
                OrderBottomActionBar {
                    let action = OrderDetailAction(order: order)
                    let buttonBusy = isConfirming || deliveringPackageID != nil
                    PrimaryCapsuleButton(title: action.title(for: order), isLoading: buttonBusy) {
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
                    didUpdate(updated, message: "Package \(package.packageNumber) marked as \(updated.wording.delivered.lowercased())")
                }
            }
        }
    }

    @ViewBuilder
    private var content: some View {
        if let order {
            VStack(alignment: .leading, spacing: 15) {
                OrderSummaryView(order: order)
                    .padding(.bottom, CommeraTheme.Spacing.xs)

                if order.packages.isEmpty {
                    OrderItemsCard(
                        title: String(localized: "Items (\(order.itemCount))"),
                        items: order.items,
                        currency: order.currency
                    )
                } else {
                    let remainingItems = unfulfilledItems(of: order)
                    let remainingUnits = remainingItems.reduce(0) { $0 + $1.quantity }

                    if !remainingItems.isEmpty, order.fulfilmentStateKey != "cancelled" {
                        OrderItemsCard(
                            title: "\(order.wording.toShip) (\(remainingUnits))",
                            items: remainingItems,
                            currency: order.currency
                        )
                    }

                    ForEach(order.packages) { package in
                        if !remainingItems.isEmpty || package.id != order.packages.first?.id {
                            OrderHairlineDivider()
                        }
                        OrderPackageCard(
                            package: package,
                            wording: order.wording,
                            orderItems: order.items,
                            currency: order.currency,
                            fallbackToAllItems: order.packages.count == 1 && remainingItems.isEmpty,
                            isMarkingDelivered: deliveringPackageID == package.deliveryNote,
                            onMarkDelivered: !isSaved && package.canMarkDelivered && OrderDetailAction(order: order) != .markDelivered(package) ? {
                                triggerMarkDelivered(package, for: order)
                            } : nil
                        )
                    }
                }

                ForEach(order.discounts, id: \.self) { discount in
                    HStack(alignment: .firstTextBaseline, spacing: CommeraTheme.Spacing.md) {
                        Text(discount.title)
                            .foregroundStyle(CommeraTheme.Colors.sub)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text(-discount.amount, format: .storeCurrency(order.currency))
                            .monospacedDigit()
                            .foregroundStyle(CommeraTheme.Colors.ink)
                    }
                    .accessibilityElement(children: .combine)
                }

                OrderHairlineDivider()

                OrderCustomerCard(order: order)
            }
        } else if let errorMessage {
            OrdersLoadErrorView(message: errorMessage) {
                self.errorMessage = nil
                reloadToken += 1
            }
        } else {
            LoadingSkeletonView(title: "Loading order")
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
            let isFirstLoad = order == nil || isSaved
            order = loaded
            isSaved = false
            errorMessage = nil
            if isFirstLoad, isRecordingPayment, loaded.canMarkPaid {
                isShowingMarkPaidSheet = true
            }
        } catch {
            guard !Task.isCancelled else { return }
            if order == nil, error as? CommeraAPIError == .offline {
                order = try? await sessionStore.savedOrdersRepository()?.fetchOrder(id: orderID)
                isSaved = order != nil
            }
            if order == nil {
                errorMessage = OrdersErrorMessage.message(for: error)
            } else {
                toastMessage = ToastMessage(text: OrdersErrorMessage.message(for: error), isSuccess: false)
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
            didUpdate(updated, message: "Package \(package.packageNumber) marked as \(updated.wording.delivered.lowercased())")
        } catch {
            toastMessage = ToastMessage(text: OrdersErrorMessage.message(for: error), isSuccess: false)
        }
    }

    private func confirm(_ order: OrderDetail) async {
        isConfirming = true
        defer { isConfirming = false }
        do {
            let updated = try await sessionStore.makeOrdersRepository().confirmOrder(id: order.name)
            didUpdate(updated, message: "Order confirmed")
        } catch {
            toastMessage = ToastMessage(text: OrdersErrorMessage.message(for: error), isSuccess: false)
        }
    }

    private func didUpdate(_ updated: OrderDetail, message: String) {
        order = updated
        toastMessage = ToastMessage(text: message)
        onOrderUpdated(updated)
    }
}

#Preview {
    NavigationStack {
        OrderDetailView(orderID: "1048") { _ in }
    }
    .environment(AppSessionStore())
}
