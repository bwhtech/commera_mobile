import CommeraCore
import SwiftUI

/// Root adaptive navigation shell wiring Home, Orders, Products/Scanner, Menu, Notifications,
/// Store Switcher, and global Store Search across the Original floating bottom bar.
struct RootShellView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    @State private var selectedTab: AppTab = .home
    @State private var ordersViewModel = OrdersViewModel()
    @State private var productsViewModel = ProductsViewModel()
    @State private var isShowingStoreSwitcher = false
    @State private var isShowingSignInSheet = false
    @State private var isShowingPushSheet = false
    @State private var isShowingSearchSheet = false
    @State private var menuPath = NavigationPath()
    @State private var ordersPath = NavigationPath()
    @State private var productsPath = NavigationPath()

    private var usesCustomFloatingBar: Bool {
        if #available(iOS 26.0, *) {
            return false
        }
        return horizontalSizeClass != .regular
    }

    private var showsBarAsInset: Bool {
        switch selectedTab {
        case .home: true
        case .flow: false
        case .orders: ordersPath.isEmpty
        case .products: productsPath.isEmpty
        case .menu: menuPath.isEmpty
        }
    }

    private var floatingBar: some View {
        FloatingTabBarView(selectedTab: $selectedTab, onOpenSearch: { isShowingSearchSheet = true })
    }

    var body: some View {
        if sessionStore.activeStore == nil {
            NavigationStack {
                StoreSignInView(isModal: false)
            }
        } else {
            TabView(selection: $selectedTab) {
                Tab(value: AppTab.home) {
                    NavigationStack {
                        HomeView(
                            onSelectOrdersTab: { selectedTab = .orders },
                            onSelectProductsTab: { selectedTab = .products },
                            onOpenStoreSwitcher: { isShowingStoreSwitcher = true },
                            onOpenPushSettings: { isShowingPushSheet = true },
                            onSelectOrdersFilter: { filter in
                                ordersViewModel.selectedTab = filter
                            },
                            onSelectLowStock: {
                                productsViewModel.selectedTab = .lowStock
                            },
                            onOpenOrder: { orderID in
                                ordersPath.append(OrdersRoute.detail(orderID: orderID))
                            }
                        )
                        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                    }
                } label: {
                    Label(AppTab.home.title, image: AppTab.home.iconResource)
                }

                Tab(value: AppTab.orders) {
                    NavigationStack(path: $ordersPath) {
                        OrdersView(viewModel: ordersViewModel) { orderID in
                            ordersPath.append(OrdersRoute.detail(orderID: orderID))
                        }
                        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                        .navigationDestination(for: OrdersRoute.self) { route in
                            switch route {
                            case .detail(let orderID):
                                OrderDetailView(
                                    orderID: orderID,
                                    onShipOrder: { detail in
                                        ordersPath.append(OrdersRoute.ship(orderID: detail.name))
                                    },
                                    onOrderUpdated: { _ in
                                        Task { await sessionStore.loadMetrics() }
                                    }
                                )
                            case .ship(let orderID):
                                ShipOrderView(orderID: orderID) { shippedOrder in
                                    if shippedOrder.canShip {
                                        if !ordersPath.isEmpty {
                                            ordersPath.removeLast()
                                        }
                                    } else {
                                        ordersViewModel.toastMessage = "Order \(shippedOrder.displayNumber) shipped"
                                        ordersPath = NavigationPath()
                                    }
                                    Task { await sessionStore.loadMetrics() }
                                }
                            }
                        }
                        .navigationDestination(for: DashboardDestination.self) { destination in
                            DashboardWebView(destination: destination)
                        }
                    }
                } label: {
                    Label(AppTab.orders.title, image: AppTab.orders.iconResource)
                }

                Tab(value: AppTab.products) {
                    NavigationStack(path: $productsPath) {
                        ProductsView(path: $productsPath, viewModel: productsViewModel)
                            .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                            .navigationDestination(for: DashboardDestination.self) { destination in
                                DashboardWebView(destination: destination)
                            }
                    }
                } label: {
                    Label(AppTab.products.title, image: AppTab.products.iconResource)
                }

                Tab(value: AppTab.flow) {
                    // Keep Flow's fixed composer inside the space above the floating bar.
                    VStack(spacing: 0) {
                        DashboardWebView(destination: .flow)
                            .id(ObjectIdentifier(sessionStore.dashboardDataStore))
                        if usesCustomFloatingBar { floatingBar }
                    }
                    .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                } label: {
                    Label(AppTab.flow.title, image: AppTab.flow.iconResource)
                }

                Tab(value: AppTab.menu) {
                    NavigationStack(path: $menuPath) {
                        MenuView(
                            onOpenStoreSwitcher: { isShowingStoreSwitcher = true },
                            onOpenSignIn: { isShowingSignInSheet = true },
                            onOpenDestination: openDestination,
                            onOpenScanner: {
                                selectedTab = .products
                                productsPath.append(ProductsRoute.scanner(initialBarcode: nil))
                            },
                            onOpenLowStock: {
                                productsViewModel.selectedTab = .lowStock
                                selectedTab = .products
                            },
                            onOpenOrder: { orderID in
                                selectedTab = .orders
                                ordersPath.append(OrdersRoute.detail(orderID: orderID))
                            }
                        )
                        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                        .navigationDestination(for: MenuRoute.self) { route in
                            switch route {
                            case .pushSettings:
                                PushSettingsView()
                            }
                        }
                        .navigationDestination(for: DashboardDestination.self) { destination in
                            DashboardWebView(destination: destination)
                        }
                    }
                } label: {
                    Label(AppTab.menu.title, image: AppTab.menu.iconResource)
                }
            }
            .tabViewStyle(.sidebarAdaptable)
            .safeAreaInset(edge: .bottom) {
                if usesCustomFloatingBar && showsBarAsInset {
                    floatingBar
                }
            }
            .sheet(isPresented: $isShowingStoreSwitcher) {
                StoreSwitcherSheet()
            }
            .sheet(isPresented: $isShowingSignInSheet) {
                NavigationStack {
                    StoreSignInView(isModal: true)
                }
            }
            .sheet(isPresented: $isShowingPushSheet) {
                NavigationStack {
                    PushSettingsView()
                        .toolbar {
                            ToolbarItem(placement: .confirmationAction) {
                                Button("Done") {
                                    isShowingPushSheet = false
                                }
                            }
                        }
                }
            }
            .sheet(isPresented: $isShowingSearchSheet) {
                SearchStoreSheet(
                    onSelectOrder: { orderID in
                        selectedTab = .orders
                        ordersPath.append(OrdersRoute.detail(orderID: orderID))
                    },
                    onSelectProduct: { listingID in
                        selectedTab = .products
                        productsPath.append(ProductsRoute.edit(listingID: listingID, focusSKU: nil))
                    },
                    onOpenDestination: openDestination
                )
            }
            .task(id: sessionStore.activeStore?.siteOrigin) {
                await sessionStore.loadMetrics()
            }
        }
    }

    private func openDestination(_ destination: DashboardDestination) {
        if destination == .flow {
            selectedTab = .flow
        } else {
            selectedTab = .menu
            menuPath.append(destination)
        }
    }
}

#Preview {
    RootShellView()
        .environment(AppSessionStore())
        .environment(PushNotificationManager())
}
