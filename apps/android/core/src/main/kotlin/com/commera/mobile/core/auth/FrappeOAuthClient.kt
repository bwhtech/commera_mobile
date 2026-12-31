package com.commera.mobile.core.auth

import com.commera.mobile.core.networking.CommeraClientConfiguration
import com.commera.mobile.core.support.CommeraJson
import com.commera.mobile.core.support.lossyNonEmptyString
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Headless Frappe OAuth 2 + PKCE client supporting authorization code exchange,
 * proactive refresh at 80% token lifetime, single-401 refresh, and local-first sign-out.
 */
class FrappeOAuthClient(
    private val transport: OAuthHttpTransport = OkHttpOAuthTransport(),
    private val tokenStore: TokenStore,
    private val nowEpochMs: () -> Long = { System.currentTimeMillis() },
) {
    suspend fun exchangeAuthorizationCode(
        code: String,
        codeVerifier: String,
        configuration: FrappeOAuthConfiguration,
    ): StoredOAuthTokens {
        val fields = listOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "client_id" to configuration.clientId,
            "redirect_uri" to configuration.redirectUri,
            "code_verifier" to codeVerifier,
        )
        val tokens = performTokenExchange(fields = fields, previous = null, configuration = configuration)
        val origin = CommeraClientConfiguration(configuration.siteUrl).siteOrigin
        tokenStore.save(tokens, origin)
        return tokens
    }

    /** Refreshes stored tokens. Preserves tokens on transient 5xx/network errors; clears on 4xx rejection. */
    suspend fun refreshTokens(configuration: FrappeOAuthConfiguration): StoredOAuthTokens =
        refreshMutex.withLock {
            val origin = CommeraClientConfiguration(configuration.siteUrl).siteOrigin
            val existing = tokenStore.tokens(origin)
                ?: throw OAuthExchangeException.Rejected("Missing stored tokens")
            val refreshToken = existing.refreshToken?.takeIf { it.isNotEmpty() }
                ?: throw OAuthExchangeException.Rejected("Missing refresh token")

            val fields = listOf(
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken,
                "client_id" to configuration.clientId,
            )

            val updated = try {
                performTokenExchange(fields = fields, previous = existing, configuration = configuration)
            } catch (rejected: OAuthExchangeException.Rejected) {
                if (tokenStore.tokens(origin) == existing) tokenStore.removeTokens(origin)
                throw rejected
            }
            if (tokenStore.tokens(origin) != existing) throw OAuthExchangeException.Rejected("Signed out")
            tokenStore.save(updated, origin)
            updated
        }

    suspend fun validAccessToken(configuration: FrappeOAuthConfiguration): String {
        val origin = CommeraClientConfiguration(configuration.siteUrl).siteOrigin
        val current = tokenStore.tokens(origin)
            ?: throw OAuthExchangeException.Rejected("Not signed in")

        val now = nowEpochMs()
        if (current.shouldProactivelyRefresh(now)) {
            return try {
                refreshTokens(configuration).accessToken
            } catch (transient: OAuthExchangeException.Transient) {
                if (!current.isExpired(now)) {
                    current.accessToken
                } else {
                    throw transient
                }
            }
        }
        return current.accessToken
    }

    /** Wipes local stored credentials first so unreachable sites never block sign-out, then revokes best-effort. */
    suspend fun signOut(configuration: FrappeOAuthConfiguration) {
        val origin = CommeraClientConfiguration(configuration.siteUrl).siteOrigin
        val existing = runCatching { tokenStore.tokens(origin) }.getOrNull()
        runCatching { tokenStore.removeTokens(origin) }

        if (existing == null) return

        existing.refreshToken?.takeIf { it.isNotEmpty() }?.let { refreshToken ->
            runCatching {
                transport.postForm(
                    url = configuration.revokeEndpointUrl,
                    fields = listOf(
                        "token" to refreshToken,
                        "token_type_hint" to "refresh_token",
                    ),
                )
            }
        }

        runCatching {
            transport.postForm(
                url = configuration.revokeEndpointUrl,
                fields = listOf(
                    "token" to existing.accessToken,
                    "token_type_hint" to "access_token",
                ),
            )
        }
    }

    private suspend fun performTokenExchange(
        fields: List<Pair<String, String>>,
        previous: StoredOAuthTokens?,
        configuration: FrappeOAuthConfiguration,
    ): StoredOAuthTokens {
        val response = try {
            transport.postForm(configuration.tokenEndpointUrl, fields)
        } catch (e: OAuthExchangeException) {
            throw e
        } catch (_: Exception) {
            throw OAuthExchangeException.Transient(statusCode = null)
        }

        if (response.statusCode >= 500) {
            throw OAuthExchangeException.Transient(statusCode = response.statusCode)
        }

        if (response.statusCode !in 200..299) {
            val reason = CommeraJson.decodeObjectOrNull(response.body)
                ?.lossyNonEmptyString("error")
                ?: "Token exchange failed"
            throw OAuthExchangeException.Rejected(reason)
        }

        val parsed = runCatching {
            CommeraJson.codec.decodeFromString<OAuthTokenResponse>(response.body)
        }.getOrNull()

        if (parsed == null || parsed.accessToken.isEmpty()) {
            throw OAuthExchangeException.Rejected("Malformed token response")
        }

        return StoredOAuthTokens.fromResponse(parsed, previous = previous, nowEpochMs = nowEpochMs())
    }

    private companion object {
        val refreshMutex = Mutex()
    }
}
