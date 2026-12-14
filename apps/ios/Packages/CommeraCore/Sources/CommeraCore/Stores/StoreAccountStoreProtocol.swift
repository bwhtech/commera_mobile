import Foundation

/// Persistence contract for saved Commera store metadata and active store selection.
public protocol StoreAccountStoreProtocol: Sendable {
    func loadAccounts() -> [StoreAccount]
    func saveAccounts(_ accounts: [StoreAccount])
    func loadActiveSiteOrigin() -> String?
    func saveActiveSiteOrigin(_ siteOrigin: String?)
}
