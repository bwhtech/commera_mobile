package com.commera.mobile.core.settings

import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.networking.CommeraApiClientProtocol
import com.commera.mobile.core.networking.request
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.core.support.lossyBool
import com.commera.mobile.core.support.lossyInt
import com.commera.mobile.core.support.lossyNonEmptyString
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonObject

@Serializable
data class StoreSettings(
    @SerialName("store_name") val storeName: String = "",
    @SerialName("contact_email") val contactEmail: String? = null,
    @SerialName("contact_phone") val contactPhone: String? = null,
    @SerialName("working_hours") val workingHours: String? = null,
    val company: String? = null,
    @SerialName("store_category") val storeCategory: String? = null,
    @SerialName("brand_logo") val brandLogo: String? = null,
    @SerialName("footer_logo") val footerLogo: String? = null,
    val favicon: String? = null,
)

@Serializable
data class MerchantProfile(
    val name: String = "",
    val email: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    @SerialName("user_image") val userImage: String? = null,
)

@Serializable(with = WarehouseLocationSerializer::class)
data class WarehouseLocation(
    val name: String,
    val warehouseName: String,
    val company: String? = null,
    val country: String? = null,
    val isEcommerceWarehouse: Boolean = false,
    val allowPickup: Boolean = false,
    val address: String? = null,
)

object WarehouseLocationSerializer : KSerializer<WarehouseLocation> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("WarehouseLocation")

    override fun deserialize(decoder: Decoder): WarehouseLocation {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val name = obj.lossyNonEmptyString("name") ?: ""
        return WarehouseLocation(
            name = name,
            warehouseName = obj.lossyNonEmptyString("warehouse_name") ?: name,
            company = obj.lossyNonEmptyString("company"),
            country = obj.lossyNonEmptyString("country"),
            isEcommerceWarehouse = obj.lossyBool("is_ecommerce_warehouse"),
            allowPickup = obj.lossyBool("allow_pickup"),
            address = obj.lossyNonEmptyString("address"),
        )
    }

    override fun serialize(encoder: Encoder, value: WarehouseLocation) {
        error("Serialization not needed")
    }
}

@Serializable(with = StoreLocationsSerializer::class)
data class StoreLocations(
    val storePickupEnabled: Boolean = false,
    val warehouses: List<WarehouseLocation> = emptyList(),
) {
    val primaryWarehouse: WarehouseLocation?
        get() = warehouses.firstOrNull { it.isEcommerceWarehouse } ?: warehouses.firstOrNull()
}

object StoreLocationsSerializer : KSerializer<StoreLocations> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("StoreLocations")

    override fun deserialize(decoder: Decoder): StoreLocations {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val arr = obj["warehouses"] as? JsonArray ?: JsonArray(emptyList())
        val warehouses = arr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(WarehouseLocationSerializer, elem) }.getOrNull()
        }
        return StoreLocations(
            storePickupEnabled = obj.lossyInt("store_pickup_enabled", 0) != 0 || obj.lossyBool("store_pickup_enabled"),
            warehouses = warehouses,
        )
    }

    override fun serialize(encoder: Encoder, value: StoreLocations) {
        error("Serialization not needed")
    }
}

interface SettingsRepository {
    suspend fun fetchStoreSettings(): StoreSettings
    suspend fun fetchProfile(): MerchantProfile
    suspend fun fetchLocations(): StoreLocations
}

class LiveSettingsRepository(
    private val client: CommeraApiClientProtocol,
) : SettingsRepository {
    override suspend fun fetchStoreSettings(): StoreSettings =
        client.request(CommeraAdminEndpoints.getStoreSettings)

    override suspend fun fetchProfile(): MerchantProfile =
        client.request(CommeraAdminEndpoints.getProfile)

    override suspend fun fetchLocations(): StoreLocations =
        client.request(CommeraAdminEndpoints.getLocations)
}

class DemoSettingsRepository(
    private val store: StoreAccount = StoreAccount.formaHomeDemo,
) : SettingsRepository {
    override suspend fun fetchStoreSettings(): StoreSettings = StoreSettings(
        storeName = store.storeName,
        contactEmail = "merchant@${store.hostDisplay}",
        company = store.storeName,
        storeCategory = "Home & Kitchen",
    )

    override suspend fun fetchProfile(): MerchantProfile = MerchantProfile(
        name = "merchant@example.com",
        email = "merchant@example.com",
        fullName = "Store Owner",
        firstName = "Store",
        lastName = "Owner",
    )

    override suspend fun fetchLocations(): StoreLocations = StoreLocations(
        storePickupEnabled = false,
        warehouses = listOf(
            WarehouseLocation(
                name = store.locationName,
                warehouseName = store.locationName,
                company = store.storeName,
                country = "United States",
                isEcommerceWarehouse = true,
            ),
        ),
    )
}
