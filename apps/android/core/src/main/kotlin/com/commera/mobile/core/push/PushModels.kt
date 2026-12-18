package com.commera.mobile.core.push

import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.networking.CommeraApiClientProtocol
import com.commera.mobile.core.networking.post
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class NotificationPreferences(
    @SerialName("new_orders") val newOrders: Boolean = true,
    @SerialName("low_stock") val lowStock: Boolean = true,
    val payouts: Boolean = true,
)

@Serializable
data class DeviceTokenRegistration(
    val token: String,
    val platform: String = "android",
    val environment: String = "sandbox",
    val preferences: NotificationPreferences = NotificationPreferences(),
)

object PushRegistrationFormatter {
    fun hexToken(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }
}

interface PushRepository {
    suspend fun registerDeviceToken(registration: DeviceTokenRegistration): DeviceTokenRegistration
}

class LivePushRepository(
    private val client: CommeraApiClientProtocol,
) : PushRepository {
    override suspend fun registerDeviceToken(registration: DeviceTokenRegistration): DeviceTokenRegistration =
        client.post<DeviceTokenRegistration, DeviceTokenRegistration>(
            CommeraAdminEndpoints.registerDeviceToken,
            registration,
        )
}
