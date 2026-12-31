import CommeraCore
import SwiftUI

/// Root adaptive navigation shell wiring Home, Orders, Products/Scanner, Menu, Notifications,
/// Store Switcher, and Search across the Original floating bottom bar.
struct RootShellView: View {
    @Environment(AppSessionStore.self) private var sessionStore
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    @State private var selectedTab: AppTab = .home
    @State private var ordersViewModel = OrdersViewModel()
    @State private var productsViewModel = ProductsViewModel()
    @State private var homeOrdersViewModel = OrdersViewModel()
    @State private var homeProductsViewModel = ProductsViewModel()
    @State private var isShowingStoreSwitcher = false
    @State private var isShowingSignInSheet = false
    @State private var isShowingPushSheet = false
    @State private var homePath = NavigationPath()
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
        case .home: homePath.isEmpty
        case .orders: ordersPath.isEmpty
        case .products: productsPath.isEmpty
        case .menu: menuPath.isEmpty
        }
    }

    private var floatingBar: some View {
        FloatingTabBarView(selectedTab: $selectedTab)
    }

    var body: some View {
        if sessionStore.activeStore == nil {
            NavigationStack {
                StoreSignInView(isModal: false)
            }
            .onAppear { AppShortcut.setAvailable(false) }
        } else {
            TabView(selection: $selectedTab) {
                Tab(value: AppTab.home) {
                    NavigationStack(path: $homePath) {
                        HomeView(
                            onOpenStoreSwitcher: { isShowingStoreSwitcher = true },
                            onOpenPushSettings: { isShowingPushSheet = true },
                            onOpenOrders: { filter in
                                homeOrdersViewModel.clearFilters()
                                homeOrdersViewModel.selectedTab = filter
                                homePath.append(HomeListRoute.orders)
                            },
                            onOpenProducts: { filter in
                                homeProductsViewModel.selectedTab = filter
                                homePath.append(HomeListRoute.products)
                            },
                            onOpenSearch: { homePath.append(SearchRoute.store) },
                            onSelectTopProduct: { title in
                                homePath.append(SearchRoute.products(.all, query: title))
                            },
                            onOpenOrder: { orderID in
                                homePath.append(OrdersRoute.detail(orderID: orderID))
                            }
                        )
                        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                        .navigationDestination(for: HomeListRoute.self) { route in
                            switch route {
                            case .orders: ordersList(homeOrdersViewModel, path: $homePath)
                            case .products: productsList(homeProductsViewModel, path: $homePath)
                            }
                        }
                        .modifier(destinations(on: $homePath))
                    }
                } label: {
                    Label(AppTab.home.title, image: AppTab.home.iconResource)
                }

                Tab(value: AppTab.orders) {
                    NavigationStack(path: $ordersPath) {
                        ordersList(ordersViewModel, path: $ordersPath)
                            .modifier(destinations(on: $ordersPath))
                    }
                } label: {
                    Label(AppTab.orders.title, image: AppTab.orders.iconResource)
                }

                Tab(value: AppTab.products) {
                    NavigationStack(path: $productsPath) {
                        productsList(productsViewModel, path: $productsPath)
                            .modifier(destinations(on: $productsPath))
                    }
                } label: {
                    Label(AppTab.products.title, image: AppTab.products.iconResource)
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
                            }
                        )
                        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
                        .navigationDestination(for: MenuRoute.self) { route in
                            switch route {
                            case .pushSettings:
                                PushSettingsView()
                            }
                        }
                        .modifier(destinations(on: $menuPath))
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
            .task(id: "\(sessionStore.activeStore?.siteOrigin ?? "") \(sessionStore.reconnects)") {
                await sessionStore.loadMetrics()
                guard ordersViewModel.page == nil, let origin = sessionStore.activeStore?.siteOrigin else { return }
                await ordersViewModel.load(
                    using: sessionStore.makeOrdersRepository(),
                    storeOrigin: origin,
                    saved: sessionStore.savedOrdersRepository()
                )
            }
            .onChange(of: scenePhase) {
                if scenePhase == .active { sessionStore.retryIfUnreachable() }
            }
            .onAppear { AppShortcut.setAvailable(true) }
            .onChange(of: AppShortcutInbox.shared.pending, initial: true) { _, shortcut in
                guard let shortcut else { return }
                AppShortcutInbox.shared.pending = nil
                open(shortcut)
            }
        }
    }

    private func ordersList(_ viewModel: OrdersViewModel, path: Binding<NavigationPath>) -> some View {
        OrdersView(
            viewModel: viewModel,
            onOpen: { path.wrappedValue.append($0) },
            onOpenSearch: { path.wrappedValue.append(SearchRoute.orders(viewModel.query)) }
        )
        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
    }

    private func productsList(_ viewModel: ProductsViewModel, path: Binding<NavigationPath>) -> some View {
        ProductsView(
            viewModel: viewModel,
            onOpenSearch: { path.wrappedValue.append(SearchRoute.products(viewModel.selectedTab)) },
            onOpenScanner: { path.wrappedValue.append(ProductsRoute.scanner(initialBarcode: nil)) }
        )
        .toolbarVisibility(usesCustomFloatingBar ? .hidden : .automatic, for: .tabBar)
    }

    private func destinations(on path: Binding<NavigationPath>) -> StoreDestinations {
        StoreDestinations(
            path: path,
            productsViewModel: productsViewModel,
            onOrderShipped: { order in
                path.wrappedValue = NavigationPath()
                ordersViewModel.toastMessage = "Order \(order.displayNumber) shipped"
                selectedTab = .orders
            },
            onOpenDestination: openDestination
        )
    }

    private func open(_ shortcut: AppShortcut) {
        isShowingStoreSwitcher = false
        isShowingSignInSheet = false
        isShowingPushSheet = false
        switch shortcut {
        case .toShip:
            ordersViewModel.selectedTab = .toShip
            ordersPath = NavigationPath()
            selectedTab = .orders
        case .scan, .lowStock:
            productsPath = NavigationPath()
            selectedTab = .products
            if shortcut == .scan {
                productsPath.append(ProductsRoute.scanner(initialBarcode: nil))
            } else {
                productsViewModel.selectedTab = .lowStock
            }
        }
    }

    private func openDestination(_ destination: DashboardDestination) {
        selectedTab = .menu
        menuPath.append(destination)
    }
}

#Preview {
    RootShellView()
        .environment(AppSessionStore())
        .environment(PushNotificationManager())
        .environment(NotificationsViewModel())
}
