import CommeraCore
import SwiftUI

/// Home's Needs attention list: orders to ship, unpaid orders and items low on stock, each naming who or what.
struct AttentionSectionView: View {
    let payload: HomeMetricsPayload
    let onOpenOrders: (OrderTabFilter) -> Void
    let onOpenLowStock: () -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var toShip: [OrderListItem] = []
    @State private var unpaid: [OrderListItem] = []
    @State private var lowStock: [FlatInventorySKU]?

    var body: some View {
        let counts = payload.attention
        let lowStockCount = lowStock?.count ?? counts.lowStock
        VStack(alignment: .leading, spacing: 0) {
            if counts.ordersToShip > 0 {
                orderRow(
                    title: counts.ordersToShip == 1 ? "1 order to ship" : "\(counts.ordersToShip) orders to ship",
                    orders: toShip,
                    total: counts.ordersToShip,
                    fill: CommeraTheme.Colors.tint,
                    filter: .toShip
                )
            }
            if counts.unpaidOrders > 0 {
                orderRow(
                    title: counts.unpaidOrders == 1 ? "1 unpaid order" : "\(counts.unpaidOrders) unpaid orders",
                    orders: unpaid,
                    total: counts.unpaidOrders,
                    fill: CommeraTheme.Colors.rose,
                    filter: .unpaid
                )
            }
            if lowStockCount > 0 {
                AttentionRowView(
                    title: lowStockCount == 1 ? "1 item low on stock" : "\(lowStockCount) items low on stock",
                    names: (lowStock ?? []).prefix(1).map(\.productTitle),
                    total: lowStockCount,
                    previews: lowStockPreviews.map { AttentionPreview(id: $0.id, imagePath: $0.imagePath, swatchHex: $0.swatchHex) },
                    action: onOpenLowStock
                )
            }
            if counts.ordersToShip + counts.unpaidOrders + lowStockCount == 0 {
                Text("All caught up. New orders and low stock will show here.")
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .padding(.vertical, CommeraTheme.Spacing.md)
            }
        }
        .merchantSection()
        .task(id: AttentionLoad(payload: payload, isLoading: sessionStore.isLoadingMetrics)) {
            if sessionStore.isLoadingMetrics, let orders = sessionStore.savedOrdersRepository(),
               let catalog = sessionStore.savedCatalogRepository() {
                await loadPreviews(orders: orders, catalog: catalog)
            } else {
                await loadPreviews(orders: sessionStore.makeOrdersRepository(), catalog: sessionStore.makeCatalogRepository())
            }
        }
    }

    private var lowStockPreviews: [FlatInventorySKU] {
        var seen: Set<String> = []
        return Array((lowStock ?? []).filter { seen.insert($0.variantName).inserted }.prefix(3))
    }

    private func orderRow(title: String, orders: [OrderListItem], total: Int, fill: Color, filter: OrderTabFilter) -> some View {
        AttentionRowView(
            title: title,
            names: orders.map { String($0.customerName.prefix { $0 != " " }) },
            total: total,
            previews: orders.prefix(3).map {
                AttentionPreview(id: $0.id, imagePath: $0.imagePath, customerName: $0.customerName, fill: fill)
            },
            action: { onOpenOrders(filter) }
        )
    }

    private func loadPreviews(orders: any OrdersRepositoryProtocol, catalog: any CatalogRepositoryProtocol) async {
        async let shipping = try? orders.fetchOrders(OrderListQuery(tab: .toShip, pageLength: 3)).orders
        async let owing = try? orders.fetchOrders(OrderListQuery(tab: .unpaid, pageLength: 3)).orders
        async let running = try? catalog.fetchLowStockSKUs()
        let (newToShip, newUnpaid, newLowStock) = await (shipping, owing, running)
        guard !Task.isCancelled else { return }
        toShip = newToShip ?? toShip
        unpaid = newUnpaid ?? unpaid
        lowStock = newLowStock ?? lowStock
    }
}

private struct AttentionLoad: Equatable {
    let payload: HomeMetricsPayload
    let isLoading: Bool
}
