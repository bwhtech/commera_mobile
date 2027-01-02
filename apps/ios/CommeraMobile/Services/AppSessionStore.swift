import AuthenticationServices
import CommeraCore
import Foundation
import Network
import UIKit
import WebKit
import WidgetKit

/// Root application session coordinating saved Commera stores, Frappe site discovery,
/// OAuth 2 + PKCE sign-in, live Home metrics, and store switching.
@Observable
final class AppSessionStore {
    var stores: [StoreAccount]
    var activeStore: StoreAccount? {
        didSet {
            if oldValue?.id != activeStore?.id || oldValue?.lastSignedInAt != activeStore?.lastSignedInAt {
                dashboardDataStore = .nonPersistent()
            }
        }
    }

    // Reuse the dashboard's JS and styles in memory only for the current sign-in.
    @ObservationIgnored private(set) lazy var dashboardDataStore = WKWebsiteDataStore.nonPersistent()

    var selectedMetricKind: MetricKind = .totalSales
    var homeMetrics: HomeMetricsPayload? {
        didSet {
            SalesSnapshot.save(homeMetrics.flatMap(SalesSnapshot.init))
            WidgetCenter.shared.reloadAllTimelines()
        }
    }
    var isLoadingMetrics = false
    var isDiscoveringSite = false
    var isSigningIn = false
    var errorMessage: String?
    var metricsErrorMessage: String?
    private(set) var isStoreUnreachable = false
    /// Bumped when the connection returns, so open pages reload.
    private(set) var reconnects = 0

    @ObservationIgnored private var wasOffline = false
    private let pathMonitor = NWPathMonitor()
    private let saved = SavedResponses()

    /// Keychain storage for every store's OAuth tokens or API Key/Secret, keyed by site origin.
    let credentialStore: KeychainTokenStore

    private let accountStore: any StoreAccountStoreProtocol
    private let oauthClient: FrappeOAuthClient
    private let discoveryClient: FrappeSiteDiscoveryClient

    init(
        accountStore: any StoreAccountStoreProtocol = UserDefaultsStoreAccountStore(),
        credentialStore: KeychainTokenStore = KeychainTokenStore(),
        discoveryClient: FrappeSiteDiscoveryClient = FrappeSiteDiscoveryClient()
    ) {
        self.accountStore = accountStore
        self.credentialStore = credentialStore
        self.oauthClient = FrappeOAuthClient(tokenStore: credentialStore)
        self.discoveryClient = discoveryClient

        let restored = accountStore.restoreLiveAccounts()
        stores = restored.stores
        activeStore = restored.activeStore

        pathMonitor.pathUpdateHandler = { [weak self] path in
            let isOnline = path.status == .satisfied
            Task { @MainActor in self?.connectionDidChange(isOnline: isOnline) }
        }
        pathMonitor.start(queue: .main)

        #if DEBUG
        if ProcessInfo.processInfo.arguments.contains("-demoStore") {
            stores = [demoStore.account]
            activeStore = demoStore.account
        }
        #endif
    }

    deinit {
        pathMonitor.cancel()
    }

    @ObservationIgnored private lazy var demoStore = DemoStore()

    private var activeDemoStore: DemoStore? {
        activeStore?.isDemo == true ? demoStore : nil
    }

    private func connectionDidChange(isOnline: Bool) {
        if isOnline, wasOffline { reconnects += 1 }
        wasOffline = !isOnline
    }

    /// Reloads open pages when the app comes back after the store couldn't be reached.
    func retryIfUnreachable() {
        if isStoreUnreachable { reconnects += 1 }
    }

    @ObservationIgnored private lazy var onReachable: @Sendable (Bool) -> Void = { [weak self] isReachable in
        Task { @MainActor in
            guard let self, self.isStoreUnreachable == isReachable else { return }
            self.isStoreUnreachable = !isReachable
        }
    }

    // MARK: Shared repository factories

    private var activeClient: any CommeraAPIClientProtocol {
        guard let activeStore else { return SignedOutClient() }
        return makeAPIClient(for: activeStore)
    }

    func makeOrdersRepository() -> any OrdersRepositoryProtocol {
        if let activeDemoStore { return activeDemoStore.orders }
        return LiveOrdersRepository(client: activeClient)
    }

    func makeCatalogRepository() -> any CatalogRepositoryProtocol {
        if let activeDemoStore { return activeDemoStore.catalog }
        return LiveCatalogRepository(client: activeClient, currency: activeStore?.currencyCode ?? "USD")
    }

    private var savedClient: CommeraAPIClient? {
        guard let activeStore, !activeStore.isDemo, let url = activeStore.siteURL else { return nil }
        return CommeraAPIClient(configuration: CommeraClientConfiguration(baseURL: url), saved: saved, savedOnly: true)
    }

    func savedOrdersRepository() -> (any OrdersRepositoryProtocol)? {
        savedClient.map(LiveOrdersRepository.init(client:))
    }

    func savedCatalogRepository() -> (any CatalogRepositoryProtocol)? {
        savedClient.map { LiveCatalogRepository(client: $0, currency: activeStore?.currencyCode ?? "USD") }
    }

    private func makeMetricsRepository() -> any MetricsRepositoryProtocol {
        if let activeDemoStore { return activeDemoStore.metrics }
        return LiveMetricsRepository(clientFactory: makeClientFactory())
    }

    /// Authenticated Commera API client scoped to one store's exact origin.
    func makeAPIClient(for store: StoreAccount) -> CommeraAPIClient {
        Self.makeAPIClient(for: store, credentialStore: credentialStore, oauthClient: oauthClient, saved: saved, onReachable: onReachable)
    }

    /// The store's smaller copy of a photo, kept on the phone after the first download.
    func resizedImageData(for path: String, width: Double) async -> Data? {
        guard let store = activeStore, !store.isDemo, let baseURL = store.siteURL else { return nil }
        let resolver = CommeraMediaURLResolver(baseURL: baseURL)
        guard let url = resolver.resolve(path).flatMap({ resolver.resizedURL($0, width: width) }) else { return nil }
        return await Self.savedImageData(from: url, saved: saved)
    }

    @concurrent nonisolated private static func savedImageData(from url: URL, saved: SavedResponses) async -> Data? {
        if let data = saved.data(for: url) { return data }
        guard let (data, response) = try? await URLSession.shared.data(from: url),
              (response as? HTTPURLResponse)?.statusCode == 200, UIImage(data: data) != nil else { return nil }
        saved.save(data, for: url)
        return data
    }

    /// Request for a Frappe file path (`/files/...`, `/private/files/...`) or absolute image URL.
    /// Same-origin requests carry the active store's Authorization header; other origins never do.
    /// Returns `nil` for an empty path, or a relative path without a connected store.
    func makeAuthorizedImageURLRequest(for path: String) async -> URLRequest? {
        if activeDemoStore != nil {
            return Bundle.main.url(forResource: path, withExtension: "webp").map { URLRequest(url: $0) }
        }
        guard let store = activeStore, let baseURL = store.siteURL else {
            guard let url = URL(string: path), let scheme = url.scheme?.lowercased(), scheme == "https" || scheme == "http" else {
                return nil
            }
            return URLRequest(url: url)
        }

        let resolver = CommeraMediaURLResolver(baseURL: baseURL)
        guard let url = resolver.resolve(path) else {
            return nil
        }

        var request = URLRequest(url: url)
        if resolver.isSameOrigin(url),
           let authorization = await makeAPIClient(for: store).authorizationHeaderValue() {
            request.setValue(authorization, forHTTPHeaderField: "Authorization")
        }
        return request
    }

    private func makeClientFactory() -> @Sendable (StoreAccount) throws -> any CommeraAPIClientProtocol {
        { [credentialStore, oauthClient, saved, onReachable] account in
            guard account.siteURL != nil else {
                throw CommeraAPIError.invalidURL
            }
            return Self.makeAPIClient(for: account, credentialStore: credentialStore, oauthClient: oauthClient, saved: saved, onReachable: onReachable)
        }
    }

    nonisolated private static func makeAPIClient(
        for store: StoreAccount,
        credentialStore: KeychainTokenStore,
        oauthClient: FrappeOAuthClient,
        saved: SavedResponses,
        onReachable: @escaping @Sendable (Bool) -> Void
    ) -> CommeraAPIClient {
        // A saved store's origin always parses; the file URL fallback only makes requests fail visibly.
        let url = store.siteURL ?? URL(filePath: "/")
        let oauthConfig = store.authMode == .oauthPKCE
            ? FrappeOAuthConfiguration(siteURL: url, clientID: store.clientID)
            : nil
        return CommeraAPIClient(
            configuration: CommeraClientConfiguration(baseURL: url),
            tokenStore: credentialStore,
            credentialStore: credentialStore,
            oauthConfiguration: oauthConfig,
            oauthClient: oauthConfig != nil ? oauthClient : nil,
            saved: saved,
            onReachable: onReachable
        )
    }

    func discoverStore(rawInput: String) async -> SiteDiscoveryResult? {
        errorMessage = nil
        isDiscoveringSite = true
        defer { isDiscoveringSite = false }

        do {
            return try await discoveryClient.discover(rawInput: rawInput)
        } catch let discoveryError as SiteDiscoveryError {
            switch discoveryError {
            case .invalidURL:
                errorMessage = "Enter a valid store address, like https://yourstore.com."
            case .unreachable:
                errorMessage = "Could not reach that store. Check the address and your internet connection."
            case .serverError(let code):
                errorMessage = "The store returned an error (\(code)). Try again in a few minutes."
            }
            return nil
        } catch {
            errorMessage = error.localizedDescription
            return nil
        }
    }

    func loadMetrics() async {
        guard let store = activeStore else {
            homeMetrics = nil
            metricsErrorMessage = nil
            return
        }

        isLoadingMetrics = true
        metricsErrorMessage = nil
        defer { isLoadingMetrics = false }

        if homeMetrics == nil, let savedClient {
            let copy = try? await LiveMetricsRepository(clientFactory: { _ in savedClient }).fetchMetrics(for: store, range: .last30Days)
            if let copy, activeStore?.siteOrigin == store.siteOrigin { homeMetrics = copy }
        }

        do {
            let payload = try await makeMetricsRepository().fetchMetrics(for: store, range: .last30Days)
            guard activeStore?.siteOrigin == store.siteOrigin else { return }
            homeMetrics = payload
            syncStoreMetadataIfNeeded(store: store, payload: payload)
        } catch CommeraAPIError.unauthorized {
            metricsErrorMessage = "Session expired for \(store.storeName). Sign in again from the store switcher."
        } catch let CommeraAPIError.serverErrors(_, errors) {
            metricsErrorMessage = errors.first?.message ?? "Store returned an error while loading metrics."
        } catch CommeraAPIError.offline {
            if homeMetrics == nil { metricsErrorMessage = CommeraAPIError.offline.userMessage }
        } catch let error as CommeraAPIError {
            metricsErrorMessage = error.userMessage
        } catch {
            guard !Task.isCancelled else { return }
            metricsErrorMessage = "Could not reach \(store.hostDisplay): \(error.localizedDescription)"
        }
    }

    func signInDemoStore() async {
        errorMessage = nil
        demoStore = DemoStore()
        stores = [demoStore.account] + stores.filter { !$0.isDemo }
        await selectStore(demoStore.account)
    }

    func selectStore(_ store: StoreAccount) async {
        activeStore = store
        homeMetrics = nil
        metricsErrorMessage = nil
        accountStore.saveActiveSiteOrigin(store.siteOrigin)
        await loadMetrics()
    }

    /// Runs the Raven-pattern ephemeral `ASWebAuthenticationSession` OAuth 2 + PKCE flow against a Frappe site
    /// and verifies Commera Admin permissions via `home.get_home`.
    func signInWithOAuth(
        discovery: SiteDiscoveryResult,
        authenticate: (URL, String) async throws -> URL
    ) async -> Bool {
        errorMessage = nil
        let trimmedClientID = discovery.discoveredClientID?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !trimmedClientID.isEmpty else {
            errorMessage = "This store isn't ready for the app yet. Ask your store admin to update Commera."
            return false
        }

        let configuration = FrappeOAuthConfiguration(siteURL: discovery.siteURL, clientID: trimmedClientID)
        let pkce = PKCEChallenge.generate()
        let state = UUID().uuidString.replacing("-", with: "")

        guard let authorizeURL = configuration.authorizeURL(state: state, challenge: pkce) else {
            errorMessage = "Could not build the Frappe authorization URL."
            return false
        }

        isSigningIn = true
        defer { isSigningIn = false }

        do {
            let callbackURL = try await authenticate(authorizeURL, configuration.redirectScheme)
            let parsed = OAuthCallbackResult.parse(
                callbackURL: callbackURL,
                expectedRedirectURI: configuration.redirectURI,
                expectedState: state
            )

            switch parsed {
            case .authorized(let code):
                _ = try await oauthClient.exchangeAuthorizationCode(
                    code,
                    codeVerifier: pkce.codeVerifier,
                    configuration: configuration
                )

                return await finalizeLiveStoreLogin(
                    discovery: discovery,
                    clientID: trimmedClientID,
                    authMode: .oauthPKCE
                )

            case .denied(let error, let description):
                errorMessage = description ?? "Authorization denied (\(error))."
                return false
            case .stateMismatch:
                errorMessage = "Sign-in response did not match this request."
                return false
            case .invalidCallback, .missingCode:
                errorMessage = "The store returned an invalid OAuth callback."
                return false
            }
        } catch let authError as ASWebAuthenticationSessionError where authError.code == .canceledLogin {
            return false
        } catch let exchangeError as OAuthExchangeError {
            switch exchangeError {
            case .rejected(let reason):
                errorMessage = "Store rejected OAuth sign-in: \(reason)"
            case .transient(let statusCode):
                if let statusCode {
                    errorMessage = "Store returned HTTP \(statusCode). Try again shortly."
                } else {
                    errorMessage = "Could not reach \(discovery.hostDisplay). Check your connection."
                }
            }
            return false
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func removeStore(_ store: StoreAccount) async {
        stores.removeAll { $0.siteOrigin == store.siteOrigin }
        accountStore.saveAccounts(stores)

        if activeStore?.siteOrigin == store.siteOrigin {
            activeStore = stores.first
            homeMetrics = nil
            accountStore.saveActiveSiteOrigin(activeStore?.siteOrigin)
        }

        if store.authMode == .oauthPKCE, let siteURL = store.siteURL {
            let configuration = FrappeOAuthConfiguration(siteURL: siteURL, clientID: store.clientID)
            await oauthClient.signOut(from: configuration)
        } else {
            try? await credentialStore.removeCredential(for: store.siteOrigin)
        }
        saved.removeAll(for: store.siteOrigin)

        await loadMetrics()
    }

    private func finalizeLiveStoreLogin(
        discovery: SiteDiscoveryResult,
        clientID: String,
        authMode: StoreAuthMode
    ) async -> Bool {
        let clientConfig = CommeraClientConfiguration(baseURL: discovery.siteURL)
        let oauthConfig = authMode == .oauthPKCE
            ? FrappeOAuthConfiguration(siteURL: discovery.siteURL, clientID: clientID)
            : nil
        let apiClient = CommeraAPIClient(
            configuration: clientConfig,
            tokenStore: credentialStore,
            credentialStore: credentialStore,
            oauthConfiguration: oauthConfig,
            oauthClient: oauthConfig != nil ? oauthClient : nil
        )

        saved.removeAll(for: discovery.siteOrigin)
        do {
            let home = try await apiClient.request(.getHome, as: AdminHomeResponse.self)
            let overview = try? await apiClient.request(.getOverview, as: AdminOverviewResponse.self)

            let resolvedName = home.storeName.isEmpty
                ? (discovery.discoveredStoreName ?? discovery.hostDisplay)
                : home.storeName

            let account = StoreAccount(
                siteOrigin: discovery.siteOrigin,
                storeName: resolvedName,
                hostDisplay: discovery.hostDisplay,
                clientID: clientID,
                currencyCode: overview?.currency ?? "USD",
                locationName: home.country ?? "Commera store",
                authMode: authMode
            )

            stores.removeAll { $0.siteOrigin == account.siteOrigin }
            stores.insert(account, at: 0)
            activeStore = account
            homeMetrics = nil
            accountStore.saveAccounts(stores)
            accountStore.saveActiveSiteOrigin(account.siteOrigin)
            await loadMetrics()
            return true
        } catch CommeraAPIError.unauthorized {
            try? await credentialStore.removeCredential(for: discovery.siteOrigin)
            errorMessage = "Authentication failed (401). Check your credentials or OAuth Client settings."
            return false
        } catch let CommeraAPIError.serverErrors(statusCode, errors) {
            try? await credentialStore.removeCredential(for: discovery.siteOrigin)
            let detail = errors.first?.message ?? "HTTP \(statusCode)"
            errorMessage = "Access denied by store: \(detail)"
            return false
        } catch {
            try? await credentialStore.removeCredential(for: discovery.siteOrigin)
            errorMessage = "Signed in, but could not verify Commera admin access: \(error.localizedDescription)"
            return false
        }
    }

    private func syncStoreMetadataIfNeeded(store: StoreAccount, payload: HomeMetricsPayload) {
        guard !payload.storeName.isEmpty,
              payload.storeName != store.storeName || payload.currency != store.currencyCode else {
            return
        }
        let updated = StoreAccount(
            siteOrigin: store.siteOrigin,
            storeName: payload.storeName,
            hostDisplay: store.hostDisplay,
            clientID: store.clientID,
            currencyCode: payload.currency,
            locationName: store.locationName,
            isDemo: store.isDemo,
            authMode: store.authMode,
            lastSignedInAt: store.lastSignedInAt
        )
        if let index = stores.firstIndex(where: { $0.siteOrigin == store.siteOrigin }) {
            stores[index] = updated
            accountStore.saveAccounts(stores)
        }
        if activeStore?.siteOrigin == store.siteOrigin {
            activeStore = updated
        }
    }
}
