import CommeraCore
import Foundation
import Security

/// Device-bound iOS Keychain storage for per-site Frappe credentials (OAuth 2 PKCE tokens or API Key/Secret).
/// Uses `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` so credentials never migrate across devices.
actor KeychainTokenStore: TokenStoreProtocol, SiteCredentialStoreProtocol {
    private let service = "com.commera.mobile.site.credentials"
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    func credential(for siteOrigin: String) async throws -> SiteCredential? {
        let query: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: siteOrigin,
            kSecReturnData: true,
            kSecMatchLimit: kSecMatchLimitOne
        ]

        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)

        if status == errSecItemNotFound {
            return nil
        }

        guard status == errSecSuccess, let data = item as? Data else {
            return nil
        }

        if let credential = try? decoder.decode(SiteCredential.self, from: data) {
            return credential
        }

        if let legacyTokens = try? decoder.decode(StoredOAuthTokens.self, from: data) {
            return .oauth(legacyTokens)
        }

        return nil
    }

    func save(_ credential: SiteCredential, for siteOrigin: String) async throws {
        let data = try encoder.encode(credential)

        let baseQuery: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: siteOrigin
        ]

        SecItemDelete(baseQuery as CFDictionary)

        var addQuery = baseQuery
        addQuery[kSecValueData] = data
        addQuery[kSecAttrAccessible] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly

        let status = SecItemAdd(addQuery as CFDictionary, nil)
        guard status == errSecSuccess else {
            throw OAuthExchangeError.rejected(reason: "Unable to persist Keychain credentials (\(status))")
        }
    }

    func removeCredential(for siteOrigin: String) async throws {
        let query: [CFString: Any] = [
            kSecClass: kSecClassGenericPassword,
            kSecAttrService: service,
            kSecAttrAccount: siteOrigin
        ]
        SecItemDelete(query as CFDictionary)
    }

    // MARK: - TokenStoreProtocol

    func tokens(for siteOrigin: String) async throws -> StoredOAuthTokens? {
        guard case .oauth(let tokens) = try await credential(for: siteOrigin) else {
            return nil
        }
        return tokens
    }

    func save(_ tokens: StoredOAuthTokens, for siteOrigin: String) async throws {
        try await save(.oauth(tokens), for: siteOrigin)
    }

    func removeTokens(for siteOrigin: String) async throws {
        try await removeCredential(for: siteOrigin)
    }
}
