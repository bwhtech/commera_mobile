package com.commera.mobile.core.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@Serializable
data class OAuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Int,
    val scope: String? = null,
)

@Serializable
data class StoredOAuthTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val issuedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
) {
    fun isExpired(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        nowEpochMs >= expiresAtEpochMs

    fun shouldProactivelyRefresh(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        val lifetime = expiresAtEpochMs - issuedAtEpochMs
        if (lifetime <= 0) return true
        val refreshThreshold = issuedAtEpochMs + (lifetime * PROACTIVE_REFRESH_FRACTION).toLong()
        return nowEpochMs >= refreshThreshold
    }

    companion object {
        const val PROACTIVE_REFRESH_FRACTION = 0.8

        fun fromResponse(
            response: OAuthTokenResponse,
            previous: StoredOAuthTokens? = null,
            nowEpochMs: Long = System.currentTimeMillis(),
        ): StoredOAuthTokens = StoredOAuthTokens(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken?.takeIf { it.isNotEmpty() } ?: previous?.refreshToken,
            issuedAtEpochMs = nowEpochMs,
            expiresAtEpochMs = nowEpochMs + response.expiresIn.toLong() * 1000L,
        )
    }
}

@Serializable
sealed interface SiteCredential {
    val authorizationHeaderValue: String

    @Serializable
    @SerialName("oauth")
    data class OAuth(val tokens: StoredOAuthTokens) : SiteCredential {
        override val authorizationHeaderValue: String
            get() = "Bearer ${tokens.accessToken}"
    }

    @Serializable
    @SerialName("api_token")
    data class ApiToken(
        val apiKey: String,
        val apiSecret: String,
    ) : SiteCredential {
        override val authorizationHeaderValue: String
            get() = "token $apiKey:$apiSecret"
    }
}

sealed interface OAuthCallbackResult {
    data class Authorized(val code: String) : OAuthCallbackResult
    data class Denied(val error: String, val description: String?) : OAuthCallbackResult
    data object InvalidCallback : OAuthCallbackResult
    data object StateMismatch : OAuthCallbackResult
    data object MissingCode : OAuthCallbackResult

    companion object {
        fun parse(
            callbackUrl: String,
            expectedRedirectUri: String,
            expectedState: String,
        ): OAuthCallbackResult {
            val withoutFragment = callbackUrl.substringBefore('#')
            val baseCallback = withoutFragment.substringBefore('?').trimEnd('/')
            val normalizedExpected = expectedRedirectUri.trimEnd('/')
            if (!baseCallback.equals(normalizedExpected, ignoreCase = true)) {
                return InvalidCallback
            }

            val query = runCatching { URI(withoutFragment).rawQuery }.getOrNull() ?: ""
            val params = parseQueryParams(query)
            val state = params["state"]

            val error = params["error"]?.takeIf { it.isNotEmpty() }
            if (error != null) {
                // Frappe may omit `state` on consent denial; reject only if a different state was returned.
                if (state != null && state != expectedState) {
                    return StateMismatch
                }
                return Denied(error = error, description = params["error_description"])
            }

            if (state != expectedState) {
                return StateMismatch
            }

            val code = params["code"]?.takeIf { it.isNotEmpty() } ?: return MissingCode
            return Authorized(code)
        }

        private fun parseQueryParams(rawQuery: String): Map<String, String> {
            if (rawQuery.isBlank()) return emptyMap()
            return rawQuery.split("&")
                .mapNotNull { pair ->
                    if (pair.isEmpty()) return@mapNotNull null
                    val idx = pair.indexOf('=')
                    val key = if (idx >= 0) pair.substring(0, idx) else pair
                    val value = if (idx >= 0) pair.substring(idx + 1) else ""
                    decodeComponent(key) to decodeComponent(value)
                }
                .toMap()
        }

        private fun decodeComponent(value: String): String =
            URLDecoder.decode(value, StandardCharsets.UTF_8)
    }
}

sealed class OAuthExchangeException(message: String) : Exception(message) {
    data class Rejected(val reason: String) : OAuthExchangeException(reason)
    data class Transient(val statusCode: Int?) :
        OAuthExchangeException(
            if (statusCode != null) "Transient server error (HTTP $statusCode)"
            else "Network error during OAuth exchange",
        )
}
