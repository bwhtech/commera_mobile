package com.commera.mobile.core.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface TokenStore {
    suspend fun tokens(siteOrigin: String): StoredOAuthTokens?
    suspend fun save(tokens: StoredOAuthTokens, siteOrigin: String)
    suspend fun removeTokens(siteOrigin: String)
}

interface SiteCredentialStore : TokenStore {
    suspend fun credential(siteOrigin: String): SiteCredential?
    suspend fun save(credential: SiteCredential, siteOrigin: String)
    suspend fun removeCredential(siteOrigin: String)

    override suspend fun tokens(siteOrigin: String): StoredOAuthTokens? =
        (credential(siteOrigin) as? SiteCredential.OAuth)?.tokens

    override suspend fun save(tokens: StoredOAuthTokens, siteOrigin: String) {
        save(SiteCredential.OAuth(tokens), siteOrigin)
    }

    override suspend fun removeTokens(siteOrigin: String) {
        removeCredential(siteOrigin)
    }
}

class InMemorySiteCredentialStore(
    initialCredentials: Map<String, SiteCredential> = emptyMap(),
) : SiteCredentialStore {
    private val mutex = Mutex()
    private val storage = initialCredentials.toMutableMap()

    override suspend fun credential(siteOrigin: String): SiteCredential? =
        mutex.withLock { storage[siteOrigin] }

    override suspend fun save(credential: SiteCredential, siteOrigin: String) {
        mutex.withLock { storage[siteOrigin] = credential }
    }

    override suspend fun removeCredential(siteOrigin: String) {
        mutex.withLock { storage.remove(siteOrigin) }
    }
}
