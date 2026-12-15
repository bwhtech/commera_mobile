import CommeraCore
import Synchronization
import Testing

@Suite("Restoring connected stores")
struct StoreAccountRestoreTests {
    private let live = StoreAccount(
        siteOrigin: "https://shop.example.com",
        storeName: "Forma Home",
        hostDisplay: "shop.example.com",
        clientID: "mobile"
    )

    @Test("Fresh installs and demo-only installs start at sign-in")
    func requiresSignIn() {
        for stores: [StoreAccount] in [[], [.formaHomeDemo, .hearthAndKilnDemo]] {
            let storage = SavedStores(stores, active: stores.first)
            let restored = storage.restoreLiveAccounts()
            #expect(restored.stores.isEmpty)
            #expect(restored.activeStore == nil)
            #expect(storage.loadAccounts().isEmpty)
            #expect(storage.loadActiveSiteOrigin() == nil)
        }
    }

    @Test("A selected demo falls back to the live account with the same display name")
    func replacesDemoSelection() {
        let storage = SavedStores([.formaHomeDemo, live, .hearthAndKilnDemo], active: .formaHomeDemo)
        let restored = storage.restoreLiveAccounts()
        #expect(restored.activeStore == live)
        #expect(storage.loadAccounts() == [live])
        #expect(storage.loadActiveSiteOrigin() == live.siteOrigin)
    }

    @Test("A selected live store stays selected across migration and relaunch")
    func keepsLiveSelection() {
        let second = StoreAccount(
            siteOrigin: "https://second.example.com",
            storeName: "Second",
            hostDisplay: "second.example.com",
            clientID: "api_token",
            authMode: .apiToken
        )
        let storage = SavedStores([live, .formaHomeDemo, second], active: second)
        for _ in 0..<2 {
            let restored = storage.restoreLiveAccounts()
            #expect(restored.stores == [live, second])
            #expect(restored.activeStore == second)
        }
    }
}

private final class SavedStores: StoreAccountStoreProtocol {
    private let accounts: Mutex<[StoreAccount]>
    private let origin: Mutex<String?>

    init(_ stores: [StoreAccount], active: StoreAccount?) {
        accounts = Mutex(stores)
        origin = Mutex(active?.siteOrigin)
    }

    func loadAccounts() -> [StoreAccount] { accounts.withLock { $0 } }
    func saveAccounts(_ stores: [StoreAccount]) { accounts.withLock { $0 = stores } }
    func loadActiveSiteOrigin() -> String? { origin.withLock { $0 } }
    func saveActiveSiteOrigin(_ siteOrigin: String?) { origin.withLock { $0 = siteOrigin } }
}
