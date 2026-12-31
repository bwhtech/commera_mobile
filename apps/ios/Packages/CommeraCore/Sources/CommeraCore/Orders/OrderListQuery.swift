import Foundation

/// Everything the Orders list asks a repository for: tab, search text, sort, payment filter and page.
public struct OrderListQuery: Sendable, Equatable, Hashable {
    public static let page = 50
    /// The store cannot filter by payment, so that filter reads the biggest pages it allows.
    public static let largestPage = 100

    public var tab: OrderTabFilter
    public var search: String
    public var sort: OrderSortOption
    public var payment: OrderPaymentFilter
    public var start: Int
    public var pageLength: Int

    public init(
        tab: OrderTabFilter = .all,
        search: String = "",
        sort: OrderSortOption = .newest,
        payment: OrderPaymentFilter = .all,
        start: Int = 0,
        pageLength: Int = OrderListQuery.page
    ) {
        self.tab = tab
        self.search = search
        self.sort = sort
        self.payment = payment
        self.start = start
        self.pageLength = pageLength
    }
}
