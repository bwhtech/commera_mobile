import CommeraCore
import Foundation

actor InMemoryTokenStore: TokenStoreProtocol {
    private var storage: [String: StoredOAuthTokens] = [:]

    func tokens(for siteOrigin: String) async throws -> StoredOAuthTokens? {
        storage[siteOrigin]
    }

    func save(_ tokens: StoredOAuthTokens, for siteOrigin: String) async throws {
        storage[siteOrigin] = tokens
    }

    func removeTokens(for siteOrigin: String) async throws {
        storage.removeValue(forKey: siteOrigin)
    }
}
