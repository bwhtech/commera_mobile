import Foundation

/// Keychain-backed per-site credential storage supporting both Frappe OAuth 2 tokens and API Key/Secret pairs.
public protocol SiteCredentialStoreProtocol: Sendable {
    func credential(for siteOrigin: String) async throws -> SiteCredential?
    func save(_ credential: SiteCredential, for siteOrigin: String) async throws
    func removeCredential(for siteOrigin: String) async throws
}
