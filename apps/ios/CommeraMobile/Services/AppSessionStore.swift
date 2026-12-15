import AuthenticationServices
import CommeraCore
import Foundation
import WebKit

/// Root application session coordinating saved Commera stores, Frappe site discovery,
/// OAuth 2 + PKCE and API Key authentication, live Home metrics, and store switching.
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

    var selectedRange: MetricsRange = .today
    var selectedMetricKind: MetricKind = .totalSales
    var homeMetrics: HomeMetricsPayload?
    var isLoadingMetrics = false
    var isDiscoveringSite = false
    var isSigningIn = false
    var errorMessage: String?
    var metricsErrorMessage: String?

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
    }

    // MARK: Shared repository factories

    private var activeClient: any CommeraAPIClientProtocol {
        guard let activeStore else { return SignedOutClient() }
        return makeAPIClient(for: activeStore)
    }

    func makeOrdersRepository() -> any OrdersRepositoryProtocol {
        LiveOrdersRepository(client: activeClient)
    }

    func makeCatalogRepository() -> any CatalogRepositoryProtocol {
        LiveCatalogRepository(client: activeClient, currency: activeStore?.currencyCode ?? "USD")
    }

    /// Authenticated Commera API client scoped to one store's exact origin.
    func makeAPIClient(for store: StoreAccount) -> CommeraAPIClient {
        Self.makeAPIClient(for: store, credentialStore: credentialStore, oauthClient: oauthClient)
    }

    /// Request for a Frappe file path (`/files/...`, `/private/files/...`) or absolute image URL.
    /// Same-origin requests carry the active store's Authorization header; other origins never do.
    /// Returns `nil` for an empty path, or a relative path without a connected store.
    func makeAuthorizedImageURLRequest(for path: String) async -> URLRequest? {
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
        { [credentialStore, oauthClient] account in
            guard account.siteURL != nil else {
                throw CommeraAPIError.invalidURL
            }
            return Self.makeAPIClient(for: account, credentialStore: credentialStore, oauthClient: oauthClient)
        }
    }

    nonisolated private static func makeAPIClient(
        for store: StoreAccount,
        credentialStore: KeychainTokenStore,
        oauthClient: FrappeOAuthClient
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
            oauthClient: oauthConfig != nil ? oauthClient : nil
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
                errorMessage = "Enter a valid store URL such as my-store.tailxxxx.ts.net."
            case .unreachable(let detail):
                errorMessage = "Could not reach that site (\(detail)). Make sure Tailscale is connected and the bench is running."
            case .serverError(let code):
                errorMessage = "Site answered HTTP \(code). Check your Frappe bench logs."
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

        do {
            let repository = LiveMetricsRepository(clientFactory: makeClientFactory())
            let payload = try await repository.fetchMetrics(for: store, range: selectedRange)
            homeMetrics = payload
            syncStoreMetadataIfNeeded(store: store, payload: payload)
        } catch CommeraAPIError.unauthorized {
            metricsErrorMessage = "Session expired for \(store.storeName). Sign in again from the store switcher."
        } catch let CommeraAPIError.serverErrors(_, errors) {
            metricsErrorMessage = errors.first?.message ?? "Store returned an error while loading metrics."
        } catch {
            metricsErrorMessage = "Could not reach \(store.hostDisplay): \(error.localizedDescription)"
        }
    }

    func selectStore(_ store: StoreAccount) async {
        activeStore = store
        homeMetrics = nil
        metricsErrorMessage = nil
        accountStore.saveActiveSiteOrigin(store.siteOrigin)
        await loadMetrics()
    }

    func selectRange(_ range: MetricsRange) async {
        selectedRange = range
        await loadMetrics()
    }

    /// Runs the Raven-pattern ephemeral `ASWebAuthenticationSession` OAuth 2 + PKCE flow against a Frappe site
    /// and verifies Commera Admin permissions via `home.get_home`.
    func signInWithOAuth(
        discovery: SiteDiscoveryResult,
        clientID: String,
        authenticate: (URL, String) async throws -> URL
    ) async -> Bool {
        errorMessage = nil
        let trimmedClientID = clientID.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedClientID.isEmpty else {
            errorMessage = "Enter your Frappe OAuth Client ID."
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

    /// Authenticates directly with a Frappe User API Key and Secret (great for local Tailscale testing),
    /// stores them in Keychain, and verifies Commera Admin permissions via `home.get_home`.
    func signInWithAPIToken(
        discovery: SiteDiscoveryResult,
        apiKey: String,
        apiSecret: String
    ) async -> Bool {
        errorMessage = nil
        let trimmedKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedSecret = apiSecret.trimmingCharacters(in: .whitespacesAndNewlines)

        guard !trimmedKey.isEmpty, !trimmedSecret.isEmpty else {
            errorMessage = "Enter both your Frappe API Key and API Secret."
            return false
        }

        isSigningIn = true
        defer { isSigningIn = false }

        do {
            try await credentialStore.save(
                .apiToken(apiKey: trimmedKey, apiSecret: trimmedSecret),
                for: discovery.siteOrigin
            )
            return await finalizeLiveStoreLogin(
                discovery: discovery,
                clientID: "api_token",
                authMode: .apiToken
            )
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
