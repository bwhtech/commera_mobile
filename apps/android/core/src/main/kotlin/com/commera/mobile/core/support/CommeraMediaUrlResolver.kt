package com.commera.mobile.core.support

import com.commera.mobile.core.networking.CommeraClientConfiguration
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

/**
 * Resolves Frappe relative file paths (`/files/...`, `/private/files/...`), protocol-relative URLs,
 * or absolute URLs against a store base URL, and checks exact origin boundaries for media auth.
 */
class CommeraMediaUrlResolver(baseUrl: String) {
    private val configuration = CommeraClientConfiguration(baseUrl)
    private val normalizedBase = configuration.baseHttpUrl

    fun resolve(path: String?): String? {
        val trimmed = path?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = trimmed.lowercase()

        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return trimmed.toHttpUrlOrNull()?.toString() ?: encodeUrlSafely(trimmed)
        }

        if (trimmed.startsWith("//")) {
            val scheme = normalizedBase?.scheme ?: "https"
            return resolve("$scheme:$trimmed")
        }

        val base = normalizedBase ?: return null
        val relativePath = trimmed.trimStart('/')
        val resolved = base.resolve("/$relativePath")
        if (resolved != null) return resolved.toString()

        val encoded = encodePath(relativePath)
        return base.resolve("/$encoded")?.toString()
    }

    fun isSameOrigin(url: String): Boolean = configuration.matchesOrigin(url)

    private fun encodePath(rawPath: String): String =
        rawPath.split("/").joinToString("/") { segment ->
            URI(null, null, segment, null).rawPath
        }

    private fun encodeUrlSafely(raw: String): String? =
        runCatching {
            val parsed = URI(raw.replace(" ", "%20"))
            parsed.toASCIIString()
        }.getOrNull()
}
