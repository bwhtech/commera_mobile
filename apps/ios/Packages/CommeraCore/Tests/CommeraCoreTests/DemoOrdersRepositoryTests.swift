import CommeraCore
import Foundation
import Testing

@Suite("Demo orders repository")
struct DemoOrdersRepositoryTests {
    private let referenceDate: Date = {
        var components = DateComponents(year: 2026, month: 12, day: 14, hour: 20)
        components.calendar = .current
        return components.date ?? .now
    }()

    @Test("Seeds the 12 prototype orders with prototype totals and tab counts")
    func seedsPrototypeOrders() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)
        let page = try await repository.fetchOrders(OrderListQuery())

        #expect(page.orders.count == 12)
        #expect(page.total == 12)
        #expect(page.orders.first?.displayNumber == "#1048")
        #expect(page.orders.first?.customerName == "Olivia Bennett")
        #expect(page.orders.first?.grandTotal == 176)
        #expect(page.orders.first?.dayGroupLabel == "Today")
        #expect(page.orders.first?.timeLabel == "9:38 AM")
        #expect(page.orders.last?.displayNumber == "#1037")
        #expect(page.orders.last?.dayGroupLabel == "Yesterday")
        #expect(page.count(for: .toShip) == 6)
        #expect(page.count(for: .unpaid) == 2)
        #expect(page.count(for: .shipped) == 2)
        #expect(page.count(for: .closed) == 2)
    }

    @Test("Filters by tab, payment and search text")
    func filtersOrders() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)

        let unpaid = try await repository.fetchOrders(OrderListQuery(tab: .unpaid))
        #expect(unpaid.orders.map(\.customerName) == ["James Wilson", "Maya Davis"])
        #expect(unpaid.orders.allSatisfy { !$0.isPaid })

        let paidOnly = try await repository.fetchOrders(OrderListQuery(payment: .paid))
        #expect(paidOnly.orders.count == 10)

        let search = try await repository.fetchOrders(OrderListQuery(search: "colander"))
        #expect(search.orders.map(\.displayNumber) == ["#1045", "#1042", "#1039"])

        let byNumber = try await repository.fetchOrders(OrderListQuery(search: "#1040"))
        #expect(byNumber.orders.map(\.customerName) == ["Ava Johnson"])
    }

    @Test("Sorts newest, oldest and by highest total")
    func sortsOrders() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)

        let oldest = try await repository.fetchOrders(OrderListQuery(sort: .oldest))
        #expect(oldest.orders.first?.displayNumber == "#1037")

        let highest = try await repository.fetchOrders(OrderListQuery(sort: .highestTotal))
        let totals = highest.orders.map(\.grandTotal)
        #expect(totals == totals.sorted(by: >))
        #expect(highest.orders.first?.displayNumber == "#1045")
        #expect(highest.orders.first?.grandTotal == 182)
    }

    @Test("Mark as paid moves an unpaid order to To ship")
    func marksPaid() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)
        let before = try await repository.fetchOrder(id: "1045")
        #expect(before.canMarkPaid)
        #expect(!before.canShip)

        let after = try await repository.markPaid(id: "1045", amount: nil, method: "Cash")
        #expect(after.isPaid)
        #expect(after.tabStatus == .toShip)
        #expect(after.canShip)

        let page = try await repository.fetchOrders(OrderListQuery())
        #expect(page.count(for: .unpaid) == 1)
        #expect(page.count(for: .toShip) == 7)

        await #expect(throws: OrdersRepositoryError.alreadyPaid) {
            _ = try await repository.markPaid(id: "1045", amount: nil, method: "Cash")
        }
    }

    @Test("Ship order records carrier and tracking and moves the order to Shipped")
    func shipsOrder() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)
        let shipped = try await repository.shipOrder(id: "#1048", carrier: "FedEx", trackingNumber: "7712 3456", trackingURL: nil)

        #expect(shipped.tabStatus == .shipped)
        #expect(shipped.fulfilmentLabel == "Shipped")
        #expect(shipped.carrier == "FedEx")
        #expect(shipped.trackingNumber == "7712 3456")
        #expect(!shipped.canShip)

        let list = try await repository.fetchOrders(OrderListQuery(tab: .shipped))
        #expect(list.orders.first?.displayNumber == "#1048")
        #expect(list.orders.first?.trackingNumber == "7712 3456")

        await #expect(throws: OrdersRepositoryError.nothingToShip) {
            _ = try await repository.shipOrder(id: "1045", carrier: nil, trackingNumber: nil, trackingURL: nil)
        }
    }

    @Test("Order detail carries prototype line items and address")
    func orderDetailLines() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)
        let order = try await repository.fetchOrder(id: "1048")

        #expect(order.items.count == 2)
        #expect(order.items[0].title == "Dutch Oven")
        #expect(order.items[0].variantLabel == "Tomato · 22 cm")
        #expect(order.items[1].title == "Enamel Cup")
        #expect(order.items[1].quantity == 2)
        #expect(order.items[1].amount == 48)
        #expect(order.shippingAddressLines.first == "Olivia Bennett")
        #expect(order.shippingAddressLines[1] == "132 NW Everett St, Apt 2B")
        #expect(order.placedDateLabel == "Today, 9:38 AM")
    }

    @Test("Partial shipment creates Package 1, marks Partly shipped, and leaves remaining items to ship")
    func shipsOrderInMultiplePackages() async throws {
        let repository = DemoOrdersRepository(referenceDate: referenceDate)
        let before = try await repository.fetchOrder(id: "1048")
        let firstLine = try #require(before.items.first)

        let partial = try await repository.shipOrder(
            id: "1048",
            carrier: "UPS",
            trackingNumber: "PKG-1",
            trackingURL: nil,
            items: [OrderShipmentPick(lineID: firstLine.id, quantity: 1)]
        )

        #expect(partial.canShip)
        #expect(partial.tabStatus == .toShip)
        #expect(partial.fulfilmentStateKey == "partly_fulfilled")
        #expect(partial.fulfilmentLabel == "Partly shipped")
        #expect(partial.packages.count == 1)
        #expect(partial.packages[0].lines.count == 1)
        #expect(partial.packages[0].lines[0].soDetail == firstLine.id)
        #expect(partial.packages[0].lines[0].quantity == 1)

        let completed = try await repository.shipOrder(
            id: "1048",
            carrier: "FedEx",
            trackingNumber: "PKG-2",
            trackingURL: nil
        )
        #expect(!completed.canShip)
        #expect(completed.tabStatus == .shipped)
        #expect(completed.packages.count == 2)
        #expect(completed.packages[1].packageNumber == 2)

        let pkg1Delivered = try await repository.markPackageDelivered(
            orderID: "1048",
            deliveryNote: completed.packages[0].deliveryNote
        )
        #expect(pkg1Delivered.packages[0].status == "delivered")
        #expect(pkg1Delivered.tabStatus == .shipped)

        let allDelivered = try await repository.markPackageDelivered(
            orderID: "1048",
            deliveryNote: completed.packages[1].deliveryNote
        )
        #expect(allDelivered.packages[1].status == "delivered")
        #expect(allDelivered.tabStatus == .closed)
        #expect(allDelivered.fulfilmentLabel == "Delivered")
    }
}
