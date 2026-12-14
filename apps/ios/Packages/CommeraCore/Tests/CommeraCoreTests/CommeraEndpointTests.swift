import CommeraCore
import Foundation
import Testing

@Suite("Commera Endpoint & Origin Scoping")
struct CommeraEndpointTests {
    @Test("Builds Commera v2 Admin API URL with query items")
    func buildsEndpointURL() throws {
        let baseURL = try #require(URL(string: "https://shop.example.com"))
        let endpoint = CommeraEndpoint(
            methodPath: "orders.get_orders",
            queryItems: [URLQueryItem(name: "status", value: "to_fulfil")]
        )

        let builtURL = try #require(endpoint.url(relativeTo: baseURL))
        #expect(builtURL.absoluteString == "https://shop.example.com/api/v2/method/commera.api.admin.orders.get_orders?status=to_fulfil")
    }

    @Test("Matches only identical scheme, host, and port for Bearer token scoping")
    func matchesSiteOriginStrictly() throws {
        let storeURL = try #require(URL(string: "https://hearth.commera.store"))
        let config = CommeraClientConfiguration(baseURL: storeURL)

        let sameOriginURL = try #require(URL(string: "https://hearth.commera.store/api/v2/method/commera.api.admin.home.get_home"))
        let differentHostURL = try #require(URL(string: "https://other.commera.store/api/v2/method/commera.api.admin.home.get_home"))
        let differentPortURL = try #require(URL(string: "https://hearth.commera.store:8443/api/v2/method/commera.api.admin.home.get_home"))

        #expect(config.matchesOrigin(of: sameOriginURL) == true)
        #expect(config.matchesOrigin(of: differentHostURL) == false)
        #expect(config.matchesOrigin(of: differentPortURL) == false)
    }
}
