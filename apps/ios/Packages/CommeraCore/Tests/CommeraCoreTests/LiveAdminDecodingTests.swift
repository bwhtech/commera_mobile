@testable import CommeraCore
import Foundation
import Testing

@Suite("Live Commera admin JSON decoding")
struct LiveAdminDecodingTests {
    private let decoder = JSONDecoder()

    @Test("Decodes orders.get_orders rows, tab counts and integer names")
    func decodesOrderList() throws {
        let page = try decoder.decode(CommeraEnvelope<OrderListPage>.self, from: LiveAdminJSON.getOrders).data

        #expect(page.orders.count == 3)
        #expect(page.total == 9)
        #expect(page.count(for: .unpaid) == 3)
        #expect(page.count(for: .toShip) == 4)
        #expect(page.count(for: .all) == 9)

        let first = try #require(page.orders.first)
        #expect(first.name == "SAL-ORD-2026-00012")
        #expect(first.displayNumber == "#12")
        #expect(first.customerName == "Aisha Khan")
        #expect(first.grandTotal == 2499)
        #expect(first.currency == "INR")
        #expect(first.itemCount == 2)
        #expect(first.isPaid)
        #expect(first.tabStatus == .toShip)
        #expect(first.fulfilmentLabel == "To ship")
        #expect(first.placedDate != nil)

        let unpaid = page.orders[1]
        #expect(!unpaid.isPaid)
        #expect(unpaid.paymentLabel == "Unpaid")
        #expect(unpaid.tabStatus == .unpaid)

        let cod = page.orders[2]
        #expect(cod.name == "1041")
        #expect(cod.displayNumber == "#1041")
        #expect(cod.tabStatus == .closed)
        #expect(!cod.isPaid)
        #expect(cod.paymentLabel == "COD")
        #expect(cod.deliveryNotes == ["MAT-DN-2026-00004"])
    }

    @Test("Decodes an empty orders.get_orders page")
    func decodesEmptyOrderList() throws {
        let json = Data(#"{"data":{"orders":[],"total":0,"tab_counts":{"to_ship":0,"unpaid":0,"shipped":0,"closed":0}}}"#.utf8)
        let page = try decoder.decode(CommeraEnvelope<OrderListPage>.self, from: json).data
        #expect(page.orders.isEmpty)
        #expect(page.count(for: .unpaid) == 0)
    }

    @Test("An order owes its rounded total")
    func owesRoundedTotal() throws {
        func due(_ totals: String) throws -> Double {
            try decoder.decode(OrderDetail.self, from: Data(#"{"name":"SO-1","paid_amount":500,\#(totals)}"#.utf8)).amountDue
        }
        #expect(try due(#""grand_total":1500.4,"payable_total":1500"#) == 1000)
        #expect(try abs(due(#""grand_total":1500.4"#) - 1000.4) < 0.001)
    }

    @Test("Finished orders are never filed as still to ship", arguments: ["partially_returned", "gift_card_sent", "gift_card_disabled", "Closed"])
    func finishedOrdersAreClosed(stateKey: String) {
        #expect(OrderTabFilter.resolve(stateKey: stateKey, paymentKey: "paid") == .closed)
    }

    @Test("Pickup orders keep the store's own wording")
    func pickupWording() {
        #expect(AdminStateLabel(key: "to_fulfil", label: "To prepare").fulfilmentLabel == "To prepare")
        #expect(AdminStateLabel(key: "to_fulfil", label: "To fulfil").fulfilmentLabel == "To ship")
    }

    @Test("Decodes orders.get_order detail with address lines, items and package tracking")
    func decodesOrderDetail() throws {
        let order = try decoder.decode(CommeraEnvelope<OrderDetail>.self, from: LiveAdminJSON.getOrder).data

        #expect(order.name == "SAL-ORD-2026-00011")
        #expect(order.displayNumber == "#11")
        #expect(order.email == "rohan@example.com")
        #expect(order.phone == "+91 98200 00000")
        #expect(order.grandTotal == 1299.5)
        #expect(order.amountDue == 1299.5)
        #expect(!order.isPaid)
        #expect(!order.isCOD)
        #expect(order.canMarkPaid)
        #expect(order.canShip)
        #expect(order.tabStatus == .unpaid)
        #expect(order.shippingAddressLines == ["Rohan Mehta", "12 Carter Road", "Bandra West", "Mumbai, Maharashtra 400050", "India"])

        let calendar = Calendar.current
        let placed = try #require(order.placedDate)
        #expect(calendar.component(.hour, from: placed) == 18)
        #expect(calendar.component(.minute, from: placed) == 42)

        #expect(order.items.count == 2)
        #expect(order.items[0].variantLabel == "Tomato · 26 cm")
        #expect(order.items[0].imagePath == "/files/dutch-oven-tomato.jpg")
        #expect(order.items[1].title == "Enamel Cup")
        #expect(order.items[1].variantLabel == nil)
        #expect(order.items[1].quantity == 2)
        #expect(order.itemCount == 3)

        let package = try #require(order.packages.first)
        #expect(package.deliveryNote == "MAT-DN-2026-00009")
        #expect(package.courier == "Delhivery")
        #expect(package.trackingNumber == "DLV123456")
        #expect(package.trackingURL == "https://track.example.com/DLV123456")
        #expect(order.carrier == "Delhivery")
    }

    @Test("Decodes catalog.get_pricing_rows with null rates")
    func decodesPricingRows() throws {
        let response = try decoder.decode(CommeraEnvelope<AdminPricingRowsResponse>.self, from: LiveAdminJSON.getPricingRows).data
        #expect(response.rows.count == 3)
        #expect(response.currency == "INR")
        #expect(response.rows[0].saleRate == 1299)
        #expect(response.rows[1].saleRate == nil)
        #expect(response.rows[2].defaultRate == nil)
    }

    @Test("Decodes inventory.get_inventory with boolean is_published and live availability labels")
    func decodesInventory() throws {
        let response = try decoder.decode(CommeraEnvelope<AdminInventoryResponse>.self, from: LiveAdminJSON.getInventory).data
        #expect(response.rows.count == 4)
        #expect(response.lowStockThreshold == 5)
        #expect(response.rows[0].productTemplate == "ITEM-0001")
        #expect(response.rows[0].productTitle == "Dutch Oven")
        #expect(response.rows[0].isPublished)
        #expect(response.rows[1].availability == .low)
        #expect(response.rows[2].availability == .out)
        #expect(response.rows[3].availability == .inStock)
        #expect(!response.rows[3].isPublished)
    }

    @Test("Decodes catalog.get_product into flat listings with per-size prices and blockers")
    func decodesProduct() throws {
        let product = try decoder.decode(CommeraEnvelope<AdminProductResponse>.self, from: LiveAdminJSON.getProduct).data
        #expect(product.restockLevel == 4)

        let listings = product.makeListings(currency: "INR")
        #expect(listings.map(\.id) == ["SAV-0001", "SAV-0002"])

        let tomato = listings[0]
        #expect(tomato.productTemplate == "ITEM-0001")
        #expect(tomato.optionLabel == "Tomato")
        #expect(tomato.imagePath == "/files/tomato.jpg")
        #expect(tomato.siblingVariantIDs == ["SAV-0001", "SAV-0002"])
        #expect(tomato.sizes.map(\.sizeLabel) == ["22 cm", "26 cm"])
        #expect(tomato.sizes[1].saleRate == 1499)
        #expect(tomato.sizes[1].lowStockLevel == 4)
        #expect(tomato.totalStock == 15)
        #expect(tomato.lowStockSummary == "3 left in 26 cm")

        let onyx = listings[1]
        #expect(!onyx.isPublished)
        #expect(onyx.imagePath == "/files/dutch-oven.jpg")
        #expect(onyx.publishBlockers == ["Add a photo", "Set a price"])
        #expect(onyx.lowStockSummary == "Draft")
    }

    @Test("Joins inventory and pricing rows into ordered sibling listings")
    func composesLiveListings() throws {
        let inventory = try decoder.decode(CommeraEnvelope<AdminInventoryResponse>.self, from: LiveAdminJSON.getInventory).data
        let pricing = try decoder.decode(CommeraEnvelope<AdminPricingRowsResponse>.self, from: LiveAdminJSON.getPricingRows).data

        let listings = LiveCatalogRepository.composeListings(inventory: inventory.rows, pricing: pricing.rows, currency: "INR")

        #expect(listings.map(\.id) == ["SAV-0001", "SAV-0002", "SAV-0003"])
        #expect(listings[0].siblingVariantIDs == ["SAV-0001", "SAV-0002"])
        #expect(listings[0].defaultRate == 1399)
        #expect(listings[0].imagePath == "/files/tomato.jpg")
        #expect(listings[1].isOnSale)
        #expect(listings[1].price == 1299)
        #expect(listings[1].lowStockSummary == "Sold out")
        #expect(listings[2].optionLabel == nil)
        #expect(listings[2].sizes.first?.sizeLabel == nil)
        #expect(listings[2].sizes.first?.lowStockLevel == 8)
        #expect(!listings[2].isPublished)
    }

    @Test("Decodes analytics.get_revenue_report and builds a non-flat Home chart curve")
    func decodesRevenueReport() throws {
        let report = try decoder.decode(CommeraEnvelope<AdminRevenueReport>.self, from: LiveAdminJSON.getRevenueReport).data
        #expect(report.months.count == 4)
        #expect(report.hasRevenue)
        #expect(report.revenuePrevious == 10050)

        let curve = try #require(LiveMetricsRepository.makeRevenueCurve(report))
        #expect(curve.sales.count == 4)
        #expect(Set(curve.sales).count > 1)
        #expect(curve.sales.max() ?? 0 <= 98)
        #expect(curve.axisLabels == ["Sep", "Oct", "Nov", "Dec"])
    }

    @Test("A pickup order says where it is collected, and every discount is listed")
    func decodesPickupAndDiscounts() throws {
        let order = try JSONDecoder().decode(OrderDetail.self, from: Data(#"""
        {"name":"SO-1","is_store_pickup":true,"payment_state":{"key":"cod","label":"Cash on delivery"},
         "pickup_store":{"title":"Bandra shop","lines":["12 Hill Road","Mumbai"]},"shipping_address":"Home",
         "order_discounts":[{"label":"SAVE10","amount":150},{"label":null,"amount":20}],"shipping_discounts":[{"label":"FREESHIP","amount":50}]}
        """#.utf8))
        #expect(order.wording == .pickup)
        #expect(order.paymentLabel == "Pay at pickup")
        #expect(order.shippingAddressLines == ["Bandra shop", "12 Hill Road", "Mumbai"])
        #expect(order.discounts == [
            OrderDiscount(title: "Discount · SAVE10", amount: 150),
            OrderDiscount(title: "Discount", amount: 20),
            OrderDiscount(title: "Shipping discount · FREESHIP", amount: 50)
        ])
    }
}
