import CommeraCore
import SwiftUI

/// Screens any tab can push, so opening an order or product keeps the merchant's place.
struct StoreDestinations: ViewModifier {
    @Binding var path: NavigationPath
    let productsViewModel: ProductsViewModel
    let onOrderShipped: (OrderDetail) -> Void
    let onOpenDestination: (DashboardDestination) -> Void

    @Environment(AppSessionStore.self) private var sessionStore

    func body(content: Content) -> some View {
        content
            .navigationDestination(for: OrdersRoute.self, destination: { orderScreen($0).toolbarVisibility(.hidden, for: .tabBar) })
            .navigationDestination(for: ProductsRoute.self, destination: { productScreen($0).toolbarVisibility(.hidden, for: .tabBar) })
            .navigationDestination(for: SearchRoute.self) { route in
                SearchView(
                    route: route,
                    productsViewModel: productsViewModel,
                    onOpenOrder: { path.append($0) },
                    onOpenDestination: onOpenDestination
                )
                .toolbarVisibility(.hidden, for: .tabBar)
            }
            .navigationDestination(for: DashboardDestination.self) { destination in
                DashboardWebView(destination: destination)
            }
    }

    @ViewBuilder
    private func orderScreen(_ route: OrdersRoute) -> some View {
        switch route {
        case let .detail(orderID, isRecordingPayment):
            OrderDetailView(
                orderID: orderID,
                isRecordingPayment: isRecordingPayment,
                onShipOrder: { path.append(OrdersRoute.ship(orderID: $0.name)) },
                onOrderUpdated: { _ in Task { await sessionStore.loadMetrics() } }
            )
        case let .ship(orderID):
            ShipOrderView(orderID: orderID) { order in
                if order.canShip {
                    path.removeLast()
                } else {
                    onOrderShipped(order)
                }
                Task { await sessionStore.loadMetrics() }
            }
        }
    }

    @ViewBuilder
    private func productScreen(_ route: ProductsRoute) -> some View {
        switch route {
        case let .edit(listingID, focusSKU):
            EditProductView(listingID: listingID, focusSKU: focusSKU)
        case let .scanner(initialBarcode):
            ScanInventoryView(initialBarcode: initialBarcode)
                .id(sessionStore.activeStore?.siteOrigin)
        }
    }
}
