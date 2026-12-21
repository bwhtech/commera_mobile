package com.commera.mobile.core.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class OAuthHttpResponse(
    val statusCode: Int,
    val body: String,
)

interface OAuthHttpTransport {
    suspend fun postForm(url: String, fields: List<Pair<String, String>>): OAuthHttpResponse
}

object OAuthFormEncoder {
    fun encode(fields: List<Pair<String, String>>): String =
        fields.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, StandardCharsets.UTF_8)}=${URLEncoder.encode(value, StandardCharsets.UTF_8)}"
        }
}

class OkHttpOAuthTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
) : OAuthHttpTransport {
    override suspend fun postForm(url: String, fields: List<Pair<String, String>>): OAuthHttpResponse =
        withContext(Dispatchers.IO) {
            val encoded = OAuthFormEncoder.encode(fields)
            val body = encoded.toRequestBody("application/x-www-form-urlencoded; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .post(body)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                OAuthHttpResponse(
                    statusCode = response.code,
                    body = response.body?.string().orEmpty(),
                )
            }
        }
}
