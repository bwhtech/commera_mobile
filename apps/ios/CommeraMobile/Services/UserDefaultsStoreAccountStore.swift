import CommeraCore
import Foundation

/// Stores non-sensitive saved store metadata and the active store origin.
/// Sensitive credentials are never placed in UserDefaults; they live in `KeychainTokenStore`.
struct UserDefaultsStoreAccountStore: StoreAccountStoreProtocol {
    private let accountsKey = "commera.savedStores.v1"
    private let activeOriginKey = "commera.activeSiteOrigin.v1"

    func loadAccounts() -> [StoreAccount] {
        guard let data = UserDefaults.standard.data(forKey: accountsKey),
              let accounts = try? JSONDecoder().decode([StoreAccount].self, from: data) else {
            return []
        }
        return accounts
    }

    func saveAccounts(_ accounts: [StoreAccount]) {
        if let data = try? JSONEncoder().encode(accounts) {
            UserDefaults.standard.set(data, forKey: accountsKey)
        }
    }

    func loadActiveSiteOrigin() -> String? {
        UserDefaults.standard.string(forKey: activeOriginKey)
    }

    func saveActiveSiteOrigin(_ siteOrigin: String?) {
        if let siteOrigin {
            UserDefaults.standard.set(siteOrigin, forKey: activeOriginKey)
        } else {
            UserDefaults.standard.removeObject(forKey: activeOriginKey)
        }
    }
}
