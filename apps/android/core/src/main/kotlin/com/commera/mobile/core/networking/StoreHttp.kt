package com.commera.mobile.core.networking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.File
import java.io.IOException

class StoreHttp(cacheDirectory: File) {
    private val cache = Cache(cacheDirectory, MAX_SAVED_BYTES)
    private val unreachable = MutableStateFlow(false)
    private val base = CommeraApiClient.defaultHttpClient().newBuilder().cache(cache).build()

    val isUnreachable: StateFlow<Boolean> = unreachable.asStateFlow()

    val client: OkHttpClient = base.newBuilder()
        .addInterceptor(::trackConnection)
        .addNetworkInterceptor(::keepCopy)
        .build()

    val savedOnlyClient: OkHttpClient = base.newBuilder()
        .addInterceptor { it.proceed(it.request().newBuilder().cacheControl(CacheControl.FORCE_CACHE).build()) }
        .build()

    fun removeSaved(siteOrigin: String) {
        client.dispatcher.runningCalls()
            .filter { it.request().method == "GET" && it.request().url.toString().startsWith("$siteOrigin/") }
            .forEach { it.cancel() }
        forget("$siteOrigin/")
    }

    private fun forget(urlPrefix: String) {
        val urls = cache.urls()
        while (urls.hasNext()) if (urls.next().startsWith(urlPrefix)) urls.remove()
    }

    private fun trackConnection(chain: Interceptor.Chain): Response = try {
        chain.proceed(chain.request()).let { response ->
            // Read fully here so removeSaved can cancel a reply that is still downloading.
            val body = response.body!!.run { bytes().toResponseBody(contentType()) }
            unreachable.value = false
            response.newBuilder().body(body).build()
        }
    } catch (e: IOException) {
        if (!chain.call().isCanceled()) unreachable.value = true
        throw e
    }

    private fun keepCopy(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        when (response.code) {
            401 -> forget(chain.request().url.resolve("/").toString())
            403 -> forget(chain.request().url.toString())
        }
        val isKept = chain.request().method == "GET" && response.code == 200
        return response.newBuilder()
            .apply { listOf("Pragma", "Expires", "Vary", "Set-Cookie").forEach(::removeHeader) }
            .header("Cache-Control", if (isKept) "max-age=0" else "no-store")
            .build()
    }

    private companion object {
        const val MAX_SAVED_BYTES = 20L * 1024 * 1024
    }
}
