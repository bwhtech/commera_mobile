package com.commera.mobile.ui.components

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.pxOrElse
import com.commera.mobile.core.support.CommeraMediaUrlResolver

class ResizedImageInterceptor(private val resolver: CommeraMediaUrlResolver) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data as? String
        val resized = url?.let { resolver.resizedUrl(it, chain.size.width.pxOrElse { Int.MAX_VALUE }) }
        if (resized != null) {
            val result = chain.withRequest(chain.request.newBuilder().data(resized).build()).proceed()
            if (result is SuccessResult) return result
        }
        return chain.proceed()
    }
}
