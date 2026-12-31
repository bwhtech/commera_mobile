import Foundation
import Testing
@testable import CommeraCore

@Suite("Saved responses")
struct SavedResponsesTests {
    private let saved = SavedResponses(directory: .temporaryDirectory.appending(path: UUID().uuidString))
    private let url = URL(string: "https://shop.example.com/api/orders?start=0")!

    @Test("Forgets only the store that signed out")
    func removesOneStore() {
        saved.open(for: "https://shop.example.com")
        saved.save(Data("a".utf8), for: url)
        saved.removeAll(for: "https://other.example.com")
        #expect(saved.data(for: url) == Data("a".utf8))
        saved.removeAll(for: "https://shop.example.com")
        #expect(saved.data(for: url) == nil)
    }

    @Test("Doesn't keep a reply that lands after sign-out")
    func lateReply() {
        saved.open(for: "https://shop.example.com")
        saved.removeAll(for: "https://shop.example.com")
        saved.save(Data("late".utf8), for: url)
        #expect(saved.data(for: url) == nil)
    }

    @Test("Saved-only client reads the kept reply and never says offline when there is none")
    func savedOnlyClient() async throws {
        let configuration = CommeraClientConfiguration(baseURL: URL(string: "https://shop.example.com")!)
        let client = CommeraAPIClient(configuration: configuration, saved: saved, savedOnly: true)
        await #expect(throws: CommeraAPIError.unexpectedStatusCode(504)) {
            try await client.request(.getHome, as: AdminHomeResponse.self)
        }
        saved.open(for: configuration.siteOrigin)
        let address = try #require(CommeraEndpoint.orders(pageLength: 1).url(relativeTo: configuration.baseURL))
        saved.save(Data(#"{"data":{"orders":[],"total":7}}"#.utf8), for: address)
        #expect(try await client.request(.orders(pageLength: 1), as: OrderListPage.self).total == 7)
    }

    @Test("Unreachable store throws offline")
    func offline() async {
        let client = CommeraAPIClient(configuration: CommeraClientConfiguration(baseURL: URL(string: "http://127.0.0.1:9")!), saved: saved)
        await #expect(throws: CommeraAPIError.offline) {
            try await client.request(.getHome, as: AdminHomeResponse.self)
        }
    }

    @Test("Resizes only public store photos")
    func resizes() throws {
        let resolver = CommeraMediaURLResolver(baseURL: URL(string: "https://shop.example.com")!)
        let photo = try #require(resolver.resolve("/files/red shirt.jpg"))
        let small = try #require(resolver.resizedURL(photo, width: 200))
        #expect(small.absoluteString.contains("get_resized_image?path=/files/red%20shirt.jpg&width=320"))
        for path in ["/private/files/a.jpg", "/files/a.gif", "https://cdn.example.com/files/a.jpg"] {
            let other = try #require(resolver.resolve(path))
            #expect(resolver.resizedURL(other, width: 200) == nil)
        }
    }
}
