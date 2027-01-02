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
    var toastMessage: ToastMessage?
    /// Bumped to force a reload of an unchanged query (e.g. "Try again").
    private(set) var reloadToken = 0

    @ObservationIgnored private var loadedStoreOrigin: String?
    @ObservationIgnored private var loadedQuery: OrderListQuery?
    @ObservationIgnored private var loadGeneration = 0
    @ObservationIgnored private var isLoadingMore = false
    private var nextStart = 0
    private(set) var hasLoadMoreFailed = false

    init(selectedTab: OrderTabFilter = .all) {
        self.selectedTab = selectedTab
    }

    /// Everything the repository is asked for right now.
    var query: OrderListQuery {
        OrderListQuery(
            tab: selectedTab,
            sort: sortOption,
            payment: paymentFilter,
            pageLength: paymentFilter == .all ? OrderListQuery.page : OrderListQuery.largestPage
        )
    }

    var orders: [OrderListItem] {
        page?.orders ?? []
    }

    var hasAllOrders: Bool {
        nextStart >= (page?.total ?? 0)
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
        group.id != dayGroups.last?.id || hasAllOrders
    }

    /// Row caption next to the order number: the time for date sorts, the day for `Highest total`.
    func rowCaption(for order: OrderListItem) -> String {
        if !showsDayHeaders {
            return order.dayGroupLabel
        }
        return order.clockCaption ?? ""
    }

    /// Fetches the current query. Keeps the previous results on screen while it loads.
    /// The first load shows `saved` until the store answers.
    func load(
        using repository: any OrdersRepositoryProtocol,
        storeOrigin: String,
        saved: (any OrdersRepositoryProtocol)? = nil
    ) async {
        let query = query
        if loadedStoreOrigin != storeOrigin {
            page = nil
            errorMessage = nil
        }
        let isRefresh = page != nil && loadedQuery == query

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = true

        do {
            if !isRefresh, let copy = try? await saved?.fetchOrders(query) {
                guard !Task.isCancelled, generation == loadGeneration else { return }
                show(copy, for: query, storeOrigin: storeOrigin, fetchedCount: query.pageLength)
            }
            let wanted = isRefresh ? nextStart : 0
            var fetched = try await repository.fetchOrders(query)
            var next = query
            next.start = query.pageLength
            while next.start < min(wanted, fetched.total) {
                fetched = try await fetched.adding(repository.fetchOrders(next))
                next.start += query.pageLength
            }
            guard !Task.isCancelled, generation == loadGeneration else { return }
            show(fetched, for: query, storeOrigin: storeOrigin, fetchedCount: next.start)
        } catch {
            guard !Task.isCancelled, generation == loadGeneration else { return }
            let message = OrdersErrorMessage.message(for: error)
            if page == nil || loadedQuery != query {
                page = nil
                errorMessage = message
            } else if error as? CommeraAPIError != .offline {
                toastMessage = ToastMessage(text: message, isSuccess: false)
            }
        }

        if generation == loadGeneration {
            isLoading = false
        }
    }

    /// Adds the next page of older orders.
    func loadMore(using repository: any OrdersRepositoryProtocol) async {
        guard let page, var next = loadedQuery, !isLoading, !isLoadingMore, !hasAllOrders else { return }
        isLoadingMore = true
        hasLoadMoreFailed = false
        defer { isLoadingMore = false }
        let generation = loadGeneration
        next.start = nextStart
        do {
            let fetched = try await repository.fetchOrders(next)
            guard generation == loadGeneration else { return }
            nextStart += next.pageLength
            self.page = page.adding(fetched)
        } catch {
            hasLoadMoreFailed = !Task.isCancelled
        }
    }

    /// Whether `order` is close enough to the end to fetch the next page.
    func isNearEnd(_ order: OrderListItem) -> Bool {
        !hasAllOrders && !hasLoadMoreFailed && orders.suffix(10).contains { $0.id == order.id }
    }

    private func show(_ fetched: OrderListPage, for query: OrderListQuery, storeOrigin: String, fetchedCount: Int) {
        page = fetched
        nextStart = fetchedCount
        loadedQuery = query
        loadedStoreOrigin = storeOrigin
        errorMessage = nil
        hasLoadMoreFailed = false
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

private extension OrderListPage {
    func adding(_ next: OrderListPage) -> OrderListPage {
        let known = Set(orders.map(\.id))
        return OrderListPage(orders: orders + next.orders.filter { !known.contains($0.id) }, total: next.total, tabCounts: next.tabCounts)
    }
}
