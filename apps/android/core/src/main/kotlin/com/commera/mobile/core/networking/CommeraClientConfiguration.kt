package com.commera.mobile.core.networking

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Canonicalized store origin (`scheme://host[:port]`) used to scope Bearer/token credentials strictly
 * to the configured Frappe site without leaking headers across schemes, hosts, or ports.
 */
data class CommeraClientConfiguration(
    val baseUrl: String,
) {
    val baseHttpUrl: HttpUrl? = baseUrl.trim().trimEnd('/').toHttpUrlOrNull()

    val siteOrigin: String = canonicalOrigin(baseHttpUrl) ?: baseUrl.trim().trimEnd('/').lowercase()

    fun matchesOrigin(targetUrl: String): Boolean {
        val target = targetUrl.toHttpUrlOrNull() ?: return false
        return matchesOrigin(target)
    }

    fun matchesOrigin(target: HttpUrl): Boolean {
        val expected = baseHttpUrl ?: return false
        return expected.scheme.equals(target.scheme, ignoreCase = true) &&
            expected.host.equals(target.host, ignoreCase = true) &&
            expected.port == target.port
    }

    companion object {
        fun canonicalOrigin(url: HttpUrl?): String? {
            if (url == null) return null
            val scheme = url.scheme.lowercase()
            val host = url.host.lowercase()
            val isDefaultPort = (scheme == "https" && url.port == 443) || (scheme == "http" && url.port == 80)
            return if (isDefaultPort) "$scheme://$host" else "$scheme://$host:${url.port}"
        }
    }
}
