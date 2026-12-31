package com.commera.mobile.core.networking

import kotlinx.serialization.json.JsonPrimitive
import okhttp3.RequestBody
import okio.BufferedSink
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Keeps one request key per booking until it is confirmed, so a retry after a lost reply cannot book it twice. */
internal object UnconfirmedBookings {
    private val requestKeys = ConcurrentHashMap<String, String>()

    suspend fun <T> book(booking: String, send: suspend (requestKey: JsonPrimitive) -> T): T {
        val key = requestKeys.getOrPut(booking) { UUID.randomUUID().toString() }
        return send(JsonPrimitive(key)).also { requestKeys.remove(booking) }
    }
}

/** Stops OkHttp from quietly sending a write again when the connection drops after it went out. */
fun RequestBody.sentOnce(): RequestBody {
    val body = this
    return object : RequestBody() {
        override fun contentType() = body.contentType()
        override fun contentLength() = body.contentLength()
        override fun writeTo(sink: BufferedSink) = body.writeTo(sink)
        override fun isOneShot() = true
    }
}
