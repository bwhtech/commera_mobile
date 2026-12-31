import Foundation

/// Orders repository backed by the live `commera.api.admin.orders` and `fulfilment` endpoints.
public struct LiveOrdersRepository: OrdersRepositoryProtocol {
    private let client: any CommeraAPIClientProtocol

    public init(client: any CommeraAPIClientProtocol) {
        self.client = client
    }

    public func fetchOrders(_ query: OrderListQuery) async throws -> OrderListPage {
        let page = try await client.request(
            .orders(
                status: query.tab,
                search: query.search,
                sort: query.sort,
                start: query.start,
                pageLength: query.pageLength
            ),
            as: OrderListPage.self
        )
        guard query.payment != .all else {
            return page
        }
        // `orders.get_orders` has no payment filter, so the payment sheet narrows the fetched page.
        let filtered = page.orders.filter { query.payment.matches(isPaid: $0.isPaid) }
        return OrderListPage(orders: filtered, total: page.total, tabCounts: page.tabCounts)
    }

    public func fetchOrder(id: String) async throws -> OrderDetail {
        try await client.request(.order(id), as: OrderDetail.self)
    }

    public func confirmOrder(id: String) async throws -> OrderDetail {
        _ = try await client.post(.confirmOrder, parameters: ["sales_order": .string(id)], as: CommeraJSONValue.self)
        return try await fetchOrder(id: id)
    }

    public func markPaid(id: String, amount: Double?, method: String) async throws -> OrderDetail {
        let resolvedAmount: Double
        if let amount {
            resolvedAmount = amount
        } else {
            let order = try await fetchOrder(id: id)
            resolvedAmount = order.amountDue
        }
        guard resolvedAmount > 0 else {
            throw amount == nil ? OrdersRepositoryError.alreadyPaid : OrdersRepositoryError.invalidAmount
        }

        let booking = "payment \(id) \(resolvedAmount) \(method)"
        _ = try await client.post(
            .recordPayment,
            parameters: [
                "sales_order": .string(id),
                "amount": .double(resolvedAmount),
                "method": .string(method),
                "request_key": await UnconfirmedBookings.shared.requestKey(for: booking)
            ],
            as: CommeraJSONValue.self
        )
        let updated = try await fetchOrder(id: id)
        await UnconfirmedBookings.shared.confirm(booking)
        return updated
    }

    public func shipOrder(
        id: String,
        carrier: String?,
        trackingNumber: String?,
        trackingURL: String?,
        items: [OrderShipmentPick]? = nil
    ) async throws -> OrderDetail {
        var order = try await fetchOrder(id: id)
        if let count = await UnconfirmedBookings.shared.endShipment(of: id), order.packages.count > count {
            throw OrdersRepositoryError.shipmentWentThrough
        }
        if order.needsConfirmation {
            order = try await confirmOrder(id: id)
        }
        guard order.canShip else {
            throw OrdersRepositoryError.nothingToShip
        }

        var fulfilParameters: [String: CommeraJSONValue] = [
            "sales_order": .string(id)
        ]
        if let items {
            let validPicks = items.filter { $0.quantity > 0 }
            guard !validPicks.isEmpty else {
                throw OrdersRepositoryError.nothingToShip
            }
            fulfilParameters["items"] = .array(
                validPicks.map { pick in
                    .object([
                        "so_detail": .string(pick.lineID),
                        "qty": .int(pick.quantity)
                    ])
                }
            )
        }

        await UnconfirmedBookings.shared.startShipment(of: id, packageCount: order.packages.count)
        let response = try await client.post(
            .fulfilItems,
            parameters: fulfilParameters,
            as: CommeraJSONValue.self
        )

        if let number = trackingNumber?.trimmingCharacters(in: .whitespacesAndNewlines), !number.isEmpty {
            guard let deliveryNote = response["delivery_note"]?.stringValue else {
                throw OrdersRepositoryError.missingDeliveryNote
            }
            var parameters: [String: CommeraJSONValue] = [
                "sales_order": .string(id),
                "delivery_note": .string(deliveryNote),
                "courier": .string(carrier?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""),
                "number": .string(number)
            ]
            if let trackingURL = trackingURL?.trimmingCharacters(in: .whitespacesAndNewlines), !trackingURL.isEmpty {
                parameters["url"] = .string(trackingURL)
            }
            _ = try await client.post(.setPackageTracking, parameters: parameters, as: CommeraJSONValue.self)
        }

        let shipped = try await fetchOrder(id: id)
        await UnconfirmedBookings.shared.endShipment(of: id)
        return shipped
    }

    public func markPackageDelivered(
        orderID: String,
        deliveryNote: String,
        collected: DeliveryCollectionOption = .notCollected,
        amount: Double? = nil
    ) async throws -> OrderDetail {
        var parameters: [String: CommeraJSONValue] = [
            "sales_order": .string(orderID),
            "delivery_note": .string(deliveryNote),
            "collected": .string(collected.rawValue)
        ]
        if collected.recordsPayment, let amount {
            guard amount > 0 else {
                throw OrdersRepositoryError.invalidAmount
            }
            parameters["amount"] = .double(amount)
        }
        let booking = "delivery \(deliveryNote) \(collected.rawValue) \(amount ?? 0)"
        parameters["request_key"] = await UnconfirmedBookings.shared.requestKey(for: booking)
        _ = try await client.post(.markPackageDelivered, parameters: parameters, as: CommeraJSONValue.self)
        let updated = try await fetchOrder(id: orderID)
        await UnconfirmedBookings.shared.confirm(booking)
        return updated
    }
}
