import CommeraCore
import Foundation
import Observation

/// Builds the Notifications sheet feed from the active store: the newest order,
/// the lowest-stock size, and the next payout (prototype demo payout in the store's currency).
@Observable
final class NotificationsViewModel {
    private(set) var notifications: [MerchantNotification] = []
    private(set) var payout: PayoutSummary = .demo
    private(set) var isLoading = false
    private(set) var hasLoaded = false

    /// Notification IDs the merchant has opened, kept across reloads.
    private var readIDs: Set<String> = []

    var hasUnread: Bool {
        notifications.contains(where: \.isUnread)
    }

    func load(from sessionStore: AppSessionStore) async {
        isLoading = true
        defer {
            isLoading = false
            hasLoaded = true
        }

        let payout = PayoutSummary.storeDemo(for: sessionStore.activeStore)
        let ordersRepository = sessionStore.makeOrdersRepository()
        let catalogRepository = sessionStore.makeCatalogRepository()

        var items: [MerchantNotification] = []

        let newestQuery = OrderListQuery(sort: .newest, pageLength: 1)
        if let newestOrder = try? await ordersRepository.fetchOrders(newestQuery).orders.first {
            items.append(.newOrder(newestOrder))
        }

        if let lowestSKU = try? await catalogRepository.fetchLowStockSKUs().first {
            items.append(.lowStock(lowestSKU))
        }

        items.append(.payout(payout))

        self.payout = payout
        notifications = items.map { item in
            var item = item
            if readIDs.contains(item.id) {
                item.isUnread = false
            }
            return item
        }
    }

    func markRead(_ notification: MerchantNotification) {
        readIDs.insert(notification.id)
        guard let index = notifications.firstIndex(where: { $0.id == notification.id }) else { return }
        notifications[index].isUnread = false
    }
}
