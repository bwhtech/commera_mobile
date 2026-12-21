package com.commera.mobile.core.auth

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * RFC 7636 PKCE (`S256`) verifier + challenge pair.
 */
data class PkceChallenge(
    val codeVerifier: String,
    val codeChallenge: String,
) {
    companion object {
        fun generate(byteCount: Int = 32): PkceChallenge {
            val bytes = ByteArray(byteCount)
            SecureRandom().nextBytes(bytes)
            val verifier = base64UrlNoPadding(bytes)
            return fromVerifier(verifier)
        }

        fun fromVerifier(codeVerifier: String): PkceChallenge {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
            return PkceChallenge(
                codeVerifier = codeVerifier,
                codeChallenge = base64UrlNoPadding(digest),
            )
        }

        private fun base64UrlNoPadding(bytes: ByteArray): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
