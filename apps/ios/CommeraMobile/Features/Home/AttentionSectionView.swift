import CommeraCore
import SwiftUI

/// Home's Needs attention list: orders to ship, unpaid orders and items low on stock, each naming who or what.
struct AttentionSectionView: View {
    let payload: HomeMetricsPayload
    let onOpenOrders: (OrderTabFilter) -> Void
    let onOpenLowStock: () -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var toShip: [OrderListItem] = []
    @State private var unpaid: [OrderListItem] = []
    @State private var lowStock: [FlatInventorySKU] = []

    private var previewCount: Int {
        dynamicTypeSize >= .accessibility1 ? 0 : 3
    }

    var body: some View {
        let counts = payload.attention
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
                if counts.ordersToShip > 0 { Divider().merchantHairline() }
                orderRow(
                    title: counts.unpaidOrders == 1 ? "1 unpaid order" : "\(counts.unpaidOrders) unpaid orders",
                    orders: unpaid,
                    total: counts.unpaidOrders,
                    fill: CommeraTheme.Colors.rose,
                    filter: .unpaid
                )
            }
            if counts.lowStock > 0 {
                if counts.ordersToShip + counts.unpaidOrders > 0 { Divider().merchantHairline() }
                AttentionRowView(
                    title: counts.lowStock == 1 ? "1 item low on stock" : "\(counts.lowStock) items low on stock",
                    names: lowStock.prefix(1).map(\.productTitle),
                    total: counts.lowStock,
                    action: onOpenLowStock
                ) {
                    ForEach(lowStock.prefix(previewCount)) { sku in
                        AuthenticatedImageView(path: sku.imagePath, swatchHex: sku.swatchHex, cornerRadius: 18)
                            .attentionPreview()
                    }
                }
            }
            if counts.ordersToShip + counts.unpaidOrders + counts.lowStock == 0 {
                Text("All caught up. New orders and low stock will show here.")
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .padding(.vertical, CommeraTheme.Spacing.md)
            }
        }
        .merchantSection()
        .task(id: payload) {
            async let shipping = firstOrders(.toShip)
            async let owing = firstOrders(.unpaid)
            async let running = try? sessionStore.makeCatalogRepository().fetchLowStockSKUs()
            (toShip, unpaid) = await (shipping, owing)
            var seen: Set<String> = []
            lowStock = Array((await running ?? []).filter { seen.insert($0.variantName).inserted }.prefix(3))
        }
    }

    private func orderRow(title: String, orders: [OrderListItem], total: Int, fill: Color, filter: OrderTabFilter) -> some View {
        AttentionRowView(
            title: title,
            names: orders.map { String($0.customerName.prefix { $0 != " " }) },
            total: total,
            action: { onOpenOrders(filter) }
        ) {
            ForEach(orders.prefix(previewCount)) { order in
                CustomerInitialsView(name: order.customerName, fill: fill)
            }
        }
    }

    private func firstOrders(_ tab: OrderTabFilter) async -> [OrderListItem] {
        (try? await sessionStore.makeOrdersRepository().fetchOrders(OrderListQuery(tab: tab, pageLength: 3)).orders) ?? []
    }
}
