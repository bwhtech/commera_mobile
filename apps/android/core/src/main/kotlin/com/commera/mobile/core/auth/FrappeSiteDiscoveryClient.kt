package com.commera.mobile.core.auth

import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.support.CommeraJson
import com.commera.mobile.core.support.lossyNonEmptyString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class SiteDiscoveryResult(
    val siteUrl: String,
    val siteOrigin: String,
    val hostDisplay: String,
    val discoveredClientId: String? = null,
    val discoveredStoreName: String? = null,
)

sealed class SiteDiscoveryException(message: String) : Exception(message) {
    data object InvalidUrl : SiteDiscoveryException("Invalid store URL.")
    data class Unreachable(val detail: String) : SiteDiscoveryException("Could not reach site: $detail")
    data class ServerError(val statusCode: Int) : SiteDiscoveryException("Site answered HTTP $statusCode.")
}

/**
 * Normalizes user-entered store URLs and probes Frappe reachability and optional OAuth client discovery.
 */
class FrappeSiteDiscoveryClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun discover(rawInput: String): SiteDiscoveryResult = withContext(Dispatchers.IO) {
        val siteUrl = normalizeSiteUrl(rawInput)
        val config = CommeraClientConfiguration(siteUrl)
        val parsed = siteUrl.toHttpUrlOrNull() ?: throw SiteDiscoveryException.InvalidUrl
        val isDefaultPort = (parsed.scheme == "https" && parsed.port == 443) || (parsed.scheme == "http" && parsed.port == 80)
        val hostDisplay = if (isDefaultPort) parsed.host else "${parsed.host}:${parsed.port}"

        val discoveryPaths = listOf(
            "/api/v2/method/commera.api.admin.mobile.get_client_id",
            "/api/method/commera.api.mobile.get_client_id",
        )

        var sawReachableResponse = false
        for (path in discoveryPaths) {
            val request = Request.Builder()
                .url("$siteUrl$path")
                .get()
                .header("Accept", "application/json")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.code in 200..299) {
                        val (clientId, storeName) = extractDiscoveryFields(body)
                        return@withContext SiteDiscoveryResult(
                            siteUrl = siteUrl,
                            siteOrigin = config.siteOrigin,
                            hostDisplay = hostDisplay,
                            discoveredClientId = clientId,
                            discoveredStoreName = storeName,
                        )
                    }
                    if (response.code >= 500) {
                        throw SiteDiscoveryException.ServerError(response.code)
                    }
                    // 401/403/404 confirms the Frappe host is reachable even without mobile discovery installed.
                    sawReachableResponse = true
                }
            } catch (e: SiteDiscoveryException) {
                throw e
            } catch (e: Exception) {
                throw SiteDiscoveryException.Unreachable(e.message ?: "Connection failed")
            }
        }

        if (sawReachableResponse) {
            return@withContext SiteDiscoveryResult(
                siteUrl = siteUrl,
                siteOrigin = config.siteOrigin,
                hostDisplay = hostDisplay,
            )
        }

        val pingRequest = Request.Builder()
            .url("$siteUrl/api/method/ping")
            .get()
            .build()
        try {
            client.newCall(pingRequest).execute().use { response ->
                if (response.code >= 500) {
                    throw SiteDiscoveryException.ServerError(response.code)
                }
                SiteDiscoveryResult(
                    siteUrl = siteUrl,
                    siteOrigin = config.siteOrigin,
                    hostDisplay = hostDisplay,
                )
            }
        } catch (e: SiteDiscoveryException) {
            throw e
        } catch (e: Exception) {
            throw SiteDiscoveryException.Unreachable(e.message ?: "Connection failed")
        }
    }

    companion object {
        fun normalizeSiteUrl(rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) throw SiteDiscoveryException.InvalidUrl

            val withScheme = if (trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }

            val parsed = withScheme.toHttpUrlOrNull() ?: throw SiteDiscoveryException.InvalidUrl
            val scheme = parsed.scheme.lowercase()
            if (scheme != "https" && scheme != "http") throw SiteDiscoveryException.InvalidUrl
            val host = parsed.host.lowercase()
            if (host.isEmpty()) throw SiteDiscoveryException.InvalidUrl

            val isDefaultPort = (scheme == "https" && parsed.port == 443) || (scheme == "http" && parsed.port == 80)
            return if (isDefaultPort) "$scheme://$host" else "$scheme://$host:${parsed.port}"
        }

        fun extractDiscoveryFields(rawJson: String): Pair<String?, String?> {
            val root = CommeraJson.decodeObjectOrNull(rawJson) ?: return null to null
            val body = (root["data"] as? JsonObject)
                ?: (root["message"] as? JsonObject)
                ?: root
            val clientId = body.lossyNonEmptyString("client_id")
            val storeName = body.lossyNonEmptyString("store_name") ?: body.lossyNonEmptyString("app_name")
            return clientId to storeName
        }
    }
}
