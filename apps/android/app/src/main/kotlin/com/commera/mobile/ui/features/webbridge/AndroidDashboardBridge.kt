package com.commera.mobile.ui.features.webbridge

import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceResponse
import android.webkit.WebView
import com.commera.mobile.core.networking.CommeraApiClient
import com.commera.mobile.core.networking.sentOnce
import com.commera.mobile.core.support.CommeraJson
import com.commera.mobile.core.webbridge.DashboardApiProxyRequest
import com.commera.mobile.core.webbridge.DashboardRequests
import com.commera.mobile.core.webbridge.FlowHandshakeRequest
import com.commera.mobile.core.webbridge.WebBridgeMessage
import com.commera.mobile.core.webbridge.WebBridgeParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Native WebView bridge executing origin-validated `/api/` proxy fetches and Flow Engine.IO
 * handshakes so Frappe Bearer/API credentials remain strictly in Kotlin rather than page JS.
 */
internal class AndroidDashboardBridge(
    private val requests: DashboardRequests?,
    private val apiClient: CommeraApiClient?,
    private val webViewProvider: () -> WebView?,
    private val fallbackUrlProvider: () -> String?,
    private val scope: CoroutineScope,
    private val onBridgeMessage: (WebBridgeMessage) -> Unit,
    private val onDashboardReady: (Boolean) -> Unit,
) {
    /** Only the page that was handed this key may use the bridge. */
    val pageKey: String = UUID.randomUUID().toString()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    @Volatile
    private var verifiedFlowHandshake: Pair<String, FlowHandshakeRequest>? = null

    @JavascriptInterface
    fun postMessage(key: String, rawJson: String) {
        if (key != pageKey) return
        val obj = CommeraJson.decodeObjectOrNull(rawJson)
        if (requests != null && obj != null && obj.containsKey("dashboardReady")) {
            val ready = obj["dashboardReady"]?.toString()?.toBooleanStrictOrNull() == true
            scope.launch(Dispatchers.Main) { onDashboardReady(ready) }
            return
        }
        val msg = WebBridgeParser.parseJson(rawJson) ?: return
        scope.launch(Dispatchers.Main) { onBridgeMessage(msg) }
    }

    @JavascriptInterface
    fun callApi(key: String, callId: String, payloadJson: String) {
        if (key != pageKey) return
        val activeRequests = requests
        val client = apiClient
        val payload = CommeraJson.decodeObjectOrNull(payloadJson)
        if (activeRequests == null || client == null || payload == null) {
            resolveJs(callId, null, "Invalid dashboard request.")
            return
        }

        scope.launch(Dispatchers.Main) {
            // Reading webView.url on Main ensures authoritative origin enforcement without off-thread UI access.
            val pageUrl = webViewProvider()?.url ?: fallbackUrlProvider().orEmpty()
            val proxyReq = activeRequests.apiRequest(pageUrl, payload)
            if (proxyReq == null) {
                resolveJs(callId, null, "Invalid dashboard request.")
                return@launch
            }
            val auth = client.authorizationHeaderValue()
            if (auth == null) {
                resolveJs(callId, null, "Your store session has expired.")
                return@launch
            }
            try {
                val reply = withContext(Dispatchers.IO) {
                    val okHttpReq = buildProxyOkHttpRequest(proxyReq, auth)
                    httpClient.newCall(okHttpReq).execute().use { resp ->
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
    fun flowHandshake(key: String, callId: String, origin: String) {
        if (key != pageKey) return
        val activeRequests = requests
        val client = apiClient
        if (activeRequests == null || client == null) {
            resolveJs(callId, null, "Invalid Flow page.")
            return
        }

        scope.launch(Dispatchers.Main) {
            val pageUrl = webViewProvider()?.url ?: fallbackUrlProvider().orEmpty()
            if (!activeRequests.isFlowPage(pageUrl)) {
                resolveJs(callId, null, "Invalid Flow page.")
                return@launch
            }
            val auth = client.authorizationHeaderValue()
            if (auth == null) {
                resolveJs(callId, null, "Your store session has expired.")
                return@launch
            }
            try {
                val packet = withContext(Dispatchers.IO) {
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
                    fetchText(
                        url = handshakeReq.url,
                        authorization = auth,
                        originHeader = handshakeReq.originHeader,
                        siteNameHeader = handshakeReq.siteNameHeader,
                    )
                }
                if (!packet.startsWith("0{")) error("Unexpected Socket.IO handshake response")
                resolveJs(callId, JSONObject.quote(packet), null)
            } catch (_: Exception) {
                resolveJs(callId, null, "Flow connection failed.")
            }
        }
    }

    private fun fetchText(
        url: String,
        authorization: String,
        originHeader: String? = null,
        siteNameHeader: String? = null,
    ): String {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("Authorization", authorization)
        originHeader?.let { builder.header("Origin", it) }
        siteNameHeader?.let { builder.header("X-Frappe-Site-Name", it) }
        return httpClient.newCall(builder.build()).execute().use { resp ->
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

    companion object {
        private const val TAG = "CommeraWebView"

        internal fun buildProxyOkHttpRequest(
            proxyReq: DashboardApiProxyRequest,
            authorization: String,
        ): Request {
            val method = proxyReq.method.uppercase()
            val mediaType = proxyReq.contentTypeHeader?.toMediaTypeOrNull()
            val bodyBytes = proxyReq.bodyBytes
            val requestBody = when {
                bodyBytes != null -> bodyBytes.toRequestBody(mediaType)
                method == "POST" || method == "PUT" || method == "PATCH" -> ByteArray(0).toRequestBody(mediaType)
                else -> null
            }
            val builder = Request.Builder()
                .url(proxyReq.url)
                .header("Authorization", authorization)
                .method(method, requestBody?.sentOnce())
            proxyReq.acceptHeader?.let { builder.header("Accept", it) }
            return builder.build()
        }

        internal fun interceptMainFrameDocument(
            url: String,
            requests: DashboardRequests,
            authorization: String,
            isFlowDestination: Boolean,
            pageKey: String,
            httpClient: OkHttpClient,
            onFailure: (String) -> Unit,
        ): WebResourceResponse? {
            if (!requests.isDashboard(url)) return null
            return try {
                var targetUrl = url
                for (hop in 0..2) {
                    val req = Request.Builder()
                        .url(targetUrl)
                        .get()
                        .header("Authorization", authorization)
                        .header("Accept", "text/html,application/xhtml+xml")
                        .build()
                    val result = httpClient.newCall(req).execute().use { resp ->
                        val location = resp.header("Location")
                        if (resp.code in 300..399) {
                            val resolved = location?.let { resp.request.url.resolve(it)?.toString() }
                            val resolvedPath = resolved?.toHttpUrlOrNull()?.encodedPath
                            when {
                                resolved == null -> InterceptOutcome.Response(emptyHtmlResponse(403, "Forbidden"))
                                resolvedPath == "/login" || resolvedPath?.startsWith("/login/") == true -> {
                                    onFailure("Your store session has expired. Connect your store again to continue.")
                                    InterceptOutcome.Response(emptyHtmlResponse(401, "Unauthorized"))
                                }
                                !isFlowDestination && requests.isFlowPage(resolved) -> InterceptOutcome.Response(emptyHtmlResponse(403, "Forbidden"))
                                hop < 2 && requests.isDashboard(resolved) -> InterceptOutcome.FollowRedirect(resolved)
                                else -> InterceptOutcome.Response(emptyHtmlResponse(403, "Forbidden"))
                            }
                        } else if (resp.code >= 400) {
                            onFailure("The store returned an error (HTTP ${resp.code}).")
                            InterceptOutcome.Response(
                                emptyHtmlResponse(resp.code, resp.message.ifBlank { "Error" }),
                            )
                        } else {
                            val contentType = resp.header("Content-Type").orEmpty()
                            if (resp.code in 200..299 && contentType.contains("text/html", ignoreCase = true)) {
                                val html = resp.body?.string().orEmpty()
                                    .replace(Regex("<script[^>]*flow_launcher[^>]*></script>"), "")
                                val patched = DashboardWebScripts.injectHeadScript(
                                    html,
                                    DashboardWebScripts.buildPreInjectScript(
                                        isFlowDestination = isFlowDestination,
                                        isLive = true,
                                        pageKey = pageKey,
                                    ),
                                )
                                val filteredHeaders = resp.headers.toMultimap()
                                    .filterKeys { key ->
                                        !key.equals("Set-Cookie", ignoreCase = true) &&
                                            !key.equals("Content-Length", ignoreCase = true) &&
                                            !key.equals("Content-Encoding", ignoreCase = true) &&
                                            !key.equals("Transfer-Encoding", ignoreCase = true)
                                    }
                                    .mapValues { (_, values) -> values.joinToString(", ") }
                                InterceptOutcome.Response(
                                    WebResourceResponse(
                                        "text/html",
                                        "utf-8",
                                        resp.code,
                                        resp.message.ifBlank { "OK" },
                                        filteredHeaders,
                                        ByteArrayInputStream(patched.toByteArray(Charsets.UTF_8)),
                                    ),
                                )
                            } else {
                                InterceptOutcome.Response(null)
                            }
                        }
                    }
                    when (result) {
                        is InterceptOutcome.FollowRedirect -> targetUrl = result.url
                        is InterceptOutcome.Response -> return result.value
                    }
                }
                emptyHtmlResponse(403, "Forbidden")
            } catch (e: Exception) {
                Log.w(TAG, "Document intercept fallback for $url: ${e.message}")
                null
            }
        }

        internal fun emptyHtmlResponse(statusCode: Int, reasonPhrase: String): WebResourceResponse =
            WebResourceResponse(
                "text/html",
                "utf-8",
                statusCode,
                reasonPhrase.ifBlank { "Error" },
                emptyMap(),
                ByteArrayInputStream(ByteArray(0)),
            )

        private sealed interface InterceptOutcome {
            data class FollowRedirect(val url: String) : InterceptOutcome
            data class Response(val value: WebResourceResponse?) : InterceptOutcome
        }
    }
}
