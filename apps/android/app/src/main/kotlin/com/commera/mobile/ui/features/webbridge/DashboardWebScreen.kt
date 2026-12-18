package com.commera.mobile.ui.features.webbridge

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.support.CommeraJson
import com.commera.mobile.core.support.lossyNonEmptyString
import com.commera.mobile.core.webbridge.DashboardRequests
import com.commera.mobile.core.webbridge.WebBridgeMessage
import com.commera.mobile.core.webbridge.WebBridgeParser
import com.commera.mobile.ui.components.CommeraLoadingView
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
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.concurrent.TimeUnit

private class AndroidDashboardBridge(
    private val requests: DashboardRequests?,
    private val apiClient: CommeraApiClient?,
    private val webViewProvider: () -> WebView?,
    private val currentUrlProvider: () -> String?,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val onBridgeMessage: (WebBridgeMessage) -> Unit,
    private val onDashboardReady: (Boolean) -> Unit,
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Volatile
    private var verifiedFlowHandshake: Pair<String, com.commera.mobile.core.webbridge.FlowHandshakeRequest>? = null

    @JavascriptInterface
    fun postMessage(rawJson: String) {
        val obj = CommeraJson.decodeObjectOrNull(rawJson)
        if (obj != null && obj.containsKey("dashboardReady")) {
            val ready = obj["dashboardReady"]?.toString()?.toBooleanStrictOrNull() == true
            scope.launch(Dispatchers.Main) { onDashboardReady(ready) }
            return
        }
        val msg = WebBridgeParser.parseJson(rawJson) ?: return
        scope.launch(Dispatchers.Main) { onBridgeMessage(msg) }
    }

    @JavascriptInterface
    fun callApi(callId: String, payloadJson: String) {
        val pageUrl = currentUrlProvider() ?: ""
        val activeRequests = requests
        val client = apiClient
        val payload = CommeraJson.decodeObjectOrNull(payloadJson)
        val proxyReq = if (activeRequests != null && payload != null) {
            activeRequests.apiRequest(pageUrl, payload)
        } else {
            null
        }
        if (proxyReq == null || client == null) {
            resolveJs(callId, null, "Invalid dashboard request.")
            return
        }

        scope.launch {
            val auth = client.authorizationHeaderValue()
            if (auth == null) {
                resolveJs(callId, null, "Your store session has expired.")
                return@launch
            }
            try {
                val reply = withContext(Dispatchers.IO) {
                    val reqBuilder = Request.Builder()
                        .url(proxyReq.url)
                        .header("Authorization", auth)
                    proxyReq.acceptHeader?.let { reqBuilder.header("Accept", it) }
                    val bodyBytes = proxyReq.bodyBytes
                    if (bodyBytes != null) {
                        val mt = proxyReq.contentTypeHeader?.toMediaTypeOrNull()
                        reqBuilder.method(proxyReq.method, bodyBytes.toRequestBody(mt))
                    } else {
                        reqBuilder.method(proxyReq.method, null)
                    }
                    httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                        val bytes = resp.body?.bytes() ?: ByteArray(0)
                        val contentType = resp.header("Content-Type") ?: "application/json"
                        JSONObject().apply {
                            put("status", resp.code)
                            put("headers", JSONObject().apply { put("Content-Type", contentType) })
                            put("body", Base64.getEncoder().encodeToString(bytes))
                        }.toString()
                    }
                }
                resolveJs(callId, reply, null)
            } catch (e: Exception) {
                resolveJs(callId, null, e.message ?: "Request failed.")
            }
        }
    }

    @JavascriptInterface
    fun flowHandshake(callId: String, origin: String) {
        val pageUrl = currentUrlProvider() ?: ""
        val activeRequests = requests
        val client = apiClient
        if (activeRequests == null || client == null || !activeRequests.isFlowPage(pageUrl)) {
            resolveJs(callId, null, "Invalid Flow page.")
            return
        }

        scope.launch {
            val auth = client.authorizationHeaderValue()
            if (auth == null) {
                resolveJs(callId, null, "Your store session has expired.")
                return@launch
            }
            try {
                val handshakeReq = activeRequests.flowHandshake(origin) ?: run {
                    val cached = verifiedFlowHandshake
                    if (cached != null && cached.first == origin) {
                        cached.second
                    } else {
                        val html = fetchText(activeRequests.flowBootUrl, auth)
                        val verified = activeRequests.flowHandshake(origin, bootHtml = html)
                            ?: error("Unverified Flow socket origin")
                        verifiedFlowHandshake = origin to verified
                        verified
                    }
                }
                val packet = fetchText(
                    url = handshakeReq.url,
                    authorization = auth,
                    originHeader = handshakeReq.originHeader,
                    siteNameHeader = handshakeReq.siteNameHeader,
                )
                if (!packet.startsWith("0{")) error("Unexpected Socket.IO handshake response")
                resolveJs(callId, JSONObject.quote(packet), null)
            } catch (_: Exception) {
                resolveJs(callId, null, "Flow connection failed.")
            }
        }
    }

    private suspend fun fetchText(
        url: String,
        authorization: String,
        originHeader: String? = null,
        siteNameHeader: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", authorization)
        originHeader?.let { builder.header("Origin", it) }
        siteNameHeader?.let { builder.header("X-Frappe-Site-Name", it) }
        httpClient.newCall(builder.build()).execute().use { resp ->
            if (resp.code != 200) error("HTTP ${resp.code}")
            resp.body?.string() ?: error("Empty response")
        }
    }

    private fun resolveJs(callId: String, jsonResultLiteral: String?, errorMessage: String?) {
        scope.launch(Dispatchers.Main) {
            val webView = webViewProvider() ?: return@launch
            val safeId = JSONObject.quote(callId)
            val script = if (errorMessage != null) {
                "window.__commeraResolve && window.__commeraResolve($safeId, null, ${JSONObject.quote(errorMessage)});"
            } else {
                "window.__commeraResolve && window.__commeraResolve($safeId, $jsonResultLiteral, null);"
            }
            webView.evaluateJavascript(script, null)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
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
    val scope = rememberCoroutineScope()
    val store = session.activeStore

    var navTitle by remember(destination.id) { mutableStateOf(destination.title) }
    var isLoading by remember(destination.id, session.webSessionVersion) { mutableStateOf(true) }
    var failure by remember(destination.id, session.webSessionVersion) { mutableStateOf<String?>(null) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2400)
            toastMessage = null
        }
    }

    val content: @Composable (Modifier) -> Unit = { boxModifier ->
        Box(modifier = boxModifier.background(colors.surface)) {
            if (failure != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(CommeraSpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Couldn't open ${destination.title}",
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = failure.orEmpty(),
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    Button(
                        onClick = {
                            failure = null
                            isLoading = true
                            reloadKey += 1
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.paper),
                    ) {
                        Text("Try Again")
                    }
                }
            } else {
                DashboardWebContainer(
                    destination = destination,
                    store = store,
                    reloadKey = "${session.webSessionVersion}:$reloadKey",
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

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        val label = if (destination == DashboardDestination.flow) "Loading Flow" else "Loading ${destination.title.lowercase()}"
                        CommeraLoadingView(title = label)
                    }
                }
            }

            ToastBanner(
                message = toastMessage,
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
                    .padding(innerPadding),
            )
        }
    } else {
        content(modifier.fillMaxSize())
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun DashboardWebContainer(
    destination: DashboardDestination,
    store: StoreAccount?,
    reloadKey: String,
    onMessage: (WebBridgeMessage) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onFailure: (String) -> Unit,
) {
    val session = LocalAppSession.current
    val scope = rememberCoroutineScope()
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf<String?>(null) }
    var loadedDemoKey by remember { mutableStateOf<String?>(null) }

    val isLiveDashboard = !destination.isBridgeDemo && store != null && !store.isDemo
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

    val bridge = remember(requests, apiClient, reloadKey) {
        AndroidDashboardBridge(
            requests = requests,
            apiClient = apiClient,
            webViewProvider = { webViewRef },
            currentUrlProvider = { currentUrl },
            scope = scope,
            onBridgeMessage = onMessage,
            onDashboardReady = { ready ->
                if (ready) onLoadingChanged(false) else onFailure("The dashboard didn't finish loading. Please try again.")
            },
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                addJavascriptInterface(bridge, WebBridgeParser.HANDLER_NAME)
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                        Log.d(
                            "CommeraWebView",
                            "${consoleMessage.messageLevel()}: ${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})",
                        )
                        return super.onConsoleMessage(consoleMessage)
                    }
                }
                webViewClient = object : WebViewClient() {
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
                                onFailure("Your store session has expired. Connect your store again to continue.")
                            }
                            return null
                        }
                        return try {
                            val req = Request.Builder()
                                .url(url)
                                .get()
                                .header("Authorization", auth)
                                .header("Accept", "text/html,application/xhtml+xml")
                                .build()
                            pageHttpClient.newCall(req).execute().use { resp ->
                                val location = resp.header("Location")
                                if (resp.code in 300..399 && location?.contains("/login") == true) {
                                    scope.launch(Dispatchers.Main) {
                                        onFailure("Your store session has expired. Connect your store again to continue.")
                                    }
                                    return@use null
                                }
                                val contentType = resp.header("Content-Type").orEmpty()
                                if (resp.code in 200..299 && contentType.contains("text/html", ignoreCase = true)) {
                                    val html = resp.body?.string().orEmpty()
                                    val patched = injectHeadScript(html, buildPreInjectScript(destination, isLive = true))
                                    val filteredHeaders = resp.headers.toMultimap()
                                        .filterKeys { key ->
                                            !key.equals("Set-Cookie", ignoreCase = true) &&
                                                !key.equals("Content-Length", ignoreCase = true) &&
                                                !key.equals("Content-Encoding", ignoreCase = true) &&
                                                !key.equals("Transfer-Encoding", ignoreCase = true)
                                        }
                                        .mapValues { (_, values) -> values.joinToString(", ") }
                                    WebResourceResponse(
                                        "text/html",
                                        "utf-8",
                                        resp.code,
                                        resp.message.ifEmpty { "OK" },
                                        filteredHeaders,
                                        ByteArrayInputStream(patched.toByteArray(Charsets.UTF_8)),
                                    )
                                } else {
                                    null
                                }
                            }
                        } catch (e: Exception) {
                            Log.w("CommeraWebView", "Document intercept fallback for $url: ${e.message}")
                            null
                        }
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        val url = request.url.toString()
                        val reqChecker = requests ?: return true
                        if (!reqChecker.isDashboard(url)) {
                            if (request.url.path == "/login") {
                                onFailure("Your session has expired. Connect your store again to continue.")
                            }
                            return true
                        }
                        if (request.method == "GET" && !request.requestHeaders.containsKey("Authorization")) {
                            scope.launch {
                                val auth = apiClient?.authorizationHeaderValue()
                                if (auth != null) {
                                    currentUrl = url
                                    view.loadUrl(url, mapOf("Authorization" to auth))
                                } else {
                                    onFailure("Connect your store again to continue.")
                                }
                            }
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        currentUrl = url
                        onLoadingChanged(true)
                        view.evaluateJavascript(buildPreInjectScript(destination, isLiveDashboard), null)
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        currentUrl = url
                        view.evaluateJavascript(buildPreInjectScript(destination, isLiveDashboard), null)
                        if (!isLiveDashboard) {
                            onLoadingChanged(false)
                        } else {
                            view.evaluateJavascript(READINESS_SCRIPT, null)
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse,
                    ) {
                        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                            onFailure("The store returned an error (HTTP ${errorResponse.statusCode}).")
                        }
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame) {
                            onFailure(error.description?.toString() ?: "Failed to load dashboard.")
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView,
                        detail: RenderProcessGoneDetail,
                    ): Boolean {
                        Log.e("CommeraWebView", "WebView render process gone (didCrash=${detail.didCrash()})")
                        webViewRef = null
                        scope.launch(Dispatchers.Main) {
                            onFailure("The web view renderer stopped unexpectedly. Tap Try Again.")
                        }
                        return true
                    }
                }
                webViewRef = this
            }
        },
        update = { webView ->
            webViewRef = webView
            if (destination.isBridgeDemo || store?.isDemo == true) {
                val demoKey = "${destination.id}:${store?.siteOrigin}:$reloadKey"
                if (loadedDemoKey != demoKey) {
                    loadedDemoKey = demoKey
                    webView.loadDataWithBaseURL(null, bridgeDemoHtml(destination, store), "text/html", "utf-8", null)
                }
            } else if (store != null && requests != null && apiClient != null) {
                val targetUrl = "${store.siteOrigin}${destination.path}"
                val liveKey = "$targetUrl:$reloadKey"
                if (currentUrl != targetUrl || loadedDemoKey != liveKey) {
                    loadedDemoKey = liveKey
                    currentUrl = targetUrl
                    scope.launch {
                        val auth = apiClient.authorizationHeaderValue()
                        if (auth != null) {
                            webView.loadUrl(targetUrl, mapOf("Authorization" to auth))
                        } else {
                            onFailure("Connect your store again to continue.")
                        }
                    }
                }
            }
        },
    )
}

private fun buildPreInjectScript(destination: DashboardDestination, isLive: Boolean): String {
    val promiseShim = """
        (() => {
          if (!window.__commeraCallbacks) {
            window.__commeraSeq = 0;
            window.__commeraCallbacks = {};
            window.__commeraResolve = (id, res, err) => {
              const entry = window.__commeraCallbacks[id];
              if (!entry) return;
              delete window.__commeraCallbacks[id];
              if (err) entry.reject(new Error(err)); else entry.resolve(res);
            };
          }
          const callNative = (fn, arg) => new Promise((resolve, reject) => {
            const id = 'c_' + (++window.__commeraSeq);
            window.__commeraCallbacks[id] = { resolve, reject };
            window.commeraBridge[fn](id, arg);
          });
          ${WebBridgeParser.injectedShimScript}
          if (${isLive}) {
            if (!window.__commeraFetchPatched) {
              window.__commeraFetchPatched = true;
              const origFetch = window.fetch.bind(window);
              window.fetch = async (input, init) => {
                const url = new URL(input instanceof Request ? input.url : input, document.baseURI);
                if (url.origin !== location.origin || !url.pathname.startsWith('/api/')) {
                  return origFetch(input, init);
                }
                const request = new Request(input, init);
                let body = null;
                if (request.method !== 'GET' && request.method !== 'HEAD') {
                  const blob = await request.blob();
                  body = await new Promise((resolve, reject) => {
                    const reader = new FileReader();
                    reader.onload = () => resolve(reader.result.split(',')[1]);
                    reader.onerror = () => reject(reader.error);
                    reader.readAsDataURL(blob);
                  });
                }
                const reply = await callNative('callApi', JSON.stringify({
                  url: request.url,
                  method: request.method,
                  body,
                  Accept: request.headers.get('accept'),
                  'Content-Type': request.headers.get('content-type')
                }));
                const bytes = reply.body ? Uint8Array.from(atob(reply.body), c => c.charCodeAt(0)) : null;
                const noBody = reply.status === 204 || reply.status === 304;
                return new Response(noBody ? null : bytes, { status: reply.status, headers: reply.headers });
              };
            }
            if (${destination == DashboardDestination.flow} && !window.__commeraFlowPatched) {
              window.__commeraFlowPatched = true;
              window.XMLHttpRequest = class extends XMLHttpRequest {
                #origin;
                #reply;
                open(method, target, ...args) {
                  const url = new URL(target, document.baseURI);
                  const q = url.searchParams;
                  const handshake = method === 'GET' && url.pathname === '/socket.io/' &&
                    url.hostname === location.hostname && url.protocol === location.protocol &&
                    q.get('EIO') === '4' && q.get('transport') === 'polling' && !q.has('sid');
                  this.#origin = handshake ? url.origin : null;
                  this.#reply = null;
                  super.open(method, target, ...args);
                }
                send(body) {
                  if (!this.#origin) return super.send(body);
                  const origin = this.#origin;
                  const finish = (status, text) => {
                    if (this.#origin !== origin) return;
                    this.#reply = { status, text };
                    this.dispatchEvent(new Event('readystatechange'));
                  };
                  callNative('flowHandshake', origin)
                    .then(text => finish(200, text), () => finish(0, ''));
                }
                abort() { this.#origin = null; super.abort(); }
                get readyState() { return this.#reply ? 4 : super.readyState; }
                get status() { return this.#reply?.status ?? super.status; }
                get responseText() { return this.#reply?.text ?? super.responseText; }
              };
            }
          }
        })();
    """.trimIndent()
    return promiseShim
}

private fun injectHeadScript(html: String, script: String): String {
    val scriptTag = "<script>$script</script>"
    val headMatch = Regex("<head(\\s[^>]*)?>", RegexOption.IGNORE_CASE).find(html)
    return if (headMatch != null) {
        val insertAt = headMatch.range.last + 1
        buildString(html.length + scriptTag.length + 2) {
            append(html, 0, insertAt)
            append('\n')
            append(scriptTag)
            append('\n')
            append(html, insertAt, html.length)
        }
    } else {
        "$scriptTag\n$html"
    }
}

private val READINESS_SCRIPT = """
    (() => {
      const app = document.getElementById('app');
      const report = ready => window.commeraBridge && window.commeraBridge.postMessage(JSON.stringify({ dashboardReady: ready }));
      const ready = () => !app || Boolean(app.innerText.trim()) || Boolean(app.querySelector('[data-flow]')) || Boolean(app.shadowRoot && app.shadowRoot.childElementCount > 0);
      if (ready()) return report(true);
      let done = false;
      const finish = ok => {
        if (done) return;
        done = true;
        observer.disconnect();
        clearInterval(poller);
        clearTimeout(timer);
        report(ok);
      };
      const observer = new MutationObserver(() => { if (ready()) finish(true); });
      observer.observe(app, { childList: true, subtree: true, characterData: true, attributes: true });
      const poller = setInterval(() => { if (ready()) finish(true); }, 150);
      const timer = setTimeout(() => finish(false), 30000);
    })();
""".trimIndent()

private fun bridgeDemoHtml(destination: DashboardDestination, store: StoreAccount?): String {
    val storeName = store?.storeName ?: "Commera"
    val host = store?.hostDisplay ?: ""
    return """
        <!doctype html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <style>
            :root { color-scheme: light dark; }
            body { margin: 0; padding: 20px; font-family: sans-serif; background: #f4f4f6; color: #191a1c; }
            @media (prefers-color-scheme: dark) {
              body { background: #101012; color: #fafafa; }
              .card { background: #1d1d1f !important; border-color: #343437 !important; }
              .sub { color: #b1b1b8 !important; }
            }
            .card { background: #ffffff; border: 1px solid #e9e9eb; border-radius: 18px; padding: 18px; margin-bottom: 14px; }
            h2 { margin: 0 0 6px; font-size: 20px; }
            .sub { margin: 0 0 14px; color: #696a70; font-size: 14px; }
            button {
              display: block; width: 100%; min-height: 46px; margin: 8px 0; padding: 12px 14px;
              border: 0; border-radius: 12px; font-size: 16px; font-weight: 600;
              background: #ef6c13; color: #ffffff;
            }
            button.secondary { background: #fff0e4; color: #c45108; }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>${destination.title}</h2>
            <p class="sub">$storeName · $host${destination.path}</p>
            <p class="sub">Embedded dashboard &amp; plugin WebView with <code>window.commeraMobile</code> bridge active.</p>
          </div>
          <div class="card">
            <h2>Test native JS bridge</h2>
            <p class="sub">Each button sends a message to Jetpack Compose through <code>commeraBridge</code>.</p>
            <button onclick="window.commeraMobile.setTitle('Summer Sale · Live')">Update native title</button>
            <button class="secondary" onclick="window.commeraMobile.toast('Saved from embedded dashboard')">Show native toast</button>
            <button class="secondary" onclick="window.commeraMobile.openScanner('scan_demo_1')">Request barcode scanner</button>
            <button class="secondary" onclick="window.commeraMobile.back()">Navigate back</button>
          </div>
        </body>
        </html>
    """.trimIndent()
}
