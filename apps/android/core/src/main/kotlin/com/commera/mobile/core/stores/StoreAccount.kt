package com.commera.mobile.core.stores

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class StoreAuthMode(val wireValue: String, val displayLabel: String) {
    @SerialName("demo")
    DEMO("demo", "Demo"),

    @SerialName("oauth_pkce")
    OAUTH_PKCE("oauth_pkce", "OAuth 2 PKCE"),

    @SerialName("api_token")
    API_TOKEN("api_token", "API Token"),
}

@Serializable
data class StoreAccount(
    val siteOrigin: String,
    val storeName: String,
    val hostDisplay: String,
    val clientId: String,
    val currencyCode: String = "USD",
    val locationName: String = "Main warehouse",
    val isDemo: Boolean = false,
    val authMode: StoreAuthMode = if (isDemo) StoreAuthMode.DEMO else StoreAuthMode.OAUTH_PKCE,
    val lastSignedInAtEpochMs: Long = System.currentTimeMillis(),
    val siteName: String? = null,
) {
    val id: String get() = siteOrigin

    companion object {
        val formaHomeDemo = StoreAccount(
            siteOrigin = "https://forma.example.com",
            storeName = "Forma Home",
            hostDisplay = "forma.example.com",
            clientId = "demo",
            currencyCode = "USD",
            locationName = "Portland warehouse",
            isDemo = true,
            authMode = StoreAuthMode.DEMO,
        )

        val hearthAndKilnDemo = StoreAccount(
            siteOrigin = "https://hearthandkiln.commera.store",
            storeName = "Hearth & Kiln",
            hostDisplay = "hearthandkiln.commera.store",
            clientId = "demo",
            currencyCode = "USD",
            locationName = "Portland studio",
            isDemo = true,
            authMode = StoreAuthMode.DEMO,
        )
    }
}

interface StoreAccountStore {
    fun loadAccounts(): List<StoreAccount>
    fun saveAccounts(accounts: List<StoreAccount>)
    fun loadActiveSiteOrigin(): String?
    fun saveActiveSiteOrigin(siteOrigin: String?)
}

class InMemoryStoreAccountStore(
    initialAccounts: List<StoreAccount> = emptyList(),
    initialActiveOrigin: String? = initialAccounts.firstOrNull()?.siteOrigin,
) : StoreAccountStore {
    private var accounts: List<StoreAccount> = initialAccounts
    private var activeOrigin: String? = initialActiveOrigin

    override fun loadAccounts(): List<StoreAccount> = accounts

    override fun saveAccounts(accounts: List<StoreAccount>) {
        this.accounts = accounts
    }

    override fun loadActiveSiteOrigin(): String? = activeOrigin

    override fun saveActiveSiteOrigin(siteOrigin: String?) {
        activeOrigin = siteOrigin
    }
}
