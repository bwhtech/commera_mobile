package com.commera.mobile.core.auth

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Frappe OAuth 2 + PKCE client configuration scoped to one store origin.
 */
data class FrappeOAuthConfiguration(
    val siteUrl: String,
    val clientId: String,
    val redirectScheme: String = DEFAULT_REDIRECT_SCHEME,
    val scope: String = DEFAULT_SCOPE,
) {
    private val normalizedBase = siteUrl.trim().trimEnd('/')

    /** Always includes `//oauth` host segment so Android/iOS URI parsers preserve query params. */
    val redirectUri: String = "$redirectScheme://oauth"

    val authorizeEndpointUrl: String = "$normalizedBase/api/method/frappe.integrations.oauth2.authorize"
    val tokenEndpointUrl: String = "$normalizedBase/api/method/frappe.integrations.oauth2.get_token"
    val revokeEndpointUrl: String = "$normalizedBase/api/method/frappe.integrations.oauth2.revoke_token"

    fun authorizeUrl(state: String, challenge: PkceChallenge): String? {
        val base = authorizeEndpointUrl.toHttpUrlOrNull() ?: return null
        return base.newBuilder()
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("response_type", "code")
            .addQueryParameter("scope", scope)
            .addQueryParameter("redirect_uri", redirectUri)
            .addQueryParameter("state", state)
            .addQueryParameter("code_challenge", challenge.codeChallenge)
            .addQueryParameter("code_challenge_method", "S256")
            .build()
            .toString()
    }

    companion object {
        const val DEFAULT_REDIRECT_SCHEME = "commera.mobile"
        const val DEFAULT_SCOPE = "all openid"
    }
}
