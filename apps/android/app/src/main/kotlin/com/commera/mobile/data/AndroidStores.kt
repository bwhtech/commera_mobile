package com.commera.mobile.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.commera.mobile.core.auth.SiteCredential
import com.commera.mobile.core.auth.SiteCredentialStore
import com.commera.mobile.core.push.NotificationPreferences
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.stores.StoreAccountStore
import com.commera.mobile.core.support.CommeraJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Android Keystore-backed encrypted credential storage keyed strictly by canonical site origin.
 */
class KeystoreSiteCredentialStore(context: Context) : SiteCredentialStore {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    private val encryptedPrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "com.commera.mobile.site.credentials",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override suspend fun credential(siteOrigin: String): SiteCredential? =
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val raw = encryptedPrefs.getString(credentialKey(siteOrigin), null) ?: return@withContext null
                runCatching { CommeraJson.codec.decodeFromString<SiteCredential>(raw) }.getOrNull()
            }
        }

    override suspend fun save(credential: SiteCredential, siteOrigin: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val encoded = CommeraJson.codec.encodeToString(SiteCredential.serializer(), credential)
                encryptedPrefs.edit().putString(credentialKey(siteOrigin), encoded).apply()
            }
        }
    }

    override suspend fun removeCredential(siteOrigin: String) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                encryptedPrefs.edit().remove(credentialKey(siteOrigin)).apply()
            }
        }
    }

    private fun credentialKey(siteOrigin: String): String = "cred:$siteOrigin"
}

class SharedPreferencesStoreAccountStore(context: Context) : StoreAccountStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadAccounts(): List<StoreAccount> {
        val raw = prefs.getString(KEY_STORES, null) ?: return emptyList()
        return runCatching { CommeraJson.codec.decodeFromString<List<StoreAccount>>(raw) }.getOrDefault(emptyList())
    }

    override fun saveAccounts(accounts: List<StoreAccount>) {
        val encoded = CommeraJson.codec.encodeToString(accounts)
        prefs.edit().putString(KEY_STORES, encoded).apply()
    }

    override fun loadActiveSiteOrigin(): String? = prefs.getString(KEY_ACTIVE_ORIGIN, null)

    override fun saveActiveSiteOrigin(siteOrigin: String?) {
        prefs.edit().apply {
            if (siteOrigin == null) remove(KEY_ACTIVE_ORIGIN) else putString(KEY_ACTIVE_ORIGIN, siteOrigin)
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "commera_store_accounts"
        private const val KEY_STORES = "commera.savedStores.v1"
        private const val KEY_ACTIVE_ORIGIN = "commera.activeSiteOrigin.v1"
    }
}

class PushPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("commera_push_prefs", Context.MODE_PRIVATE)

    fun load(): NotificationPreferences {
        val raw = prefs.getString(KEY_PREFS, null) ?: return NotificationPreferences()
        return runCatching { CommeraJson.codec.decodeFromString<NotificationPreferences>(raw) }
            .getOrDefault(NotificationPreferences())
    }

    fun save(preferences: NotificationPreferences) {
        val encoded = CommeraJson.codec.encodeToString(preferences)
        prefs.edit().putString(KEY_PREFS, encoded).apply()
    }

    fun loadReadIds(siteOrigin: String?): Set<String> = prefs.getStringSet("$KEY_READ_IDS:$siteOrigin", null).orEmpty()

    fun saveReadIds(siteOrigin: String?, ids: Set<String>) = prefs.edit().putStringSet("$KEY_READ_IDS:$siteOrigin", ids).apply()

    companion object {
        private const val KEY_READ_IDS = "commera.readNotifications.v1"
        private const val KEY_PREFS = "commera.notificationPreferences.v1"
    }
}
