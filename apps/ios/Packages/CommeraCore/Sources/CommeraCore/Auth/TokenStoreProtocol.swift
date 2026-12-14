import Foundation

/// Keychain-backed per-site token storage contract.
/// Implementations must scope entries by store origin and disable backup/transfer across devices.
public protocol TokenStoreProtocol: Sendable {
    func tokens(for siteOrigin: String) async throws -> StoredOAuthTokens?
    func save(_ tokens: StoredOAuthTokens, for siteOrigin: String) async throws
    func removeTokens(for siteOrigin: String) async throws
}
