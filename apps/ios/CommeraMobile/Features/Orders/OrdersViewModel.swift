import CommeraCore
import Foundation
import Observation

/// State for the Orders queue: tab, search, sort, payment filter and the loaded page.
/// Owned by the Orders tab (create it once, e.g. in `RootShellView`) so filters, scroll context
/// and toasts survive pushes and tab switches.
@Observable
final class OrdersViewModel {
    var selectedTab: OrderTabFilter
    var searchText = ""
    var sortOption: OrderSortOption = .newest
    var paymentFilter: OrderPaymentFilter = .all
    private(set) var page: OrderListPage?
    private(set) var isLoading = false
    var errorMessage: String?
    var toastMessage: String?
    /// Bumped to force a reload of an unchanged query (e.g. "Try again").
    private(set) var reloadToken = 0

    @ObservationIgnored private var loadedQuery: OrderListQuery?
    @ObservationIgnored private var loadedStoreOrigin: String?
    @ObservationIgnored private var loadGeneration = 0

    init(selectedTab: OrderTabFilter = .all) {
        self.selectedTab = selectedTab
    }

    /// Everything the repository is asked for right now.
    var query: OrderListQuery {
        OrderListQuery(
            tab: selectedTab,
            search: searchText.trimmingCharacters(in: .whitespacesAndNewlines),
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

    var hasSearchOrFilters: Bool {
        !query.search.isEmpty || selectedTab != .all || hasPaymentFilter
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

    /// Row caption next to the order number: the time for date sorts, the day for `Highest total`.
    func rowCaption(for order: OrderListItem) -> String {
        if !showsDayHeaders {
            return order.dayGroupLabel
        }
        if let timeLabel = order.timeLabel {
            return timeLabel
        }
        guard let placedDate = order.placedDate else { return "" }
        let components = Calendar.current.dateComponents([.hour, .minute, .second], from: placedDate)
        if components.hour == 0, components.minute == 0, components.second == 0 {
            return ""
        }
        return placedDate.formatted(date: .omitted, time: .shortened)
    }

    /// Fetches the current query. Keeps the previous results on screen while it loads, and
    /// waits briefly while the search text is still changing so typing does not flood the store.
    func load(using repository: any OrdersRepositoryProtocol, storeOrigin: String, debounceSearch: Bool = true) async {
        let query = query
        if loadedStoreOrigin != storeOrigin {
            page = nil
            errorMessage = nil
        }

        if debounceSearch, let loadedQuery, loadedQuery.search != query.search, page != nil {
            do {
                try await Task.sleep(for: .milliseconds(250))
            } catch {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = true

        do {
            let fetched = try await repository.fetchOrders(query)
            guard !Task.isCancelled, generation == loadGeneration else { return }
            page = fetched
            loadedQuery = query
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
        await load(using: repository, storeOrigin: storeOrigin, debounceSearch: false)
    }

    /// Retries after a failed first load.
    func retry() {
        errorMessage = nil
        reloadToken += 1
    }

    func clearSearchAndFilters() {
        searchText = ""
        selectedTab = .all
        paymentFilter = .all
    }
}
