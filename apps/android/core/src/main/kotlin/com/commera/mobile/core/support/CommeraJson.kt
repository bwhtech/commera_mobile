package com.commera.mobile.core.support

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

/**
 * Shared JSON configuration and lossy extraction helpers for Frappe payloads where IDs can be ints,
 * counts arrive as floats, flags arrive as `0`/`1`, and optional numbers arrive as strings or null.
 */
object CommeraJson {
    val codec: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }

    fun decodeObjectOrNull(raw: String): JsonObject? =
        runCatching { codec.parseToJsonElement(raw) as? JsonObject }.getOrNull()
}

fun JsonObject.lossyString(key: String): String? {
    val element = this[key] ?: return null
    return element.lossyStringValue()
}

fun JsonObject.lossyNonEmptyString(key: String): String? =
    lossyString(key)?.trim()?.takeIf { it.isNotEmpty() }

fun JsonObject.lossyDouble(key: String): Double? {
    val primitive = (this[key] as? JsonPrimitive) ?: return null
    primitive.doubleOrNull?.let { if (it.isFinite()) return it }
    primitive.booleanOrNull?.let { return if (it) 1.0 else 0.0 }
    return primitive.contentOrNull?.trim()?.toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun JsonObject.lossyDouble(key: String, default: Double): Double =
    lossyDouble(key) ?: default

fun JsonObject.lossyInt(key: String, default: Int = 0): Int =
    lossyDouble(key)?.takeIf { it.isFinite() }?.roundToInt() ?: default

fun JsonObject.lossyBool(key: String, default: Boolean = false): Boolean {
    val primitive = (this[key] as? JsonPrimitive) ?: return default
    primitive.booleanOrNull?.let { return it }
    primitive.doubleOrNull?.let { return it != 0.0 }
    val text = primitive.contentOrNull?.trim()?.lowercase() ?: return default
    return when (text) {
        "1", "true", "yes" -> true
        "0", "false", "no", "" -> false
        else -> default
    }
}

fun JsonObject.lossyStringList(key: String): List<String> {
    val array = this[key] as? JsonArray ?: return emptyList()
    return array.mapNotNull { it.lossyStringValue() }
}

fun JsonElement.lossyStringValue(): String? {
    val primitive = this as? JsonPrimitive ?: return null
    if (primitive.isString) return primitive.contentOrNull
    primitive.booleanOrNull?.let { return if (it) "true" else "false" }
    val d = primitive.doubleOrNull
    if (d != null && d.isFinite()) {
        val rounded = d.roundToInt().toDouble()
        return if (rounded == d) d.roundToInt().toString() else d.toString()
    }
    return primitive.contentOrNull
}
