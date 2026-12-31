import CommeraCore
import Foundation
import Testing

@Suite("Commera API client JSON POST", .serialized)
struct CommeraAPIClientPostTests {
    @Test("Sends JSON body, Content-Type and same-origin Authorization, and decodes the envelope")
    func postsJSONBody() async throws {
        StubURLProtocol.reset(responses: [
            .init(statusCode: 200, body: Data(#"{"data":{"payment_entry":"ACC-PAY-2026-00001"}}"#.utf8))
        ])
        let tokenStore = InMemoryTokenStore()
        try await tokenStore.save(
            StoredOAuthTokens(accessToken: "abc123", refreshToken: nil, issuedAt: .now, expiresAt: .now.addingTimeInterval(3600)),
            for: "https://shop.example.com"
        )
        let client = CommeraAPIClient(
            configuration: CommeraClientConfiguration(baseURL: try #require(URL(string: "https://shop.example.com"))),
            session: StubURLProtocol.makeSession(),
            tokenStore: tokenStore
        )

        let response = try await client.post(
            .recordPayment,
            parameters: ["sales_order": "SAL-ORD-2026-00011", "amount": 1299.5, "method": "Cash"],
            as: CommeraJSONValue.self
        )

        #expect(response["payment_entry"]?.stringValue == "ACC-PAY-2026-00001")

        let request = try #require(StubURLProtocol.capturedRequests.first)
        #expect(request.method == "POST")
        #expect(request.url?.absoluteString == "https://shop.example.com/api/v2/method/commera.api.admin.fulfilment.record_payment")
        #expect(request.headers["Content-Type"] == "application/json")
        #expect(request.headers["Authorization"] == "Bearer abc123")

        let body = try JSONDecoder().decode([String: CommeraJSONValue].self, from: try #require(request.body))
        #expect(body["sales_order"] == "SAL-ORD-2026-00011")
        #expect(body["amount"]?.doubleValue == 1299.5)
        #expect(body["method"] == "Cash")
    }

    @Test("Surfaces Frappe error envelopes from POST endpoints")
    func surfacesServerErrors() async throws {
        StubURLProtocol.reset(responses: [
            .init(statusCode: 417, body: Data(#"{"errors":[{"type":"ValidationError","message":"This order is already paid in full."}]}"#.utf8))
        ])
        let client = CommeraAPIClient(
            configuration: CommeraClientConfiguration(baseURL: try #require(URL(string: "https://shop.example.com"))),
            session: StubURLProtocol.makeSession()
        )

        await #expect(throws: CommeraAPIError.serverErrors(
            statusCode: 417,
            errors: [CommeraErrorItem(type: "ValidationError", message: "This order is already paid in full.")]
        )) {
            _ = try await client.post(.recordPayment, parameters: ["sales_order": "X", "amount": 1], as: CommeraJSONValue.self)
        }
    }

    @Test("Builds typed admin endpoint URLs")
    func buildsAdminEndpoints() throws {
        let baseURL = try #require(URL(string: "https://shop.example.com"))

        let orders = try #require(CommeraEndpoint.orders(status: .unpaid, search: "Rohan", sort: .highestTotal, pageLength: 1).url(relativeTo: baseURL))
        let components = try #require(URLComponents(url: orders, resolvingAgainstBaseURL: false))
        let query = Dictionary(uniqueKeysWithValues: (components.queryItems ?? []).map { ($0.name, $0.value ?? "") })
        #expect(components.path == "/api/v2/method/commera.api.admin.orders.get_orders")
        #expect(query["status"] == "unpaid")
        #expect(query["search"] == "Rohan")
        #expect(query["sort_by"] == "total")
        #expect(query["sort_order"] == "desc")
        #expect(query["page_length"] == "1")

        let all = try #require(CommeraEndpoint.orders().url(relativeTo: baseURL))
        #expect(!all.absoluteString.contains("status="))

        #expect(CommeraEndpoint.setVariantPublished.httpMethod == "POST")
        #expect(CommeraEndpoint.order("SO-1").queryItems.first?.value == "SO-1")
        #expect(CommeraEndpoint.inventory().queryItems.contains { $0.name == "sort" && $0.value == "0" })
    }

    @Test("Forgets saved replies when the store revokes access")
    func revokedAccess() async throws {
        StubURLProtocol.reset(responses: [
            .init(statusCode: 403, body: Data()),
            .init(statusCode: 401, body: Data())
        ])
        let configuration = CommeraClientConfiguration(baseURL: try #require(URL(string: "https://shop.example.com")))
        let saved = SavedResponses(directory: .temporaryDirectory.appending(path: UUID().uuidString))
        let client = CommeraAPIClient(configuration: configuration, session: StubURLProtocol.makeSession(), saved: saved)
        let orders = try #require(CommeraEndpoint.orders(pageLength: 1).url(relativeTo: configuration.baseURL))
        let home = try #require(CommeraEndpoint.getHome.url(relativeTo: configuration.baseURL))
        saved.save(Data("orders".utf8), for: orders)
        saved.save(Data("home".utf8), for: home)

        _ = try? await client.request(.orders(pageLength: 1), as: OrderListPage.self)
        #expect(saved.data(for: orders) == nil)
        #expect(saved.data(for: home) != nil)

        _ = try? await client.request(.orders(pageLength: 1), as: OrderListPage.self)
        #expect(saved.data(for: home) == nil)
    }
}
