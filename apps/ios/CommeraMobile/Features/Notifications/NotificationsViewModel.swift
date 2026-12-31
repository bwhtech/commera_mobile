import CommeraCore
import Foundation
import Observation

/// Builds the Notifications sheet feed from the active store: the newest order
/// and the lowest-stock size.
@Observable
final class NotificationsViewModel {
    private(set) var notifications: [MerchantNotification] = []
    private(set) var isLoading = false
    private(set) var hasLoaded = false
    private(set) var hasFailed = false

    /// Notification IDs the merchant has opened, kept across reloads.
    private static let readIDsKey = "commera.readNotificationIDs"
    private var readIDs = Set(UserDefaults.standard.stringArray(forKey: readIDsKey) ?? [])

    var hasUnread: Bool {
        notifications.contains(where: \.isUnread)
    }

    func load(from sessionStore: AppSessionStore) async {
        isLoading = true
        defer {
            isLoading = false
            hasLoaded = true
        }

        let ordersRepository = sessionStore.makeOrdersRepository()
        let catalogRepository = sessionStore.makeCatalogRepository()

        var items: [MerchantNotification] = []

        let newestQuery = OrderListQuery(sort: .newest, pageLength: 10)
        var hasFailedSource = false
        do {
            if let newestOrder = try await ordersRepository.fetchOrders(newestQuery).orders.first(where: { $0.tabStatus != .closed }) {
                items.append(.newOrder(newestOrder))
            }
        } catch {
            hasFailedSource = true
        }
        do {
            if let lowestSKU = try await catalogRepository.fetchLowStockSKUs().first {
                items.append(.lowStock(lowestSKU))
            }
        } catch {
            hasFailedSource = true
        }
        guard !Task.isCancelled else { return }
        hasFailed = items.isEmpty && hasFailedSource

        notifications = items.map { item in
            var item = item
            if readIDs.contains(item.id) {
                item.isUnread = false
            }
            return item
        }
    }

    func markAllRead() {
        readIDs = Set(notifications.map(\.id))
        UserDefaults.standard.set(Array(readIDs), forKey: Self.readIDsKey)
        for index in notifications.indices {
            notifications[index].isUnread = false
        }
    }
}
