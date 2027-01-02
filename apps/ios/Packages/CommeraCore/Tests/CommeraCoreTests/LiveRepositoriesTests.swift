@testable import CommeraCore
import Foundation
import Testing

@Suite("Live repositories against recorded admin responses")
struct LiveRepositoriesTests {
    @Test("LiveOrdersRepository decodes pages and narrows by payment filter")
    func fetchesOrders() async throws {
        let client = RecordingAPIClient(responses: ["orders.get_orders": LiveAdminJSON.getOrders])
        let repository = LiveOrdersRepository(client: client)

        let page = try await repository.fetchOrders(OrderListQuery(tab: .all, payment: .unpaid))
        #expect(page.orders.map(\.name) == ["SAL-ORD-2026-00011", "1041"])
        #expect(page.tabCounts["unpaid"] == 3)
    }

    @Test("Mark as paid posts record_payment with the outstanding balance, then refetches")
    func marksPaid() async throws {
        let client = RecordingAPIClient(responses: [
            "orders.get_order": LiveAdminJSON.getOrder,
            "fulfilment.record_payment": Data(#"{"data":{"payment_entry":"ACC-PAY-1"}}"#.utf8)
        ])
        let repository = LiveOrdersRepository(client: client)

        _ = try await repository.markPaid(id: "SAL-ORD-2026-00011", amount: nil, method: "UPI")

        let posts = await client.posts
        let payment = try #require(posts.first { $0.methodPath == "fulfilment.record_payment" })
        #expect(payment.body["sales_order"] == "SAL-ORD-2026-00011")
        #expect(payment.body["amount"]?.doubleValue == 1299.5)
        #expect(payment.body["method"] == "UPI")
    }

    @Test("Ship order fulfils every line then attaches tracking to the new package")
    func shipsOrder() async throws {
        let client = RecordingAPIClient(responses: [
            "orders.get_order": LiveAdminJSON.getOrder,
            "fulfilment.fulfil_items": Data(#"{"data":{"delivery_note":"MAT-DN-2026-00010","package_no":2}}"#.utf8),
            "fulfilment.set_package_tracking": Data(#"{"data":{"tracking":{"courier":"UPS","number":"1Z","url":""},"notified":false}}"#.utf8)
        ])
        let repository = LiveOrdersRepository(client: client)

        _ = try await repository.shipOrder(id: "SAL-ORD-2026-00011", carrier: "UPS", trackingNumber: "1Z", trackingURL: nil)

        let posts = await client.posts
        #expect(posts.map(\.methodPath) == ["fulfilment.fulfil_items", "fulfilment.set_package_tracking"])
        #expect(posts[1].body["delivery_note"] == "MAT-DN-2026-00010")
        #expect(posts[1].body["courier"] == "UPS")
        #expect(posts[1].body["number"] == "1Z")
    }

    @Test("Partial shipment sends selected so_detail lines and quantities to fulfil_items")
    func shipsPartialOrder() async throws {
        let client = RecordingAPIClient(responses: [
            "orders.get_order": LiveAdminJSON.getOrder,
            "fulfilment.fulfil_items": Data(#"{"data":{"delivery_note":"MAT-DN-2026-00011","package_no":1}}"#.utf8)
        ])
        let repository = LiveOrdersRepository(client: client)

        _ = try await repository.shipOrder(
            id: "SAL-ORD-2026-00011",
            carrier: "Blue Dart",
            trackingNumber: nil,
            trackingURL: nil,
            items: [OrderShipmentPick(lineID: "SO-ITEM-001", quantity: 1)]
        )

        let posts = await client.posts
        #expect(posts.map(\.methodPath) == ["fulfilment.fulfil_items"])
        #expect(posts[0].body["sales_order"] == "SAL-ORD-2026-00011")
        #expect(posts[0].body["items"] == .array([.object(["so_detail": "SO-ITEM-001", "qty": 1])]))
    }

    @Test("Mark package delivered posts delivery_note and optional COD collection")
    func marksPackageDelivered() async throws {
        let client = RecordingAPIClient(responses: [
            "fulfilment.mark_package_delivered": Data(#"{"data":{"delivery_note":"MAT-DN-2026-00010","status":"delivered"}}"#.utf8),
            "orders.get_order": LiveAdminJSON.getOrder
        ])
        let repository = LiveOrdersRepository(client: client)

        _ = try await repository.markPackageDelivered(
            orderID: "SAL-ORD-2026-00011",
            deliveryNote: "MAT-DN-2026-00010",
            collected: .upi,
            amount: 1299.5
        )

        let posts = await client.posts
        #expect(posts.map(\.methodPath) == ["fulfilment.mark_package_delivered"])
        #expect(posts[0].body["sales_order"] == "SAL-ORD-2026-00011")
        #expect(posts[0].body["delivery_note"] == "MAT-DN-2026-00010")
        #expect(posts[0].body["collected"] == "upi")
        #expect(posts[0].body["amount"]?.doubleValue == 1299.5)
    }

    @Test("Stock adjustments post receipts, and lower counts with the count they replace")
    func adjustsStock() async throws {
        let client = RecordingAPIClient(responses: [
            "inventory.set_stock": Data(#"{"data":{}}"#.utf8),
            "inventory.receive_stock": Data(#"{"data":{"stock_entries":["MAT-STE-1"]}}"#.utf8),
            "catalog.get_product": LiveAdminJSON.getProduct
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        let sku = FlatInventorySKU(
            itemCode: "DUTCH-OVEN-TOMATO-26",
            variantName: "SAV-0001",
            productTemplate: "ITEM-0001",
            productTitle: "Dutch Oven",
            optionLabel: "Tomato",
            sizeLabel: "26 cm",
            stock: 3,
            isPublished: true,
            currency: "INR"
        )

        let refreshed = try await repository.adjustStock(sku: sku, mode: .setExact, quantity: 10)
        #expect(refreshed.itemCode == "DUTCH-OVEN-TOMATO-26")
        let posts = await client.posts
        #expect(posts.first?.body["received_quantities"] == ["DUTCH-OVEN-TOMATO-26": 7])

        _ = try await repository.adjustStock(sku: sku, mode: .setExact, quantity: 1)
        let count: CommeraJSONValue = ["item_code": "DUTCH-OVEN-TOMATO-26", "quantity": 1, "expected_quantity": 3]
        #expect(await client.posts.last?.body["counts"] == .array([count]))
    }

    @Test("A retry after a lost reply reuses the request key, and the next booking gets a new one")
    func retriesOnce() async throws {
        let client = RecordingAPIClient(responses: [
            "inventory.receive_stock": Data(#"{"data":{"stock_entries":["MAT-STE-1"]}}"#.utf8),
            "catalog.get_product": LiveAdminJSON.getProduct
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        let sku = FlatInventorySKU(
            itemCode: "DUTCH-OVEN-TOMATO-26",
            variantName: "SAV-0001",
            productTemplate: "ITEM-0001",
            productTitle: "Dutch Oven",
            optionLabel: "Tomato",
            sizeLabel: "26 cm",
            stock: 2,
            isPublished: true,
            currency: "INR"
        )

        await client.loseNextReply()
        await #expect(throws: CommeraAPIError.offline) {
            _ = try await repository.adjustStock(sku: sku, mode: .add, quantity: 41)
        }
        _ = try await repository.adjustStock(sku: sku, mode: .add, quantity: 41)
        _ = try await repository.adjustStock(sku: sku, mode: .add, quantity: 41)

        let keys = await client.posts.map { $0.body["request_key"] }
        #expect(keys[0] != nil && keys[0] == keys[1])
        #expect(keys[1] != keys[2])

        await #expect(throws: CatalogRepositoryError.stockChanged(3)) {
            _ = try await repository.adjustStock(sku: sku, mode: .setExact, quantity: 9)
        }
    }

    @Test("A retry after a lost reply does not ship the same items twice")
    func shipsOnce() async throws {
        let order = try #require(String(bytes: LiveAdminJSON.getOrder, encoding: .utf8))
        let shipped = order.replacing(/"packages": \[/, with: #""packages": [{"id":"MAT-DN-NEW","no":9,"status":"fulfilled","lines":[]},"#)
        try #require(shipped != order)
        let client = RecordingAPIClient(responses: [
            "orders.get_order": LiveAdminJSON.getOrder,
            "fulfilment.fulfil_items": Data(#"{"data":{"delivery_note":"MAT-DN-NEW"}}"#.utf8)
        ])
        let repository = LiveOrdersRepository(client: client)
        let picks = [OrderShipmentPick(lineID: "SO-ITEM-001", quantity: 1)]

        await client.loseNextReply(order: Data(shipped.utf8))
        await #expect(throws: CommeraAPIError.offline) {
            _ = try await repository.shipOrder(id: "SHIP-ONCE", carrier: nil, trackingNumber: nil, trackingURL: nil, items: picks)
        }
        await #expect(throws: OrdersRepositoryError.shipmentWentThrough) {
            _ = try await repository.shipOrder(id: "SHIP-ONCE", carrier: nil, trackingNumber: nil, trackingURL: nil, items: picks)
        }
        #expect(await client.posts.count == 1)
    }

    @Test("Home shows no change and no unpaid count when the store cannot tell")
    func showsNoInventedFigures() throws {
        let overview = try JSONDecoder().decode(AdminOverviewResponse.self, from: Data(#"""
        {"currency":"INR","window_days":30,"needs_attention_total":7,"running_low_total":0,"stats":[{"key":"revenue","label":"Revenue","value":500,"format":"currency","delta":null},{"key":"orders","label":"Orders","value":2,"format":"number","delta":null}]}
        """#.utf8))
        let store = StoreAccount(siteOrigin: "https://a.test", storeName: "A", hostDisplay: "a.test", clientID: "c", currencyCode: "INR", locationName: "")
        let payload = LiveMetricsRepository.composePayload(store: store, range: .last30Days, overview: overview, topProducts: nil)

        #expect(payload.attention.unpaidOrders == 0)
        #expect(payload.metrics.allSatisfy { $0.deltaPercent == nil })
        #expect(payload.metric(for: .conversion)?.value == 250)
    }

    @Test("A catalogue longer than one page is asked for again in full")
    func loadsEveryProduct() async throws {
        let inventory = try #require(String(bytes: LiveAdminJSON.getInventory, encoding: .utf8)).replacing("\"total\": 4", with: "\"total\": 1500")
        let client = RecordingAPIClient(responses: [
            "inventory.get_inventory": Data(inventory.utf8),
            "catalog.get_pricing_rows": LiveAdminJSON.getPricingRows
        ])
        _ = try await LiveCatalogRepository(client: client, currency: "INR").fetchListings()

        let sizes = await client.requests.filter { $0.methodPath == "inventory.get_inventory" }
            .map { $0.queryItems.first { $0.name == "page_length" }?.value }
        #expect(sizes == ["1000", "1500"])
    }

    @Test("Publish toggles post set_variant_published")
    func publishes() async throws {
        let client = RecordingAPIClient(responses: [
            "catalog.set_variant_published": Data(#"{"data":{"name":"SAV-0002","is_published":true}}"#.utf8),
            "catalog.get_product": LiveAdminJSON.getProduct
        ])
        let repository = LiveCatalogRepository(client: client, currency: "INR")
        let listing = try #require(
            try JSONDecoder().decode(CommeraEnvelope<AdminProductResponse>.self, from: LiveAdminJSON.getProduct)
                .data.makeListings(currency: "INR").last
        )

        _ = try await repository.setPublished(listing: listing, isPublished: true)
        let posts = await client.posts
        #expect(posts.first?.body["style_attribute_variant"] == "SAV-0002")
        #expect(posts.first?.body["publish"] == 1)
    }

    @Test("Home metrics use real unpaid counts, product images and the revenue curve")
    func composesMetrics() throws {
        let overview = AdminOverviewResponse(
            currency: "INR",
            windowDays: 30,
            stats: [
                AdminOverviewStat(key: "revenue", label: "Revenue", value: 20100, format: "currency", delta: 12, note: nil),
                AdminOverviewStat(key: "orders", label: "Orders", value: 15, format: "number", delta: 5, note: nil),
                AdminOverviewStat(key: "to_fulfil", label: "To ship", value: 2, format: "number", delta: nil, note: nil)
            ],
            runningLowTotal: 2,
            needsAttentionTotal: 0
        )
        let topProducts = AdminTopProductsResponse(
            products: [AdminTopProductItem(name: "ITEM-0001", title: "Dutch Oven", image: "/files/dutch-oven.jpg", units: 4, revenue: 5600, stock: 15)],
            currency: "INR"
        )
        let decoder = JSONDecoder()
        let orderCounts = try decoder.decode(CommeraEnvelope<OrderListPage>.self, from: LiveAdminJSON.getOrders).data
        let revenue = try decoder.decode(CommeraEnvelope<AdminRevenueReport>.self, from: LiveAdminJSON.getRevenueReport).data

        let payload = LiveMetricsRepository.composePayload(
            store: .formaHomeDemo,
            range: .last30Days,
            overview: overview,
            topProducts: topProducts,
            orderCounts: orderCounts,
            revenueReport: revenue
        )

        #expect(payload.attention.unpaidOrders == 3)
        #expect(payload.attention.ordersToShip == 4)
        #expect(payload.topProducts.first?.imagePath == "/files/dutch-oven.jpg")
        #expect(Set(payload.metric(for: .totalSales)?.series ?? []).count > 1)
        #expect(payload.metric(for: .totalSales)?.label == "Revenue")
        #expect(payload.metric(for: .totalSales)?.days?.map(\.label) == ["Sep", "Oct", "Nov", "Dec"])
        #expect(payload.metric(for: .orders)?.days?.last?.formattedValue == revenue.months.last?.orders.formatted(.number))
        #expect(payload.metric(for: .conversion)?.series.count == payload.metric(for: .totalSales)?.series.count)
        #expect(payload.metrics.allSatisfy { $0.priorSeries.isEmpty })
        #expect(payload.salesToday == revenue.months.last?.revenue)
        #expect(payload.axisLabels == ["Sep", "Oct", "Nov", "Dec"])

        let fallback = LiveMetricsRepository.composePayload(store: .formaHomeDemo, range: .last30Days, overview: overview, topProducts: nil)
        #expect(fallback.attention.unpaidOrders == 0)
        #expect(fallback.attention.ordersToShip == 2)
        #expect(fallback.salesToday == nil)
    }

    @Test("Home figures for today and the last 7 days come from the daily values")
    func showsShorterRanges() throws {
        let months = (1 ... 30).map { AdminRevenueMonth(month: "\($0)", label: "Day \($0)", revenue: Double($0 * 10), orders: $0) }
        let report = AdminRevenueReport(currency: "USD", months: months, revenueTotal: 4650, revenuePrevious: 0, ordersTotal: 465, ordersPrevious: 0)
        let overview = AdminOverviewResponse(currency: "USD", windowDays: 30, stats: [
            AdminOverviewStat(key: "revenue", label: "Revenue", value: 4650, format: "currency", delta: 12, note: nil),
            AdminOverviewStat(key: "products_live", label: "Products live", value: 9, format: "number", delta: nil, note: nil)
        ], runningLowTotal: 2, needsAttentionTotal: 0)
        let month = LiveMetricsRepository.composePayload(store: .formaHomeDemo, range: .last30Days, overview: overview, topProducts: nil, revenueReport: report)

        let visitDays = (1 ... 30).map { #"{"label":"Day \#($0)","sessions":\#($0)}"# }.joined(separator: ",")
        let visits = try JSONDecoder().decode(
            AdminStorefrontReport.self,
            from: Data(#"{"stats":{"sessions":{"value":465,"previous":310}},"sessions_by_month":[\#(visitDays)]}"#.utf8)
        )
        let withVisits = LiveMetricsRepository.composePayload(
            store: .formaHomeDemo, range: .last30Days, overview: overview, topProducts: nil, revenueReport: report, visitsReport: visits
        )
        #expect(withVisits.metrics.map(\.label) == ["Revenue", "Orders", "Average order", "Visits"])
        #expect(withVisits.metrics.allSatisfy { $0.series.count == 30 && $0.days?.count == 30 })
        #expect(withVisits.metric(for: .sessions)?.deltaPercent == 50)
        #expect(withVisits.showing(.today).metric(for: .sessions)?.formattedValue == "30")
        #expect(withVisits.metric(for: .conversion)?.days?.last?.value == 10)

        let week = month.showing(.last7Days)
        #expect(week.metric(for: .totalSales)?.value == 1890)
        #expect(week.metric(for: .totalSales)?.deltaPercent == 35)
        #expect(week.metric(for: .orders)?.formattedValue == "189")
        #expect(week.metric(for: .conversion)?.value == 10)
        #expect(week.metric(for: .conversion)?.deltaPercent == 0)
        #expect(week.metrics.map(\.label) == ["Revenue", "Orders", "Average order", "Products live"])
        #expect(week.metric(for: .sessions) == month.metric(for: .sessions))
        #expect(week.axisLabels == ["Day 24", "Day 26", "Day 28", "Day 30"])

        let today = month.showing(.today)
        #expect(today.metric(for: .totalSales)?.value == 300)
        #expect(today.metric(for: .totalSales)?.series.count == 7)
        #expect(month.showing(.last30Days) == month)

        let withoutDays = LiveMetricsRepository.composePayload(store: .formaHomeDemo, range: .last30Days, overview: overview, topProducts: nil)
        #expect(withoutDays.showing(.today) == withoutDays)
    }

    @Test("TopProductMetric stays backwards compatible without image_path")
    func decodesLegacyTopProduct() throws {
        let json = Data(##"{"id":"A","title":"Mug","option_label":null,"units_sold":3,"revenue":30,"swatch_hex":"#fff"}"##.utf8)
        let product = try JSONDecoder().decode(TopProductMetric.self, from: json)
        #expect(product.imagePath == nil)
        #expect(product.unitsSold == 3)
    }

    @Test("Resolves Frappe file paths against the store origin")
    func resolvesMediaURLs() throws {
        let resolver = CommeraMediaURLResolver(baseURL: try #require(URL(string: "https://shop.example.com:8444")))
        #expect(resolver.resolve("/files/a b.jpg")?.absoluteString == "https://shop.example.com:8444/files/a%20b.jpg")
        #expect(resolver.resolve("private/files/x.png")?.absoluteString == "https://shop.example.com:8444/private/files/x.png")
        #expect(resolver.resolve("https://cdn.example.com/x.png")?.absoluteString == "https://cdn.example.com/x.png")
        #expect(resolver.resolve("  ") == nil)
        #expect(resolver.isSameOrigin(try #require(resolver.resolve("/files/x.jpg"))))
        #expect(!resolver.isSameOrigin(try #require(URL(string: "https://cdn.example.com/x.png"))))
    }
}
