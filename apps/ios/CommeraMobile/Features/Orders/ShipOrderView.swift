import CommeraCore
import SwiftUI

/// Ship order (prototype `04-ship-order` with multi-shipment item selection): all unshipped items
/// start selected by default and merchants can unselect lines or reduce quantities to ship in
/// multiple packages, then choose carrier/tracking and submit.
struct ShipOrderView: View {
    let orderID: String
    let onShipped: (OrderDetail) -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var order: OrderDetail?
    @State private var selectedQuantities: [String: Int] = [:]
    @State private var carrier: ShippingCarrier = .ups
    @State private var trackingNumber = ""
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var loadErrorMessage: String?
    @State private var reloadToken = 0
    @State private var shippedOrder: OrderDetail?
    @State private var scrollPosition = ScrollPosition(edge: .top)
    @State private var selectionFeedbackCount = 0

    /// Pass `order` when it is already loaded (e.g. from order detail) to skip the first fetch.
    init(orderID: String, order: OrderDetail? = nil, onShipped: @escaping (OrderDetail) -> Void) {
        self.orderID = orderID
        self.onShipped = onShipped
        _order = State(initialValue: order)
        _carrier = State(initialValue: ShippingCarrier.defaultCarrier(forCurrency: order?.currency ?? "USD"))
        if let order {
            _selectedQuantities = State(initialValue: Self.defaultSelection(for: order))
        }
    }

    var body: some View {
        ScrollView {
            content
                .padding(.horizontal, CommeraTheme.Spacing.lg)
                .padding(.top, CommeraTheme.Spacing.sm)
                .padding(.bottom, CommeraTheme.Spacing.xl)
        }
        .scrollPosition($scrollPosition)
        .scrollDismissesKeyboard(.interactively)
        .background(CommeraTheme.Colors.paper)
        .navigationTitle(order.map { "\($0.wording.verb) \($0.displayNumber)" } ?? "Order details")
        .navigationBarTitleDisplayMode(.inline)
        .task(id: reloadToken) {
            await loadOrderIfNeeded()
        }
        .safeAreaInset(edge: .bottom) {
            if let order {
                OrderBottomActionBar {
                    if let errorMessage {
                        OrderErrorBanner(message: errorMessage)
                    }
                    PrimaryCapsuleButton(title: primaryButtonTitle(for: order), isLoading: isSubmitting) {
                        Task { await ship(order) }
                    }
                    .disabled(!canShip(order) || shippedOrder != nil)
                }
            }
        }
        .sensoryFeedback(.success, trigger: shippedOrder?.id)
        .sensoryFeedback(.selection, trigger: selectionFeedbackCount)
    }

    @ViewBuilder
    private var content: some View {
        if let order {
            VStack(alignment: .leading, spacing: 15) {
                OrderSummaryView(order: shippedOrder ?? order)
                    .padding(.bottom, CommeraTheme.Spacing.xs)

                packageSelectionCard(for: order)

                OrderHairlineDivider()

                if order.wording == .delivery {
                    shippingDetailsCard

                    OrderHairlineDivider()
                }

                OrderShipToCard(wording: order.wording, addressLines: order.shippingAddressLines)
            }
        } else if let loadErrorMessage {
            OrdersLoadErrorView(message: loadErrorMessage) {
                self.loadErrorMessage = nil
                reloadToken += 1
            }
        } else {
            CommeraLoadingView(title: "Loading order", illustration: .onTheMove)
                .padding(.top, 60)
        }
    }

    private func packageSelectionCard(for order: OrderDetail) -> some View {
        let items = Self.itemsToShip(order)
        let selectedCount = selectedUnitCount(for: order)
        let totalCount = totalRemainingUnits(for: order)
        let allSelected = selectedCount == totalCount && totalCount > 0

        return OrderPanel(spacing: 6) {
            AdaptiveRow(spacing: CommeraTheme.Spacing.sm) {
                Text("Package \(order.packages.count + 1) (\(selectedCount))")
                    .font(.headline)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityAddTraits(.isHeader)

                if items.count > 1 || totalCount > 1 {
                    Button(allSelected ? "Unselect all" : "Select all") {
                        toggleAllSelection(for: order, selectAll: !allSelected)
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CommeraTheme.Colors.hot)
                    .frame(minHeight: 44)
                    .contentShape(.rect)
                    .buttonStyle(.plain)
                }
            }

            ForEach(items) { item in
                if item.id != items.first?.id {
                    OrderHairlineDivider()
                }
                let remaining = Self.remainingQuantity(for: item)
                let chosen = selectedQuantity(for: item)
                ShipPackageItemRowView(
                    item: item,
                    remainingQuantity: remaining,
                    selectedQuantity: chosen,
                    currency: order.currency,
                    onToggle: {
                        toggleSelection(for: item, remaining: remaining)
                    },
                    onChangeQuantity: { newQty in
                        setQuantity(newQty, for: item, max: remaining)
                    }
                )
            }

            if selectedCount > 0 && selectedCount < totalCount {
                let leftOver = totalCount - selectedCount
                OrderHairlineDivider()
                Text("^[\(leftOver) item](inflect: true) will \(order.wording == .pickup ? "be prepared" : "ship") later.")
                    .font(.footnote)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .padding(.top, 6)
            }
        }
    }

    private var shippingDetailsCard: some View {
        OrderPanel(spacing: 0) {
            AdaptiveRow(alignment: .center, spacing: CommeraTheme.Spacing.md) {
                Text("Carrier")
                    .frame(maxWidth: .infinity, alignment: .leading)

                Menu {
                    Picker("Carrier", selection: $carrier) {
                        ForEach(ShippingCarrier.allCases) { option in
                            Text(option.title).tag(option)
                        }
                    }
                } label: {
                    HStack(spacing: 10) {
                        Text(carrier.title)
                        Image(.commeraIconChevronDown)
                            .resizable()
                            .scaledToFit()
                            .frame(width: 16, height: 16)
                            .accessibilityHidden(true)
                    }
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(minHeight: 44)
                    .contentShape(.rect)
                }
                .accessibilityLabel("Carrier")
                .accessibilityValue(carrier.title)
            }
            .frame(minHeight: 48)

            AdaptiveRow(alignment: .center, spacing: CommeraTheme.Spacing.xl) {
                Text("Tracking")

                TextField("Optional", text: $trackingNumber)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                    .submitLabel(.done)
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .padding(.horizontal, CommeraTheme.Spacing.md)
                    .frame(minHeight: 48)
                    .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: CommeraTheme.Radii.control))
                    .accessibilityLabel("Tracking number")
            }
            .frame(minHeight: 48)
        }
        .font(.body)
        .foregroundStyle(CommeraTheme.Colors.ink)
        .sensoryFeedback(.selection, trigger: carrier)
    }

    // MARK: Selection helpers

    private static func itemsToShip(_ order: OrderDetail) -> [OrderLineItem] {
        let remaining = order.items.filter { $0.deliveredQuantity < $0.quantity }
        return remaining.isEmpty ? order.items : remaining
    }

    private static func remainingQuantity(for item: OrderLineItem) -> Int {
        max(1, item.quantity - item.deliveredQuantity)
    }

    private static func defaultSelection(for order: OrderDetail) -> [String: Int] {
        Dictionary(
            uniqueKeysWithValues: itemsToShip(order).map { item in
                (item.id, remainingQuantity(for: item))
            }
        )
    }

    private func selectedQuantity(for item: OrderLineItem) -> Int {
        selectedQuantities[item.id] ?? 0
    }

    private func selectedUnitCount(for order: OrderDetail) -> Int {
        Self.itemsToShip(order).reduce(0) { $0 + selectedQuantity(for: $1) }
    }

    private func totalRemainingUnits(for order: OrderDetail) -> Int {
        Self.itemsToShip(order).reduce(0) { $0 + Self.remainingQuantity(for: $1) }
    }

    private func toggleSelection(for item: OrderLineItem, remaining: Int) {
        if selectedQuantity(for: item) > 0 {
            selectedQuantities[item.id] = 0
        } else {
            selectedQuantities[item.id] = remaining
        }
        selectionFeedbackCount += 1
    }

    private func setQuantity(_ quantity: Int, for item: OrderLineItem, max limit: Int) {
        selectedQuantities[item.id] = min(limit, max(0, quantity))
        selectionFeedbackCount += 1
    }

    private func toggleAllSelection(for order: OrderDetail, selectAll: Bool) {
        if selectAll {
            selectedQuantities = Self.defaultSelection(for: order)
        } else {
            selectedQuantities = Dictionary(
                uniqueKeysWithValues: Self.itemsToShip(order).map { ($0.id, 0) }
            )
        }
        selectionFeedbackCount += 1
    }

    private func primaryButtonTitle(for order: OrderDetail) -> String {
        if shippedOrder != nil { return order.wording.shipped }
        let selected = selectedUnitCount(for: order)
        let total = totalRemainingUnits(for: order)
        if selected == 0 {
            return "Select items to \(order.wording.verb.lowercased())"
        }
        if selected < total {
            return "\(order.wording.verb) \(selected) of \(total) items"
        }
        return order.wording.markShipped
    }

    private func canShip(_ order: OrderDetail) -> Bool {
        (order.canShip || order.needsConfirmation) && selectedUnitCount(for: order) > 0
    }

    // MARK: Networking

    private func loadOrderIfNeeded() async {
        guard order == nil else { return }
        do {
            let loaded = try await sessionStore.makeOrdersRepository().fetchOrder(id: orderID)
            guard !Task.isCancelled else { return }
            order = loaded
            selectedQuantities = Self.defaultSelection(for: loaded)
            carrier = ShippingCarrier.defaultCarrier(forCurrency: loaded.currency)
        } catch {
            guard !Task.isCancelled else { return }
            loadErrorMessage = OrdersErrorMessage.message(for: error)
        }
    }

    private func ship(_ order: OrderDetail) async {
        let selectedCount = selectedUnitCount(for: order)
        let totalCount = totalRemainingUnits(for: order)
        guard selectedCount > 0 else { return }

        let picks: [OrderShipmentPick]? = selectedCount < totalCount
            ? Self.itemsToShip(order).compactMap { item in
                let qty = selectedQuantity(for: item)
                return qty > 0 ? OrderShipmentPick(lineID: item.id, quantity: qty) : nil
            }
            : nil

        guard !isSubmitting else { return }
        errorMessage = nil
        isSubmitting = true
        let tracking = trackingNumber.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            let shipped = try await sessionStore.makeOrdersRepository().shipOrder(
                id: order.name,
                carrier: carrier.rawValue,
                trackingNumber: tracking.isEmpty ? nil : tracking,
                trackingURL: nil,
                items: picks
            )
            if !shipped.canShip {
                withAnimation { scrollPosition.scrollTo(edge: .top) }
                try? await Task.sleep(for: .seconds(0.3))
                shippedOrder = shipped
                isSubmitting = false
                try? await Task.sleep(for: .seconds(1))
            }
            onShipped(shipped)
        } catch {
            errorMessage = OrdersErrorMessage.message(for: error)
            isSubmitting = false
        }
    }
}

#Preview {
    NavigationStack {
        ShipOrderView(orderID: "1048", order: OrderPreviewData.detail) { _ in }
    }
    .environment(AppSessionStore())
}
