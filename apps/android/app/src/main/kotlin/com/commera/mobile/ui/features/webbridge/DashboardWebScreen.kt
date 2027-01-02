package com.commera.mobile.ui.features.webbridge

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.commera.mobile.BuildConfig
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.webbridge.DashboardRequests
import com.commera.mobile.core.webbridge.WebBridgeMessage
import com.commera.mobile.core.webbridge.WebBridgeParser
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.ToastMessage
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.features.orders.OrderTopBar
import com.commera.mobile.ui.navigation.DashboardDestination
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Embedded WebView screen hosting Flow (`/flow`) and long-tail Commera dashboard routes
 * (`/commera/...`) with document-start JS bridge injection and isolated origin auth.
 */
@Composable
fun DashboardWebScreen(
    destination: DashboardDestination,
    showTopBar: Boolean = true,
    onBack: () -> Unit = {},
    onOpenScanner: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val store = session.activeStore

    var navTitle by remember(destination.id) { mutableStateOf(destination.title) }
    var isLoading by remember(destination.id, store?.siteOrigin, session.webSessionVersion) { mutableStateOf(true) }
    var failure by remember(destination.id, store?.siteOrigin, session.webSessionVersion) { mutableStateOf<String?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2400)
            toastMessage = null
        }
    }

    val content: @Composable (Modifier) -> Unit = { boxModifier ->
        Box(modifier = boxModifier.background(colors.surface)) {
            if (store?.isDemo == true) {
                DemoStoreNotice(title = destination.title)
            } else if (failure != null) {
                DashboardWebErrorState(
                    title = destination.title,
                    message = failure.orEmpty(),
                    onRetry = {
                        failure = null
                        isLoading = true
                        reloadKey += 1
                    },
                )
            } else {
                key(destination.id, store?.siteOrigin, session.webSessionVersion, reloadKey) {
                    DashboardWebContainer(
                        destination = destination,
                        store = store,
                        sessionVersion = session.webSessionVersion,
                        onMessage = { msg ->
                            when (msg) {
                                is WebBridgeMessage.SetTitle -> navTitle = msg.text
                                is WebBridgeMessage.ShowToast -> toastMessage = msg.message
                                WebBridgeMessage.NavigateBack -> onBack()
                                is WebBridgeMessage.OpenScanner -> onOpenScanner()
                            }
                        },
                        onLoadingChanged = { isLoading = it },
                        onFailure = { err ->
                            failure = err
                            isLoading = false
                        },
                    )
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val label = if (destination == DashboardDestination.flow) {
                            "Loading Flow"
                        } else {
                            "Loading ${destination.title.lowercase()}"
                        }
                        CommeraLoadingView(title = label, modifier = Modifier.padding(CommeraSpacing.xl))
                    }
                }
            }

            ToastBanner(
                toast = toastMessage?.let { ToastMessage(it) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = CommeraSpacing.xl),
            )
        }
    }

    if (showTopBar) {
        Scaffold(
            modifier = modifier,
            containerColor = colors.surface,
            topBar = { OrderTopBar(title = navTitle, onBack = onBack) },
        ) { innerPadding ->
            content(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
            )
        }
    } else {
        content(modifier.fillMaxSize())
    }
}

@Composable
private fun DemoStoreNotice(title: String) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(CommeraSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm, Alignment.CenterVertically),
    ) {
        Text(
            text = "Not in the demo store",
            color = colors.ink,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = "Connect your own store to open $title.",
            color = colors.sub,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun DashboardWebErrorState(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(CommeraSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Couldn't open $title",
            color = colors.ink,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("webErrorTitle"),
        )
        Text(
            text = message,
            color = colors.sub,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(vertical = 8.dp)
                .testTag("webErrorMessage"),
        )
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.paper),
            modifier = Modifier.testTag("webTryAgainButton"),
        ) {
            Text("Try Again")
        }
    }
}

private val lastClearedWebSessionVersion = AtomicInteger(-1)

private fun clearWebViewSessionIfNeeded(sessionVersion: Int) {
    if (lastClearedWebSessionVersion.getAndSet(sessionVersion) != sessionVersion) {
        runCatching { CookieManager.getInstance().removeAllCookies(null) }
        runCatching { WebStorage.getInstance().deleteAllData() }
    }
}

private fun destroyWebViewSafely(webView: WebView?, isDestroyed: AtomicBoolean) {
    if (!isDestroyed.compareAndSet(false, true) || webView == null) return
    runCatching {
        webView.stopLoading()
        webView.removeJavascriptInterface(WebBridgeParser.HANDLER_NAME)
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DashboardWebContainer(
    destination: DashboardDestination,
    store: StoreAccount?,
    sessionVersion: Int,
    onMessage: (WebBridgeMessage) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onFailure: (String) -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    val surfaceArgb = colors.surface.toArgb()
    val webTheme = if (colors.isDark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar

    val isFlowDestination = destination == DashboardDestination.flow
    val isLiveDashboard = store != null && !store.isDemo

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    val lastKnownUrl = remember { AtomicReference<String?>(null) }
    val isDestroyed = remember { AtomicBoolean(false) }

    val requests = remember(store?.siteOrigin, isLiveDashboard) {
        if (isLiveDashboard) DashboardRequests(store!!.siteOrigin) else null
    }
    val apiClient = remember(store?.siteOrigin, isLiveDashboard) {
        if (isLiveDashboard) session.makeApiClient(store!!) else null
    }
    val pageHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
    val bridge = remember(requests, apiClient) {
        AndroidDashboardBridge(
            requests = requests,
            apiClient = apiClient,
            webViewProvider = { if (isDestroyed.get()) null else webViewRef },
            fallbackUrlProvider = { lastKnownUrl.get() },
            scope = scope,
            onBridgeMessage = onMessage,
            onDashboardReady = { ready ->
                if (!isDestroyed.get()) {
                    if (ready) {
                        onLoadingChanged(false)
                    } else {
                        onFailure("The dashboard didn't finish loading. Please try again.")
                    }
                }
            },
        )
    }

    BackHandler(enabled = canGoBack) {
        val current = webViewRef
        if (current != null && !isDestroyed.get() && current.canGoBack()) {
            current.goBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            destroyWebViewSafely(webViewRef, isDestroyed)
            webViewRef = null
            canGoBack = false
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            clearWebViewSessionIfNeeded(sessionVersion)
            WebView(ContextThemeWrapper(context, webTheme)).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundColor(surfaceArgb)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                addJavascriptInterface(bridge, WebBridgeParser.HANDLER_NAME)
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                        if (BuildConfig.DEBUG) {
                            Log.d(
                                "CommeraWebView",
                                "${consoleMessage.messageLevel()}: ${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})",
                            )
                        }
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    private fun isOwnPage(url: String?) =
                        requests == null || (url != null && requests.isDashboard(url))

                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        val url = request.url.toString()
                        val reqChecker = requests
                        val client = apiClient
                        if (!isLiveDashboard || !request.isForMainFrame || request.method != "GET" ||
                            reqChecker == null || client == null || !reqChecker.isDashboard(url)
                        ) {
                            return null
                        }
                        val auth = runBlocking { client.authorizationHeaderValue() }
                        if (auth == null) {
                            scope.launch(Dispatchers.Main) {
                                if (!isDestroyed.get()) {
                                    onFailure("Your store session has expired. Connect your store again to continue.")
                                }
                            }
                            return AndroidDashboardBridge.emptyHtmlResponse(401, "Unauthorized")
                        }
                        return AndroidDashboardBridge.interceptMainFrameDocument(
                            url = url,
                            requests = reqChecker,
                            authorization = auth,
                            isFlowDestination = isFlowDestination,
                            pageKey = bridge.pageKey,
                            httpClient = pageHttpClient,
                            onFailure = { err ->
                                scope.launch(Dispatchers.Main) {
                                    if (!isDestroyed.get()) onFailure(err)
                                }
                            },
                        )
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        val url = request.url.toString()
                        val reqChecker = requests ?: return true
                        if (reqChecker.isFlowPage(url)) return true
                        if (!reqChecker.isDashboard(url)) {
                            val path = request.url.path.orEmpty()
                            if (path == "/login" || path.startsWith("/login/")) {
                                onFailure("Your session has expired. Connect your store again to continue.")
                            }
                            return true
                        }
                        if (request.method == "GET" && !request.requestHeaders.containsKey("Authorization")) {
                            scope.launch {
                                val auth = apiClient?.authorizationHeaderValue()
                                if (isDestroyed.get()) return@launch
                                if (auth != null) {
                                    lastKnownUrl.set(url)
                                    view.loadUrl(url, mapOf("Authorization" to auth))
                                } else {
                                    onFailure("Connect your store again to continue.")
                                }
                            }
                            return true
                        }
                        return false
                    }

                    override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                        if (!isDestroyed.get()) canGoBack = view.canGoBack()
                    }

                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        if (isDestroyed.get()) return
                        lastKnownUrl.set(url)
                        canGoBack = view.canGoBack()
                        onLoadingChanged(true)
                        if (!isOwnPage(url)) return
                        view.evaluateJavascript(
                            DashboardWebScripts.buildPreInjectScript(isFlowDestination, isLiveDashboard, bridge.pageKey),
                            null,
                        )
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        if (isDestroyed.get()) return
                        lastKnownUrl.set(url)
                        canGoBack = view.canGoBack()
                        if (!isOwnPage(url)) {
                            onFailure("The dashboard didn't finish loading. Please try again.")
                            return
                        }
                        view.evaluateJavascript(
                            DashboardWebScripts.buildPreInjectScript(isFlowDestination, isLiveDashboard, bridge.pageKey),
                            null,
                        )
                        if (!isLiveDashboard) {
                            onLoadingChanged(false)
                        } else {
                            view.evaluateJavascript(DashboardWebScripts.readinessScript(bridge.pageKey), null)
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse,
                    ) {
                        if (request.isForMainFrame && errorResponse.statusCode >= 400 && !isDestroyed.get()) {
                            onFailure("The store returned an error (HTTP ${errorResponse.statusCode}).")
                        }
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame && !isDestroyed.get()) {
                            onFailure(error.description?.toString()?.ifBlank { null } ?: "Failed to load dashboard.")
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView,
                        detail: RenderProcessGoneDetail,
                    ): Boolean {
                        Log.e("CommeraWebView", "WebView render process gone (didCrash=${detail.didCrash()})")
                        destroyWebViewSafely(view, isDestroyed)
                        webViewRef = null
                        canGoBack = false
                        scope.launch(Dispatchers.Main) {
                            onFailure("The web view renderer stopped unexpectedly. Tap Try Again.")
                        }
                        return true
                    }
                }

                webViewRef = this
                if (store != null && requests != null && apiClient != null) {
                    val targetUrl = "${store.siteOrigin}${destination.path}"
                    lastKnownUrl.set(targetUrl)
                    scope.launch {
                        val auth = apiClient.authorizationHeaderValue()
                        if (isDestroyed.get()) return@launch
                        if (auth != null) {
                            loadUrl(targetUrl, mapOf("Authorization" to auth))
                        } else {
                            onFailure("Connect your store again to continue.")
                        }
                    }
                }
            }
        },
        update = { webView ->
            webView.setBackgroundColor(surfaceArgb)
        },
    )
}
