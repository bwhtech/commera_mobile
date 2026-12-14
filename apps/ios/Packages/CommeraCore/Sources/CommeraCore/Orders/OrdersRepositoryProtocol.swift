import Foundation

/// Orders data source shared by the live Commera backend and the offline demo store.
/// Every mutation returns the refreshed `OrderDetail` so screens can update in place.
public protocol OrdersRepositoryProtocol: Sendable {
    func fetchOrders(_ query: OrderListQuery) async throws -> OrderListPage
    func fetchOrder(id: String) async throws -> OrderDetail
    /// Confirms a draft (`confirmation_pending`) order.
    func confirmOrder(id: String) async throws -> OrderDetail
    /// Records money received; `amount` defaults to the outstanding balance.
    func markPaid(id: String, amount: Double?, method: String) async throws -> OrderDetail
    /// Ships selected unshipped lines (or all remaining lines when `items` is `nil`) in a new
    /// package, then attaches tracking when a number is given.
    func shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingURL: String?,
        items: [OrderShipmentPick]?
    ) async throws -> OrderDetail

    /// Marks a shipped package as delivered, optionally recording COD collection on delivery.
    func markPackageDelivered(
        orderID: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption,
        amount: Double?
    ) async throws -> OrderDetail
}

public extension OrdersRepositoryProtocol {
    func shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingURL: String?
    ) async throws -> OrderDetail {
        try await shipOrder(
            id: id,
            carrier: carrier,
            trackingNumber: trackingNumber,
            trackingURL: trackingURL,
            items: nil
        )
    }

    func markPackageDelivered(
        orderID: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption = .notCollected,
        amount: Double? = nil
    ) async throws -> OrderDetail {
        try await markPackageDelivered(
            orderID: orderID,
            deliveryNote: deliveryNote,
            collected: collected,
            amount: amount
        )
    }
}
