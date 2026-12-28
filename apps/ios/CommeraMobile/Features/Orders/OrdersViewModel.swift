import CommeraCore
import Foundation
import Observation

/// State for the Orders queue: tab, sort, payment filter and the loaded page.
/// Owned by the Orders tab (create it once, e.g. in `RootShellView`) so filters, scroll context
/// and toasts survive pushes and tab switches.
@Observable
final class OrdersViewModel {
    var selectedTab: OrderTabFilter
    var sortOption: OrderSortOption = .newest
    var paymentFilter: OrderPaymentFilter = .all
    private(set) var page: OrderListPage?
    private(set) var isLoading = false
    var errorMessage: String?
    var toastMessage: String?
    /// Bumped to force a reload of an unchanged query (e.g. "Try again").
    private(set) var reloadToken = 0

    @ObservationIgnored private var loadedStoreOrigin: String?
    @ObservationIgnored private var loadGeneration = 0

    init(selectedTab: OrderTabFilter = .all) {
        self.selectedTab = selectedTab
    }

    /// Everything the repository is asked for right now.
    var query: OrderListQuery {
        OrderListQuery(
            tab: selectedTab,
            sort: sortOption,
            payment: paymentFilter
        )
    }

    var orders: [OrderListItem] {
        page?.orders ?? []
    }

    /// True only for the first load, when there is nothing to show yet.
    var isInitialLoading: Bool {
        page == nil && errorMessage == nil
    }

    var hasCustomSort: Bool {
        sortOption != .newest
    }

    var hasPaymentFilter: Bool {
        paymentFilter != .all
    }

    var hasFilters: Bool {
        selectedTab != .all || hasPaymentFilter
    }

    /// Day headers follow the prototype: shown for date sorts, hidden for `Highest total`.
    var showsDayHeaders: Bool {
        sortOption.groupsByDay
    }

    /// Orders split into consecutive day runs, or one unlabeled group when sorted by total.
    var dayGroups: [OrderDayGroup] {
        guard showsDayHeaders else {
            return orders.isEmpty ? [] : [OrderDayGroup(label: nil, orders: orders)]
        }

        var groups: [OrderDayGroup] = []
        for order in orders {
            if let last = groups.indices.last, groups[last].label == order.dayGroupLabel {
                groups[last].orders.append(order)
            } else {
                groups.append(OrderDayGroup(label: order.dayGroupLabel, orders: [order]))
            }
        }
        return groups
    }

    /// False for the oldest day while more orders are still on the server.
    func isComplete(_ group: OrderDayGroup) -> Bool {
        group.id != dayGroups.last?.id || orders.count >= (page?.total ?? 0)
    }

    /// Row caption next to the order number: the time for date sorts, the day for `Highest total`.
    func rowCaption(for order: OrderListItem) -> String {
        if !showsDayHeaders {
            return order.dayGroupLabel
        }
        return order.clockCaption ?? ""
    }

    /// Fetches the current query. Keeps the previous results on screen while it loads.
    func load(using repository: any OrdersRepositoryProtocol, storeOrigin: String) async {
        let query = query
        if loadedStoreOrigin != storeOrigin {
            page = nil
            errorMessage = nil
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = true

        do {
            let fetched = try await repository.fetchOrders(query)
            guard !Task.isCancelled, generation == loadGeneration else { return }
            page = fetched
            loadedStoreOrigin = storeOrigin
            errorMessage = nil
        } catch {
            guard !Task.isCancelled, generation == loadGeneration else { return }
            let message = OrdersErrorMessage.message(for: error)
            if page == nil {
                errorMessage = message
            } else {
                toastMessage = message
            }
        }

        if generation == loadGeneration {
            isLoading = false
        }
    }

    /// Pull-to-refresh: reloads the current query immediately.
    func refresh(using repository: any OrdersRepositoryProtocol, storeOrigin: String) async {
        await load(using: repository, storeOrigin: storeOrigin)
    }

    /// Retries after a failed first load.
    func retry() {
        errorMessage = nil
        reloadToken += 1
    }

    func clearFilters() {
        selectedTab = .all
        paymentFilter = .all
    }
}
