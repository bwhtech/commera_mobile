package com.commera.mobile.ui.state

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.commera.mobile.core.auth.FrappeOAuthClient
import com.commera.mobile.core.auth.FrappeOAuthConfiguration
import com.commera.mobile.core.auth.FrappeSiteDiscoveryClient
import com.commera.mobile.core.auth.OAuthCallbackResult
import com.commera.mobile.core.auth.OAuthExchangeException
import com.commera.mobile.core.auth.PkceChallenge
import com.commera.mobile.core.auth.SiteCredentialStore
import com.commera.mobile.core.auth.SiteDiscoveryException
import com.commera.mobile.core.auth.SiteDiscoveryResult
import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.catalog.DemoCatalogRepository
import com.commera.mobile.core.catalog.LiveCatalogRepository
import com.commera.mobile.core.metrics.DemoMetricsRepository
import com.commera.mobile.core.metrics.HomeMetricsPayload
import com.commera.mobile.core.metrics.LiveMetricsRepository
import com.commera.mobile.core.metrics.MetricKind
import com.commera.mobile.core.metrics.MetricsRange
import com.commera.mobile.core.metrics.MetricsRepository
import com.commera.mobile.core.models.AdminHomeResponse
import com.commera.mobile.core.models.AdminOverviewResponse
import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.networking.CommeraEndpoint
import com.commera.mobile.core.networking.request
import com.commera.mobile.core.notifications.DefaultNotificationsRepository
import com.commera.mobile.core.notifications.MerchantNotification
import com.commera.mobile.core.orders.DemoOrdersRepository
import com.commera.mobile.core.orders.LiveOrdersRepository
import com.commera.mobile.core.orders.OrdersRepository
import com.commera.mobile.core.push.DeviceTokenRegistration
import com.commera.mobile.core.push.LivePushRepository
import com.commera.mobile.core.push.NotificationPreferences
import com.commera.mobile.core.push.PushRepository
import com.commera.mobile.core.settings.DemoSettingsRepository
import com.commera.mobile.core.settings.LiveSettingsRepository
import com.commera.mobile.core.settings.SettingsRepository
import com.commera.mobile.core.stores.InMemoryStoreAccountStore
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.stores.StoreAccountStore
import com.commera.mobile.core.stores.StoreAuthMode
import com.commera.mobile.core.support.CommeraMediaUrlResolver
import com.commera.mobile.data.KeystoreSiteCredentialStore
import com.commera.mobile.data.PushPreferencesStore
import com.commera.mobile.data.SharedPreferencesStoreAccountStore
import com.commera.mobile.data.sharedStoreHttp
import com.commera.mobile.ui.components.ResizedImageInterceptor
import com.commera.mobile.ui.theme.AppAppearance
import com.commera.mobile.ui.theme.AppearancePreferences
import com.commera.mobile.widget.showInSalesWidget
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import java.util.UUID

data class PendingOAuthRequest(
    val discovery: SiteDiscoveryResult,
    val configuration: FrappeOAuthConfiguration,
    val pkce: PkceChallenge,
    val state: String,
)

class PushTarget(val orderId: String?)

@Stable
class AppSessionController(
    private val context: Context? = null,
    private val accountStore: StoreAccountStore = if (context != null) {
        SharedPreferencesStoreAccountStore(context)
    } else {
        InMemoryStoreAccountStore()
    },
    private val credentialStore: SiteCredentialStore = if (context != null) {
        KeystoreSiteCredentialStore(context)
    } else {
        com.commera.mobile.core.auth.InMemorySiteCredentialStore()
    },
    private val discoveryClient: FrappeSiteDiscoveryClient = FrappeSiteDiscoveryClient(),
    private val oauthClient: FrappeOAuthClient = FrappeOAuthClient(tokenStore = credentialStore),
    private val metricsRepositoryFactory: ((StoreAccount) -> MetricsRepository)? = null,
    private val ordersRepositoryFactory: ((StoreAccount) -> OrdersRepository)? = null,
    private val catalogRepositoryFactory: ((StoreAccount) -> CatalogRepository)? = null,
    private val settingsRepositoryFactory: ((StoreAccount) -> SettingsRepository)? = null,
    private val pushRepositoryFactory: ((StoreAccount) -> PushRepository)? = null,
    private val pushToken: suspend () -> String = { FirebaseMessaging.getInstance().token.await() },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val appearancePrefs = context?.let(::AppearancePreferences)
    private val pushPrefs = context?.let(::PushPreferencesStore)
    private val storeHttp = context?.let(::sharedStoreHttp)

    val isStoreUnreachable: StateFlow<Boolean> = storeHttp?.isUnreachable ?: MutableStateFlow(false)

    var reconnects by mutableIntStateOf(0)
        private set

    var stores by mutableStateOf<List<StoreAccount>>(emptyList())
        private set

    var activeStore by mutableStateOf<StoreAccount?>(null)
        private set

    var selectedMetricKind by mutableStateOf(MetricKind.TOTAL_SALES)

    var homeMetrics by mutableStateOf<HomeMetricsPayload?>(null)
        private set

    var isLoadingMetrics by mutableStateOf(false)
        private set

    var isDiscoveringSite by mutableStateOf(false)
        private set

    var isSigningIn by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
    var metricsErrorMessage by mutableStateOf<String?>(null)

    var appearance by mutableStateOf(appearancePrefs?.load() ?: AppAppearance.SYSTEM)
        private set

    var hasUnreadNotifications by mutableStateOf(false)
    var notificationPreferences by mutableStateOf(pushPrefs?.load() ?: NotificationPreferences())
        private set

    var webSessionVersion by mutableIntStateOf(0)
        private set

    var pushTarget by mutableStateOf<PushTarget?>(null)
        private set

    private var pendingOAuth: PendingOAuthRequest? = null
    private var onOAuthCompletedCallback: (() -> Unit)? = null

    private val demoMetricsRepo = DemoMetricsRepository()
    private val demoOrdersRepo = DemoOrdersRepository()
    private val demoCatalogRepo = DemoCatalogRepository()

    private var cachedImageLoaderStoreKey: String? = null
    private var cachedImageLoader: ImageLoader? = null

    init {
        stores = accountStore.loadAccounts()
        activeStore = savedActiveStore()
    }

    private fun savedActiveStore(): StoreAccount? {
        val saved = accountStore.loadAccounts()
        val activeOrigin = accountStore.loadActiveSiteOrigin()
        return saved.firstOrNull { it.siteOrigin == activeOrigin } ?: saved.firstOrNull()
    }

    private fun isStillActive(store: StoreAccount) = savedActiveStore()?.siteOrigin == store.siteOrigin

    private fun showMetrics(metrics: HomeMetricsPayload?) {
        homeMetrics = metrics
        context?.showInSalesWidget(metrics)
    }

    fun didReconnect() {
        reconnects += 1
    }

    fun updateAppearance(mode: AppAppearance) {
        appearance = mode
        appearancePrefs?.save(mode)
    }

    fun updateNotificationPreferences(updated: NotificationPreferences) {
        notificationPreferences = updated
        pushPrefs?.save(updated)
        registerPhone()
    }

    fun registerPhone() {
        scope.launch {
            val token = runCatching { pushToken() }.getOrNull() ?: return@launch
            val registration = DeviceTokenRegistration(token = token, preferences = notificationPreferences)
            stores.filterNot { it.isDemo }.forEach { store ->
                runCatching { makePushRepository(store).registerDeviceToken(registration) }
                    .onSuccess { reply -> updateStore(store.siteOrigin) { it.copy(siteName = reply.site) } }
            }
        }
    }

    private suspend fun unregisterPhone(store: StoreAccount) {
        if (store.isDemo) return
        withTimeoutOrNull(SIGN_OUT_TIMEOUT_MS) {
            runCatching { makePushRepository(store).unregisterDeviceToken(pushToken()) }
        }
    }

    fun openPush(siteName: String, orderId: String?) {
        val store = stores.firstOrNull { it.siteName == siteName } ?: return
        if (store.siteOrigin != activeStore?.siteOrigin) scope.launch { selectStore(store) }
        pushTarget = PushTarget(orderId)
    }

    private fun makePushRepository(store: StoreAccount): PushRepository =
        pushRepositoryFactory?.invoke(store) ?: LivePushRepository(makeApiClient(store))

    fun makeApiClient(store: StoreAccount): CommeraApiClient {
        val oauthConfig = if (store.authMode == StoreAuthMode.OAUTH_PKCE) {
            FrappeOAuthConfiguration(siteUrl = store.siteOrigin, clientId = store.clientId)
        } else {
            null
        }
        return CommeraApiClient(
            configuration = CommeraClientConfiguration(store.siteOrigin),
            httpClient = storeHttp?.client ?: CommeraApiClient.defaultHttpClient(),
            tokenStore = credentialStore,
            credentialStore = credentialStore,
            oauthConfiguration = oauthConfig,
            oauthClient = oauthConfig?.let { oauthClient },
        )
    }

    private fun savedApiClient(): CommeraApiClient? {
        val store = activeStore?.takeUnless { it.isDemo } ?: return null
        return storeHttp?.let { CommeraApiClient(CommeraClientConfiguration(store.siteOrigin), it.savedOnlyClient) }
    }

    fun savedOrdersRepository(): OrdersRepository? = savedApiClient()?.let(::LiveOrdersRepository)

    fun savedCatalogRepository(): CatalogRepository? =
        savedApiClient()?.let { LiveCatalogRepository(it, activeStore?.currencyCode.orEmpty()) }

    private suspend fun removeSaved(siteOrigin: String) = withContext(Dispatchers.IO) {
        runCatching { storeHttp?.removeSaved(siteOrigin) }
    }

    private fun makeMetricsRepository(store: StoreAccount): MetricsRepository {
        metricsRepositoryFactory?.let { return it(store) }
        return if (store.isDemo) {
            demoMetricsRepo
        } else {
            LiveMetricsRepository { makeApiClient(it) }
        }
    }

    fun makeOrdersRepository(): OrdersRepository {
        val store = activeStore ?: return demoOrdersRepo
        ordersRepositoryFactory?.let { return it(store) }
        return if (store.isDemo) demoOrdersRepo else LiveOrdersRepository(makeApiClient(store))
    }

    fun makeCatalogRepository(): CatalogRepository {
        val store = activeStore ?: return demoCatalogRepo
        catalogRepositoryFactory?.let { return it(store) }
        return if (store.isDemo) demoCatalogRepo else LiveCatalogRepository(makeApiClient(store), store.currencyCode)
    }

    fun makeSettingsRepository(): SettingsRepository {
        val store = activeStore ?: return DemoSettingsRepository()
        settingsRepositoryFactory?.let { return it(store) }
        return if (store.isDemo) DemoSettingsRepository(store) else LiveSettingsRepository(makeApiClient(store))
    }

    suspend fun fetchNotifications(): List<MerchantNotification> {
        val readIds = pushPrefs?.loadReadIds(activeStore?.siteOrigin).orEmpty()
        return DefaultNotificationsRepository().fetchNotifications(makeOrdersRepository(), makeCatalogRepository())
            .map { it.copy(isUnread = it.id !in readIds) }
            .also { hasUnreadNotifications = it.any(MerchantNotification::isUnread) }
    }

    fun markNotificationsRead(notifications: List<MerchantNotification>) {
        hasUnreadNotifications = false
        pushPrefs?.saveReadIds(activeStore?.siteOrigin, notifications.map { it.id }.toSet())
    }

    fun resolveMediaUrl(path: String?): String? {
        val store = activeStore
        if (store?.isDemo == true) return path
        return if (store != null) {
            CommeraMediaUrlResolver(store.siteOrigin).resolve(path)
        } else {
            path?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        }
    }

    suspend fun authorizationHeaderForActiveStore(): String? {
        val store = activeStore ?: return null
        if (store.isDemo) return null
        return makeApiClient(store).authorizationHeaderValue()
    }

    fun authenticatedImageLoader(): ImageLoader? {
        val androidContext = context ?: return null
        val store = activeStore ?: return null
        val key = "${store.siteOrigin}:${store.lastSignedInAtEpochMs}"
        if (cachedImageLoader != null && cachedImageLoaderStoreKey == key) {
            return cachedImageLoader
        }

        val resolver = CommeraMediaUrlResolver(store.siteOrigin)
        val okHttp = OkHttpClient.Builder()
            .followSslRedirects(false)
            .addInterceptor { chain ->
                val req = chain.request()
                val reqUrl = req.url.toString()
                val nextReq = if (!store.isDemo && resolver.isSameOrigin(reqUrl)) {
                    val auth = runBlocking { makeApiClient(store).authorizationHeaderValue() }
                    if (auth != null) {
                        req.newBuilder().header("Authorization", auth).build()
                    } else {
                        req
                    }
                } else {
                    req
                }
                chain.proceed(nextReq)
            }
            .build()

        val loader = ImageLoader.Builder(androidContext)
            .components {
                add(ResizedImageInterceptor(resolver))
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttp }))
            }
            .build()
        cachedImageLoaderStoreKey = key
        cachedImageLoader = loader
        return loader
    }

    suspend fun discoverStore(rawInput: String): SiteDiscoveryResult? {
        errorMessage = null
        isDiscoveringSite = true
        return try {
            discoveryClient.discover(rawInput)
        } catch (e: SiteDiscoveryException) {
            errorMessage = when (e) {
                is SiteDiscoveryException.InvalidUrl ->
                    "Enter a valid store address, like https://yourstore.com."
                is SiteDiscoveryException.Unreachable ->
                    "Could not reach that store. Check the address and your internet connection."
                is SiteDiscoveryException.ServerError ->
                    "The store returned an error (${e.statusCode}). Try again in a few minutes."
            }
            null
        } catch (e: Exception) {
            errorMessage = e.message ?: "Failed to connect to store."
            null
        } finally {
            isDiscoveringSite = false
        }
    }

    fun startOAuthSignIn(
        discovery: SiteDiscoveryResult,
        launcherContext: Context,
        onSignedIn: (() -> Unit)? = null,
    ) {
        errorMessage = null
        val clientId = discovery.discoveredClientId?.trim()
        if (clientId.isNullOrEmpty()) {
            errorMessage = "This store isn't ready for the app yet. Ask your store admin to update Commera."
            return
        }
        val config = FrappeOAuthConfiguration(siteUrl = discovery.siteUrl, clientId = clientId)
        val pkce = PkceChallenge.generate()
        val state = UUID.randomUUID().toString().replace("-", "")
        val authUrl = config.authorizeUrl(state = state, challenge = pkce)
        if (authUrl == null) {
            errorMessage = "Could not build the Frappe authorization URL."
            return
        }

        pendingOAuth = PendingOAuthRequest(
            discovery = discovery,
            configuration = config,
            pkce = pkce,
            state = state,
        )
        onOAuthCompletedCallback = onSignedIn
        isSigningIn = true

        runCatching {
            val customTabs = CustomTabsIntent.Builder().build()
            customTabs.launchUrl(launcherContext, Uri.parse(authUrl))
        }.onFailure { err ->
            isSigningIn = false
            pendingOAuth = null
            errorMessage = "Could not open browser for OAuth: ${err.message}"
        }
    }

    // The login page may only be minimised, so pendingOAuth stays for a late reply.
    fun allowSignInRetry() {
        if (pendingOAuth != null) isSigningIn = false
    }

    fun handleOAuthRedirect(callbackUri: Uri) {
        val pending = pendingOAuth ?: return
        pendingOAuth = null
        isSigningIn = true

        scope.launch {
            try {
                val parsed = OAuthCallbackResult.parse(
                    callbackUrl = callbackUri.toString(),
                    expectedRedirectUri = pending.configuration.redirectUri,
                    expectedState = pending.state,
                )
                when (parsed) {
                    is OAuthCallbackResult.Authorized -> {
                        oauthClient.exchangeAuthorizationCode(
                            code = parsed.code,
                            codeVerifier = pending.pkce.codeVerifier,
                            configuration = pending.configuration,
                        )
                        val success = finalizeLiveStoreLogin(
                            discovery = pending.discovery,
                            clientId = pending.configuration.clientId,
                            authMode = StoreAuthMode.OAUTH_PKCE,
                        )
                        if (success) {
                            onOAuthCompletedCallback?.invoke()
                        }
                    }
                    is OAuthCallbackResult.Denied -> {
                        errorMessage = parsed.description ?: "Authorization denied (${parsed.error})."
                    }
                    OAuthCallbackResult.StateMismatch -> {
                        errorMessage = "Sign-in response did not match this request."
                    }
                    OAuthCallbackResult.InvalidCallback, OAuthCallbackResult.MissingCode -> {
                        errorMessage = "The store returned an invalid OAuth callback."
                    }
                }
            } catch (e: OAuthExchangeException) {
                errorMessage = when (e) {
                    is OAuthExchangeException.Rejected -> "Store rejected OAuth sign-in: ${e.reason}"
                    is OAuthExchangeException.Transient -> if (e.statusCode != null) {
                        "Store returned HTTP ${e.statusCode}. Try again shortly."
                    } else {
                        "Could not reach ${pending.discovery.hostDisplay}. Check your connection."
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: "OAuth sign-in failed."
            } finally {
                isSigningIn = false
                onOAuthCompletedCallback = null
            }
        }
    }

    suspend fun signInDemoStore(demoAccount: StoreAccount = StoreAccount.formaHomeDemo) {
        errorMessage = null
        metricsErrorMessage = null
        val refreshed = demoAccount.copy(lastSignedInAtEpochMs = System.currentTimeMillis())
        stores = listOf(refreshed) + stores.filterNot { it.siteOrigin == refreshed.siteOrigin }
        activeStore = refreshed
        showMetrics(null)
        webSessionVersion += 1
        accountStore.saveAccounts(stores)
        accountStore.saveActiveSiteOrigin(refreshed.siteOrigin)
        loadMetrics()
    }

    suspend fun selectStore(store: StoreAccount) {
        activeStore = store
        showMetrics(null)
        metricsErrorMessage = null
        webSessionVersion += 1
        accountStore.saveActiveSiteOrigin(store.siteOrigin)
        loadMetrics()
    }

    // Removing the last store closes the screen that asks for it, so this cannot run in that screen's scope.
    fun removeStore(store: StoreAccount) = scope.launch {
        stores = stores.filterNot { it.siteOrigin == store.siteOrigin }
        accountStore.saveAccounts(stores)

        if (activeStore?.siteOrigin == store.siteOrigin) {
            activeStore = stores.firstOrNull()
            showMetrics(null)
            metricsErrorMessage = null
            webSessionVersion += 1
            accountStore.saveActiveSiteOrigin(activeStore?.siteOrigin)
        }

        unregisterPhone(store)
        if (store.authMode == StoreAuthMode.OAUTH_PKCE) {
            val config = FrappeOAuthConfiguration(store.siteOrigin, store.clientId)
            oauthClient.signOut(config)
        } else {
            runCatching { credentialStore.removeCredential(store.siteOrigin) }
        }
        removeSaved(store.siteOrigin)
        withContext(Dispatchers.IO) { cachedImageLoader?.diskCache?.clear() }

        loadMetrics()
    }

    suspend fun loadMetrics() {
        val store = activeStore
        if (store == null) {
            showMetrics(null)
            metricsErrorMessage = null
            return
        }

        isLoadingMetrics = true
        metricsErrorMessage = null
        try {
            if (homeMetrics == null) {
                savedApiClient()?.let { saved ->
                    runCatching { LiveMetricsRepository { saved }.fetchMetrics(store, MetricsRange.LAST_30_DAYS) }
                        .onSuccess { if (isStillActive(store)) showMetrics(it) }
                }
            }
            val payload = makeMetricsRepository(store).fetchMetrics(store, MetricsRange.LAST_30_DAYS)
            if (!isStillActive(store)) return
            showMetrics(payload)
            syncStoreMetadataIfNeeded(store, payload)
        } catch (_: CommeraApiException.Unauthorized) {
            if (isStillActive(store)) context?.showInSalesWidget(null)
            metricsErrorMessage = "Session expired for ${store.storeName}. Sign in again from the store switcher."
        } catch (e: CommeraApiException.ServerErrors) {
            metricsErrorMessage = e.errors.firstOrNull()?.message ?: "Store returned an error while loading metrics."
        } catch (e: CancellationException) {
            throw e
        } catch (_: CommeraApiException.Offline) {
            if (homeMetrics == null) metricsErrorMessage = CommeraApiException.Offline.userMessage
        } catch (e: CommeraApiException) {
            metricsErrorMessage = e.userMessage
        } catch (e: Exception) {
            metricsErrorMessage = "Could not reach ${store.hostDisplay}: ${e.message ?: "Network error"}"
        } finally {
            isLoadingMetrics = false
        }
    }

    private suspend fun finalizeLiveStoreLogin(
        discovery: SiteDiscoveryResult,
        clientId: String,
        authMode: StoreAuthMode,
    ): Boolean {
        val oauthConfig = if (authMode == StoreAuthMode.OAUTH_PKCE) {
            FrappeOAuthConfiguration(discovery.siteUrl, clientId)
        } else {
            null
        }
        val apiClient = CommeraApiClient(
            configuration = CommeraClientConfiguration(discovery.siteUrl),
            tokenStore = credentialStore,
            credentialStore = credentialStore,
            oauthConfiguration = oauthConfig,
            oauthClient = oauthConfig?.let { oauthClient },
        )

        return try {
            removeSaved(discovery.siteOrigin)
            val home = apiClient.request<AdminHomeResponse>(CommeraEndpoint.getHome)
            val overview = runCatching {
                apiClient.request<AdminOverviewResponse>(CommeraEndpoint.getOverview)
            }.getOrNull()

            val resolvedName = home.storeName.ifEmpty {
                discovery.discoveredStoreName ?: discovery.hostDisplay
            }
            val account = StoreAccount(
                siteOrigin = discovery.siteOrigin,
                storeName = resolvedName,
                hostDisplay = discovery.hostDisplay,
                clientId = clientId,
                currencyCode = overview?.currency?.ifEmpty { "USD" } ?: "USD",
                locationName = home.country ?: "Commera store",
                isDemo = false,
                authMode = authMode,
                lastSignedInAtEpochMs = System.currentTimeMillis(),
            )
            stores = listOf(account) + stores.filterNot { it.siteOrigin == account.siteOrigin }
            activeStore = account
            showMetrics(null)
            webSessionVersion += 1
            accountStore.saveAccounts(stores)
            accountStore.saveActiveSiteOrigin(account.siteOrigin)
            registerPhone()
            loadMetrics()
            true
        } catch (_: CommeraApiException.Unauthorized) {
            runCatching { credentialStore.removeCredential(discovery.siteOrigin) }
            errorMessage = "Authentication failed (401). Check your credentials or OAuth Client settings."
            false
        } catch (e: CommeraApiException.ServerErrors) {
            runCatching { credentialStore.removeCredential(discovery.siteOrigin) }
            val detail = e.errors.firstOrNull()?.message ?: "HTTP ${e.statusCode}"
            errorMessage = "Access denied by store: $detail"
            false
        } catch (e: Exception) {
            runCatching { credentialStore.removeCredential(discovery.siteOrigin) }
            errorMessage = "Signed in, but could not verify Commera admin access: ${e.message}"
            false
        }
    }

    private fun syncStoreMetadataIfNeeded(store: StoreAccount, payload: HomeMetricsPayload) {
        if (payload.storeName.isEmpty() ||
            (payload.storeName == store.storeName && payload.currency == store.currencyCode)
        ) {
            return
        }
        updateStore(store.siteOrigin) { it.copy(storeName = payload.storeName, currencyCode = payload.currency) }
    }

    private fun updateStore(siteOrigin: String, change: (StoreAccount) -> StoreAccount) {
        stores = stores.map { if (it.siteOrigin == siteOrigin) change(it) else it }
        accountStore.saveAccounts(stores)
        if (activeStore?.siteOrigin == siteOrigin) {
            activeStore = stores.firstOrNull { it.siteOrigin == siteOrigin }
        }
    }

    /** Test-friendly helper to inject metrics/state synchronously in unit tests. */
    fun setPreviewPayloadForTesting(payload: HomeMetricsPayload) {
        homeMetrics = payload
    }

    private companion object {
        const val SIGN_OUT_TIMEOUT_MS = 5_000L
    }
}

val LocalAppSession = staticCompositionLocalOf<AppSessionController> {
    error("LocalAppSession not provided")
}
