import CommeraCore
import Foundation
import Testing

@Suite("Phase 1 Foundation Shared Contract Fixtures")
struct Phase1ContractTests {
    private let decoder = JSONDecoder()

    @Test("Decodes mobile.get_metrics.json fixture")
    func decodesMetricsFixture() throws {
        let data = try FixtureLoader.loadData(named: "mobile.get_metrics.json")
        let envelope = try decoder.decode(CommeraEnvelope<HomeMetricsPayload>.self, from: data)

        #expect(envelope.data.storeName == "Forma Home")
        #expect(envelope.data.range == .today)
        #expect(envelope.data.metrics.count == 4)
        #expect(envelope.data.metric(for: .totalSales)?.formattedValue == "$4,286.50")
        #expect(envelope.data.attention.ordersToShip == 6)
        #expect(envelope.data.topProducts.count == 3)
    }

    @Test("Decodes mobile.register_device_token.json fixture")
    func decodesDeviceTokenFixture() throws {
        let data = try FixtureLoader.loadData(named: "mobile.register_device_token.json")
        let envelope = try decoder.decode(CommeraEnvelope<DeviceTokenRegistration>.self, from: data)

        #expect(envelope.data.platform == "ios")
        #expect(envelope.data.preferences.newOrders == true)
        #expect(envelope.data.preferences.lowStock == true)
        #expect(envelope.data.preferences.payouts == true)
    }

    @Test("Parses every message in mobile.webview_bridge.json fixture")
    func parsesWebBridgeFixture() throws {
        let data = try FixtureLoader.loadData(named: "mobile.webview_bridge.json")
        let root = try #require(try JSONSerialization.jsonObject(with: data) as? [String: Any])
        let rawMessages = try #require(root["messages"] as? [[String: Any]])
        let parsed = rawMessages.compactMap(WebBridgeParser.parse(dictionary:))

        #expect(parsed == [
            .setTitle("Discounts"),
            .showToast("Discount code saved"),
            .navigateBack,
            .openScanner(callbackID: "scan_req_01")
        ])
    }
}
