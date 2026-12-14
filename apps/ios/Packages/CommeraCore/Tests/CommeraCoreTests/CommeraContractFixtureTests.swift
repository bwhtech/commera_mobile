import CommeraCore
import Foundation
import Testing

@Suite("Commera v2 Shared Contract Fixtures")
struct CommeraContractFixtureTests {
    private let decoder = JSONDecoder()

    @Test("Decodes home.get_home.json fixture")
    func decodesHomeFixture() throws {
        let data = try FixtureLoader.loadData(named: "home.get_home.json")
        let envelope = try decoder.decode(CommeraEnvelope<StoreHomeSummary>.self, from: data)

        #expect(envelope.data.storeName == "Hearth & Kiln")
        #expect(envelope.data.published == true)
        #expect(envelope.data.tasks.count == 3)
        #expect(envelope.data.tasks.first?.id == "orders_to_ship")
    }

    @Test("Decodes orders.get_orders.json fixture")
    func decodesOrdersFixture() throws {
        let data = try FixtureLoader.loadData(named: "orders.get_orders.json")
        let envelope = try decoder.decode(CommeraEnvelope<[OrderSummary]>.self, from: data)

        #expect(envelope.data.count == 3)
        #expect(envelope.data[0].paymentState == .paid)
        #expect(envelope.data[0].fulfilmentStage == .toFulfil)
        #expect(envelope.data[1].paymentState == .cod)
        #expect(envelope.data[1].fulfilmentStage == .awaitingPayment)
    }

    @Test("Decodes catalog.get_pricing_rows.json fixture")
    func decodesPricingRowsFixture() throws {
        let data = try FixtureLoader.loadData(named: "catalog.get_pricing_rows.json")
        let envelope = try decoder.decode(CommeraEnvelope<[PricingListingRow]>.self, from: data)

        #expect(envelope.data.count == 3)
        #expect(envelope.data[0].isOnSale == true)
        #expect(envelope.data[1].isOnSale == false)
        #expect(envelope.data[2].subtitle == "Standard")
    }

    @Test("Decodes inventory.get_inventory.json fixture")
    func decodesInventoryFixture() throws {
        let data = try FixtureLoader.loadData(named: "inventory.get_inventory.json")
        let envelope = try decoder.decode(CommeraEnvelope<[InventorySKURow]>.self, from: data)

        #expect(envelope.data.count == 3)
        #expect(envelope.data[0].availability == .out)
        #expect(envelope.data[0].stock == 0)
        #expect(envelope.data[1].availability == .low)
        #expect(envelope.data[2].availability == .inStock)
        #expect(envelope.data[2].isPublished == true)
    }

    @Test("Decodes error.envelope.json fixture")
    func decodesErrorEnvelopeFixture() throws {
        let data = try FixtureLoader.loadData(named: "error.envelope.json")
        let envelope = try decoder.decode(CommeraErrorEnvelope.self, from: data)

        #expect(envelope.errors.count == 1)
        #expect(envelope.errors.first?.type == "PermissionError")
    }

    @Test("Decodes oauth2.get_token.json fixture")
    func decodesOAuthTokenFixture() throws {
        let data = try FixtureLoader.loadData(named: "oauth2.get_token.json")
        let tokenResponse = try decoder.decode(OAuthTokenResponse.self, from: data)

        #expect(tokenResponse.tokenType == "Bearer")
        #expect(tokenResponse.expiresIn == 3600)
        #expect(tokenResponse.refreshToken == "commera_refresh_token_fixture_v1")
    }
}
