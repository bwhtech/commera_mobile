import Foundation

/// Persistence contract for saved Commera store metadata and active store selection.
public protocol StoreAccountStoreProtocol: Sendable {
    func loadAccounts() -> [StoreAccount]
    func saveAccounts(_ accounts: [StoreAccount])
    func loadActiveSiteOrigin() -> String?
    func saveActiveSiteOrigin(_ siteOrigin: String?)
}

public extension StoreAccountStoreProtocol {
    /// Older versions saved sample stores alongside real accounts, sometimes with the same display name.
    func restoreLiveAccounts() -> (stores: [StoreAccount], activeStore: StoreAccount?) {
        let saved = loadAccounts()
        let stores = saved.filter { !$0.isDemo && $0.authMode != .demo }
        let origin = loadActiveSiteOrigin()
        let activeStore = stores.first { $0.siteOrigin == origin } ?? stores.first

        if stores.count != saved.count {
            saveAccounts(stores)
        }
        if origin != activeStore?.siteOrigin {
            saveActiveSiteOrigin(activeStore?.siteOrigin)
        }
        return (stores, activeStore)
    }
}
