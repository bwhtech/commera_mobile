package com.commera.mobile.core.networking

import kotlinx.serialization.Serializable

@Serializable
data class CommeraEnvelope<T>(
    val data: T,
)

@Serializable
data class CommeraErrorItem(
    val type: String,
    val message: String,
)

@Serializable
data class CommeraErrorEnvelope(
    val errors: List<CommeraErrorItem>,
)

sealed class CommeraApiException(message: String) : Exception(message) {
    data object InvalidUrl : CommeraApiException("Invalid store URL.")
    data object Unauthorized : CommeraApiException("Session expired or unauthorized.")
    data object Offline : CommeraApiException("Could not reach the store.")
    data class ServerErrors(
        val statusCode: Int,
        val errors: List<CommeraErrorItem>,
    ) : CommeraApiException(errors.firstOrNull()?.message ?: "Server error (HTTP $statusCode).")

    data class UnexpectedStatusCode(val statusCode: Int) :
        CommeraApiException("Unexpected server status (HTTP $statusCode).")

    data class DecodingFailed(val detail: String) :
        CommeraApiException("Could not read store response: $detail")

    data class EncodingFailed(val detail: String) :
        CommeraApiException("Could not encode request: $detail")

    val userMessage: String
        get() = when (this) {
            is InvalidUrl -> "The store URL is invalid."
            is Unauthorized -> "Your store session has expired. Please sign in again."
            is Offline -> "We couldn't reach your store. Check your internet connection."
            is ServerErrors -> errors.firstOrNull()?.message ?: "Your store had a problem (error $statusCode). Try again in a minute."
            is UnexpectedStatusCode -> if (statusCode == 429) "Too many requests. Wait a minute and try again." else "Your store had a problem (error $statusCode). Try again in a minute."
            is DecodingFailed -> "Could not parse the store response."
            is EncodingFailed -> "Could not prepare the request payload."
        }
}
