import CommeraCore
import SwiftUI

/// Full search page pushed from Home, Orders and Products. Orders and Products keep their filter tabs,
/// and low-stock results can be restocked in place.
struct SearchView: View {
    let route: SearchRoute
    let productsViewModel: ProductsViewModel
    let onOpenOrder: (OrdersRoute) -> Void
    let onOpenDestination: (DashboardDestination) -> Void

    @Environment(AppSessionStore.self) private var sessionStore
    @State private var isSearching = false
    @State private var query = ""
    @State private var orderFilters = OrderListQuery()
    @State private var productTab = ProductTabFilter.all
    @State private var orders: [OrderListItem] = []
    @State private var isLoadingOrders = true
    @State private var haveOrdersFailed = false
    @State private var attempt = 0
    @State private var restockSKU: FlatInventorySKU?

    init(
        route: SearchRoute,
        productsViewModel: ProductsViewModel,
        onOpenOrder: @escaping (OrdersRoute) -> Void,
        onOpenDestination: @escaping (DashboardDestination) -> Void
    ) {
        self.route = route
        self.productsViewModel = productsViewModel
        self.onOpenOrder = onOpenOrder
        self.onOpenDestination = onOpenDestination
        switch route {
        case .store:
            break
        case let .orders(filters):
            _orderFilters = State(initialValue: filters)
        case let .products(tab, query):
            _productTab = State(initialValue: tab)
            _query = State(initialValue: query)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            filterTabs
                .padding(.vertical, CommeraTheme.Spacing.xs)

            List {
                orderResults
                productResults
                destinationResults
                notice
            }
            .plainList()
            .scrollDismissesKeyboard(.immediately)
        }
        .background(CommeraTheme.Colors.paper)
        .navigationTitle("Search")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(CommeraTheme.Colors.paper, for: .navigationBar)
        .searchable(
            text: $query,
            isPresented: $isSearching,
            placement: .navigationBarDrawer(displayMode: .always),
            prompt: route.prompt
        )
        .textInputAutocapitalization(.never)
        .autocorrectionDisabled()
        .onAppear {
            if query.isEmpty, orders.isEmpty { isSearching = true }
        }
        .task(id: OrderSearch(query: trimmedQuery, filters: orderFilters, attempt: attempt)) {
            await searchOrders()
        }
        .task(id: attempt) {
            guard route.searchesProducts else { return }
            await productsViewModel.load(
                using: sessionStore.makeCatalogRepository(),
                storeID: sessionStore.activeStore?.siteOrigin
            )
        }
        .sheet(item: $restockSKU) { sku in
            StockAdjustSheet(sku: sku) { mode, quantity in
                try await productsViewModel.adjustStock(sku: sku, mode: mode, quantity: quantity)
            }
        }
        .toastBanner(message: Bindable(productsViewModel).toastMessage)
    }

    // MARK: Results

    private var trimmedQuery: String {
        query.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private var resultLimit: Int {
        guard route == .store else { return 50 }
        return trimmedQuery.isEmpty ? 3 : 8
    }

    private var listings: [ProductListing] {
        guard route.searchesProducts, !productTab.showsSKURows else { return [] }
        return Array(productsViewModel.listings(in: productTab).filter { $0.matches(query: query) }.prefix(resultLimit))
    }

    private var lowStockSKUs: [FlatInventorySKU] {
        guard productTab.showsSKURows else { return [] }
        return productsViewModel.lowStockSKUs.filter { $0.matches(query: query) }
    }

    private var destinations: [DashboardDestination] {
        guard route == .store, !trimmedQuery.isEmpty else { return [] }
        return [.customers, .discounts, .analytics, .storeSettings].filter {
            $0.title.localizedStandardContains(trimmedQuery)
        }
    }

    private var haveProductsFailed: Bool {
        route.searchesProducts && productsViewModel.errorMessage != nil
    }

    private var isLoading: Bool {
        (route.searchesOrders && isLoadingOrders)
            || (route.searchesProducts && !productsViewModel.hasLoaded && !haveProductsFailed)
    }

    private var filterTitle: String? {
        let titles = [
            orderFilters.tab == .all ? nil : orderFilters.tab.title,
            orderFilters.payment == .all ? nil : orderFilters.payment.title,
            productTab == .all ? nil : productTab.title
        ].compactMap { $0 }
        return titles.isEmpty ? nil : titles.joined(separator: " · ")
    }

    @ViewBuilder
    private var filterTabs: some View {
        switch route {
        case .store:
            EmptyView()
        case .orders:
            FilterTabStripView(tabs: OrderTabFilter.allCases, selection: $orderFilters.tab, title: \.title)
        case .products:
            FilterTabStripView(tabs: ProductTabFilter.allCases, selection: $productTab, title: \.title)
        }
    }

    @ViewBuilder
    private var orderResults: some View {
        if !orders.isEmpty {
            if orderFilters.payment != .all {
                sectionTitle("Orders · \(orderFilters.payment.title)")
            } else if trimmedQuery.isEmpty, filterTitle == nil {
                sectionTitle("Recent orders")
            } else if route == .store {
                sectionTitle("Orders")
            }
            ForEach(orders) { order in
                OrderRowView(order: order, caption: caption(for: order), onOpen: onOpenOrder)
            }
        }
    }

    @ViewBuilder
    private var productResults: some View {
        if !listings.isEmpty {
            if trimmedQuery.isEmpty || route == .store {
                sectionTitle("Products")
            }
            ForEach(listings) { listing in
                SearchProductRowView(listing: listing) { restockSKU = $0 }
            }
        }
        if !lowStockSKUs.isEmpty {
            sectionTitle("Tap + to restock")
            ForEach(lowStockSKUs) { sku in
                LowStockSKURowView(sku: sku) { restockSKU = sku }
                    .plainListRow()
            }
        }
    }

    @ViewBuilder
    private var destinationResults: some View {
        if !destinations.isEmpty {
            sectionTitle("Store dashboard")
            ForEach(destinations) { destination in
                Button(destination.title) { onOpenDestination(destination) }
                    .foregroundStyle(CommeraTheme.Colors.ink)
                    .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                    .contentShape(.rect)
                    .buttonStyle(.plain)
                    .plainListRow()
            }
        }
    }

    @ViewBuilder
    private var notice: some View {
        let hasResults = !orders.isEmpty || !listings.isEmpty || !lowStockSKUs.isEmpty || !destinations.isEmpty
        Group {
            if isLoading {
                if !hasResults && trimmedQuery.isEmpty {
                    LoadingSkeletonView(title: "Loading your store")
                        .padding(.vertical, CommeraTheme.Spacing.lg)
                } else if !hasResults {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 56)
                }
            } else if haveOrdersFailed || haveProductsFailed {
                StateNoticeView(
                    title: haveOrdersFailed && haveProductsFailed ? "Couldn't search your store"
                        : haveOrdersFailed ? "Couldn't search orders" : "Couldn't search products",
                    message: "Check your connection and try again.",
                    actionTitle: "Try again"
                ) { attempt += 1 }
            } else if hasResults {
                EmptyView()
            } else if let filterTitle {
                StateNoticeView(
                    title: trimmedQuery.isEmpty ? "Nothing in \(filterTitle)" : "No results for \"\(trimmedQuery)\" in \(filterTitle)",
                    message: "Look through everything instead.",
                    actionTitle: route.searchesOrders ? "Search all orders" : "Search all products"
                ) {
                    orderFilters.tab = .all
                    orderFilters.payment = .all
                    productTab = .all
                }
            } else if trimmedQuery.isEmpty {
                StateNoticeView(title: "Nothing here yet", message: "Orders and products will appear here.")
            } else {
                StateNoticeView(
                    title: "No results for \"\(trimmedQuery)\"",
                    message: route.noResultsHint,
                    actionTitle: "Clear search"
                ) { query = "" }
            }
        }
        .plainListRow()
    }

    private func sectionTitle(_ title: String) -> some View {
        Text(title)
            .font(.headline)
            .foregroundStyle(CommeraTheme.Colors.ink)
            .accessibilityAddTraits(.isHeader)
            .padding(.top, 14)
            .plainListRow()
    }

    private func caption(for order: OrderListItem) -> String {
        if order.itemSummary != nil, !trimmedQuery.isEmpty, !order.searchableText.localizedStandardContains(trimmedQuery) {
            return "Contains \"\(trimmedQuery)\""
        }
        return order.dayGroupLabel == "Today" ? order.clockCaption ?? "Today" : order.dayGroupLabel
    }

    // MARK: Loading

    private func searchOrders() async {
        guard route.searchesOrders else { return }
        isLoadingOrders = true
        if !trimmedQuery.isEmpty {
            do { try await Task.sleep(for: .milliseconds(250)) } catch { return }
        }
        var request = orderFilters
        request.search = trimmedQuery
        request.pageLength = request.payment == .all ? resultLimit : OrderListQuery.largestPage
        do {
            let found = try await sessionStore.makeOrdersRepository().fetchOrders(request).orders
            guard !Task.isCancelled else { return }
            orders = Array(found.prefix(resultLimit))
            haveOrdersFailed = false
        } catch {
            guard !Task.isCancelled else { return }
            orders = []
            haveOrdersFailed = true
        }
        isLoadingOrders = false
    }
}

private struct OrderSearch: Equatable {
    let query: String
    let filters: OrderListQuery
    let attempt: Int
}
