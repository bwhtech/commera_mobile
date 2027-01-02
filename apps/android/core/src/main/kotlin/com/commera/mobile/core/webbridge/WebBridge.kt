package com.commera.mobile.core.webbridge

import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.support.CommeraJson
import com.commera.mobile.core.support.lossyInt
import com.commera.mobile.core.support.lossyNonEmptyString
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Base64

data class DashboardApiProxyRequest(
    val url: String,
    val method: String,
    val bodyBytes: ByteArray?,
    val acceptHeader: String?,
    val contentTypeHeader: String?,
)

data class FlowHandshakeRequest(
    val url: String,
    val originHeader: String,
    val siteNameHeader: String?,
)

/**
 * Only the store's dashboard (`/commera` paths) and Flow (`/flow` paths) can ask native code
 * to authenticate same-origin API requests or Engine.IO handshakes.
 */
class DashboardRequests(siteUrl: String) {
    private val configuration = CommeraClientConfiguration(siteUrl)

    val flowBootUrl: String = "${configuration.siteOrigin}/flow"

    fun isDashboard(url: String): Boolean {
        if (!isStoreUrl(url)) return false
        val path = url.toHttpUrlOrNull()?.encodedPath ?: return false
        return path == "/commera" || path.startsWith("/commera/") || isFlowPath(path)
    }

    fun isFlowPage(url: String): Boolean {
        if (!isStoreUrl(url)) return false
        val path = url.toHttpUrlOrNull()?.encodedPath ?: return false
        return isFlowPath(path)
    }

    fun apiRequest(pageUrl: String, message: JsonObject): DashboardApiProxyRequest? {
        if (!isDashboard(pageUrl)) return null
        val target = message.lossyNonEmptyString("url") ?: return null
        if (!isStoreUrl(target)) return null
        val targetParsed = target.toHttpUrlOrNull() ?: return null
        if (!targetParsed.encodedPath.startsWith("/api/")) return null

        val method = message.lossyNonEmptyString("method") ?: return null
        if (method !in ALLOWED_METHODS) return null

        val bodyElement = message["body"]
        val bodyBytes = when {
            bodyElement == null || bodyElement is JsonNull -> null
            bodyElement is JsonPrimitive && bodyElement.isString -> {
                if (method == "GET" || method == "HEAD") return null
                runCatching { Base64.getDecoder().decode(bodyElement.content) }.getOrNull() ?: return null
            }
            else -> return null
        }

        return DashboardApiProxyRequest(
            url = targetParsed.toString(),
            method = method,
            bodyBytes = bodyBytes,
            acceptHeader = message.lossyNonEmptyString("Accept"),
            contentTypeHeader = message.lossyNonEmptyString("Content-Type"),
        )
    }

    fun flowHandshake(origin: String, bootHtml: String? = null): FlowHandshakeRequest? {
        val baseParsed = configuration.baseHttpUrl ?: return null
        val originParsed = origin.toHttpUrlOrNull() ?: return null
        if (originParsed.username.isNotEmpty() || originParsed.password.isNotEmpty()) return null
        val expectedCanonical = configuration.siteOrigin

        var siteName: String? = null
        val originCanonical = CommeraClientConfiguration.canonicalOrigin(originParsed) ?: return null
        if (!origin.equals(originCanonical, ignoreCase = true)) return null

        if (originCanonical != expectedCanonical) {
            // Separate socket port must match `const boot = {...};` from authenticated /flow HTML.
            val baseAuthority = configuration.baseUrl.trim().substringAfter("://", "").substringBefore("/")
            val hasExplicitBasePort = (baseParsed.port != 80 && baseParsed.port != 443) ||
                baseAuthority.contains(":${baseParsed.port}")
            if (!hasExplicitBasePort || bootHtml == null) return null
            val boot = parseBoot(bootHtml) ?: return null
            if (boot.port !in 1..65535) return null
            if (!originParsed.scheme.equals(baseParsed.scheme, ignoreCase = true) ||
                !originParsed.host.equals(baseParsed.host, ignoreCase = true) ||
                originParsed.port != boot.port
            ) {
                return null
            }
            siteName = boot.siteName
        }

        return FlowHandshakeRequest(
            url = "$originCanonical/socket.io/?EIO=4&transport=polling&b64=1",
            originHeader = expectedCanonical,
            siteNameHeader = siteName,
        )
    }

    private fun isFlowPath(path: String): Boolean =
        path == "/flow" || path.startsWith("/flow/")

    private fun isStoreUrl(rawUrl: String): Boolean {
        val afterScheme = rawUrl.trim().substringAfter("://", "")
        if (afterScheme.contains('/')) {
            val rawPath = afterScheme.substringAfter('/').substringBefore('?').substringBefore('#')
            if (rawPath.contains('\\') || rawPath.split('/').any { it == ".." }) return false
        }
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        val scheme = parsed.scheme.lowercase()
        if (scheme != "https" && scheme != "http") return false
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return false
        if (!configuration.matchesOrigin(parsed)) return false
        val path = parsed.encodedPath
        if (path.contains('\\') || path.split('/').any { it == ".." }) return false
        if (parsed.pathSegments.any { it == ".." || it.contains('/') || it.contains('\\') }) return false
        return true
    }

    private data class BootInfo(val siteName: String, val port: Int)

    private fun parseBoot(html: String): BootInfo? {
        val prefix = "const boot = "
        val line = html.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith(prefix) && it.endsWith(";") }
            ?: return null
        val jsonText = line.removePrefix(prefix).removeSuffix(";")
        val obj = CommeraJson.decodeObjectOrNull(jsonText) ?: return null
        val siteName = obj.lossyNonEmptyString("site_name") ?: return null
        val port = obj.lossyInt("socketio_port", 0)
        return BootInfo(siteName = siteName, port = port)
    }

    companion object {
        private val ALLOWED_METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD")
    }
}

sealed interface WebBridgeMessage {
    data class SetTitle(val text: String) : WebBridgeMessage
    data class ShowToast(val message: String) : WebBridgeMessage
    data object NavigateBack : WebBridgeMessage
    data class OpenScanner(val callbackId: String?) : WebBridgeMessage
}

@Serializable
data class WebBridgeEnvelope(
    val messages: List<RawWebBridgeMessage> = emptyList(),
)

@Serializable
data class RawWebBridgeMessage(
    val type: String,
    val payload: JsonObject = JsonObject(emptyMap()),
)

object WebBridgeParser {
    const val HANDLER_NAME = "commeraBridge"

    fun parse(raw: RawWebBridgeMessage): WebBridgeMessage? {
        val payload = raw.payload
        return when (raw.type) {
            "title" -> payload.lossyNonEmptyString("text")?.let { WebBridgeMessage.SetTitle(it) }
            "toast" -> payload.lossyNonEmptyString("message")?.let { WebBridgeMessage.ShowToast(it) }
            "back" -> WebBridgeMessage.NavigateBack
            "scanner" -> WebBridgeMessage.OpenScanner(payload.lossyNonEmptyString("callback_id"))
            else -> null
        }
    }

    fun parseJson(rawJson: String): WebBridgeMessage? {
        val raw = runCatching { CommeraJson.codec.decodeFromString<RawWebBridgeMessage>(rawJson) }.getOrNull()
            ?: return null
        return parse(raw)
    }

    fun shimScript(pageKey: String): String = """
        (() => {
          if (window.commeraMobile) return;
          const post = (type, payload) => {
            if (window.commeraBridge && typeof window.commeraBridge.postMessage === 'function') {
              window.commeraBridge.postMessage('$pageKey', JSON.stringify({ type, payload: payload || {} }));
            }
          };
          window.commeraMobile = Object.freeze({
            isNative: true,
            platform: 'android',
            setTitle: (text) => post('title', { text: String(text || '') }),
            toast: (message) => post('toast', { message: String(message || '') }),
            back: () => post('back', {}),
            openScanner: (callbackId = null) => post('scanner', callbackId ? { callback_id: String(callbackId) } : {})
          });
        })();
    """.trimIndent()
}
