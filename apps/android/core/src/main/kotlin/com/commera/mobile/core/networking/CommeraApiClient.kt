package com.commera.mobile.core.networking

import com.commera.mobile.core.auth.FrappeOAuthClient
import com.commera.mobile.core.auth.FrappeOAuthConfiguration
import com.commera.mobile.core.auth.SiteCredential
import com.commera.mobile.core.auth.SiteCredentialStore
import com.commera.mobile.core.auth.TokenStore
import com.commera.mobile.core.support.CommeraJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

interface CommeraApiClientProtocol {
    suspend fun <T> request(endpoint: CommeraEndpoint, deserializer: DeserializationStrategy<T>): T
    suspend fun <B, T> post(
        endpoint: CommeraEndpoint,
        body: B,
        serializer: SerializationStrategy<B>,
        deserializer: DeserializationStrategy<T>,
    ): T

    suspend fun authorizationHeaderValue(): String? = null
}

suspend inline fun <reified T> CommeraApiClientProtocol.request(endpoint: CommeraEndpoint): T =
    request(endpoint, CommeraJson.codec.serializersModule.serializer<T>())

suspend inline fun <reified B, reified T> CommeraApiClientProtocol.post(
    endpoint: CommeraEndpoint,
    body: B,
): T = post(
    endpoint = endpoint,
    body = body,
    serializer = CommeraJson.codec.serializersModule.serializer<B>(),
    deserializer = CommeraJson.codec.serializersModule.serializer<T>(),
)

suspend inline fun <reified T> CommeraApiClientProtocol.post(
    endpoint: CommeraEndpoint,
    parameters: Map<String, JsonElement>,
): T = post(endpoint = endpoint, body = JsonObject(parameters))

/**
 * OkHttp-backed Commera v2 Admin API client.
 * Scopes Authorization headers strictly to `configuration.siteOrigin` and disables redirects
 * so credentials never leak off-origin. Supports OAuth Bearer tokens (with 80% proactive refresh
 * and single 401 retry) and Frappe API Key/Secret pairs.
 */
class CommeraApiClient(
    private val configuration: CommeraClientConfiguration,
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val tokenStore: TokenStore? = null,
    private val credentialStore: SiteCredentialStore? = null,
    private val oauthConfiguration: FrappeOAuthConfiguration? = null,
    private val oauthClient: FrappeOAuthClient? = null,
) : CommeraApiClientProtocol {

    override suspend fun <T> request(
        endpoint: CommeraEndpoint,
        deserializer: DeserializationStrategy<T>,
    ): T = performRequest(
        endpoint = endpoint,
        method = endpoint.httpMethod,
        bodyJson = null,
        deserializer = deserializer,
        allowUnauthorizedRetry = true,
    )

    override suspend fun <B, T> post(
        endpoint: CommeraEndpoint,
        body: B,
        serializer: SerializationStrategy<B>,
        deserializer: DeserializationStrategy<T>,
    ): T {
        val bodyJson = try {
            CommeraJson.codec.encodeToString(serializer, body)
        } catch (e: Exception) {
            throw CommeraApiException.EncodingFailed(e.message ?: "Encoding error")
        }
        return performRequest(
            endpoint = endpoint,
            method = "POST",
            bodyJson = bodyJson,
            deserializer = deserializer,
            allowUnauthorizedRetry = true,
        )
    }

    override suspend fun authorizationHeaderValue(): String? =
        runCatching { resolvedAuthorizationHeader() }.getOrNull()

    private suspend fun <T> performRequest(
        endpoint: CommeraEndpoint,
        method: String,
        bodyJson: String?,
        deserializer: DeserializationStrategy<T>,
        allowUnauthorizedRetry: Boolean,
    ): T {
        val url = endpoint.url(configuration.baseUrl) ?: throw CommeraApiException.InvalidUrl

        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")

        if (bodyJson != null) {
            builder.method(
                method,
                bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()).sentOnce(),
            )
            builder.header("Content-Type", "application/json")
        } else {
            builder.method(method, null)
        }

        if (configuration.matchesOrigin(url)) {
            resolvedAuthorizationHeader()?.let { authHeader ->
                builder.header("Authorization", authHeader)
            }
        }

        val (statusCode, rawBody) = try {
            withContext(Dispatchers.IO) {
                httpClient.newCall(builder.build()).execute().use { response ->
                    response.code to response.body?.string().orEmpty()
                }
            }
        } catch (_: IOException) {
            throw CommeraApiException.Offline
        }

        if (statusCode == 401) {
            val activeOAuthClient = oauthClient
            val activeOAuthConfig = oauthConfiguration
            if (allowUnauthorizedRetry && activeOAuthClient != null && activeOAuthConfig != null) {
                val refreshed = runCatching { activeOAuthClient.refreshTokens(activeOAuthConfig) }.getOrNull()
                if (refreshed != null) {
                    return performRequest(
                        endpoint = endpoint,
                        method = method,
                        bodyJson = bodyJson,
                        deserializer = deserializer,
                        allowUnauthorizedRetry = false,
                    )
                }
            }
            throw CommeraApiException.Unauthorized
        }

        if (statusCode == 429) throw CommeraApiException.UnexpectedStatusCode(statusCode)

        if (statusCode !in 200..299) {
            val errorEnvelope = runCatching {
                CommeraJson.codec.decodeFromString<CommeraErrorEnvelope>(rawBody)
            }.getOrNull()
            if (errorEnvelope != null && errorEnvelope.errors.isNotEmpty()) {
                throw CommeraApiException.ServerErrors(statusCode = statusCode, errors = errorEnvelope.errors)
            }
            throw CommeraApiException.UnexpectedStatusCode(statusCode)
        }

        return try {
            val root = CommeraJson.codec.parseToJsonElement(rawBody).jsonObject
            val dataElement = root["data"] ?: throw IllegalStateException("Missing 'data' key in response envelope")
            CommeraJson.codec.decodeFromJsonElement(deserializer, dataElement)
        } catch (e: CommeraApiException) {
            throw e
        } catch (e: Exception) {
            throw CommeraApiException.DecodingFailed(e.message ?: "Decoding error")
        }
    }

    private suspend fun resolvedAuthorizationHeader(): String? {
        val activeOAuthClient = oauthClient
        val activeOAuthConfig = oauthConfiguration
        credentialStore?.credential(configuration.siteOrigin)?.let { credential ->
            return when (credential) {
                is SiteCredential.ApiToken -> credential.authorizationHeaderValue
                is SiteCredential.OAuth -> {
                    if (activeOAuthClient != null && activeOAuthConfig != null && credential.tokens.shouldProactivelyRefresh()) {
                        val refreshed = runCatching { activeOAuthClient.validAccessToken(activeOAuthConfig) }.getOrNull()
                        if (refreshed != null) return "Bearer $refreshed"
                    }
                    credential.authorizationHeaderValue
                }
            }
        }

        if (activeOAuthClient != null && activeOAuthConfig != null) {
            val accessToken = runCatching { activeOAuthClient.validAccessToken(activeOAuthConfig) }.getOrNull()
            if (accessToken != null) return "Bearer $accessToken"
        }

        tokenStore?.tokens(configuration.siteOrigin)?.let { tokens ->
            return "Bearer ${tokens.accessToken}"
        }
        return null
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
