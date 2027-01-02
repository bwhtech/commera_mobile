package com.commera.mobile.core.catalog

import com.commera.mobile.core.models.InventoryAvailability
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.core.support.lossyBool
import com.commera.mobile.core.support.lossyDouble
import com.commera.mobile.core.support.lossyInt
import com.commera.mobile.core.support.lossyNonEmptyString
import com.commera.mobile.core.support.lossyString
import com.commera.mobile.core.support.lossyStringList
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object CatalogDefaults {
    const val LOW_STOCK_THRESHOLD = 5
    private val placeholderValues = setOf("Standard", "One Size")

    fun isPlaceholder(value: String?): Boolean {
        val trimmed = value?.trim() ?: return true
        return trimmed.isEmpty() || trimmed in placeholderValues
    }

    fun displayValue(value: String?): String? {
        val trimmed = value?.trim() ?: return null
        return if (trimmed.isEmpty() || trimmed in placeholderValues) null else trimmed
    }
}

object CatalogSwatchPalette {
    private val namedSwatches = mapOf(
        "tomato" to "#E04428",
        "onyx" to "#1C1C1E",
        "cream" to "#EFE6D5",
        "sand" to "#D6C5AE",
        "white" to "#F7F7F5",
        "jade" to "#5FA58E",
        "seafoam" to "#84BFB1",
        "sky" to "#9CC4E4",
        "tangerine" to "#E86A33",
        "cobalt" to "#2B59C3",
        "slate" to "#5B6470",
        "terracotta" to "#C86446",
        "sage" to "#8FA68B",
        "black" to "#1A1A1A",
        "charcoal" to "#36383B",
        "ivory" to "#F5F1E6",
        "beige" to "#D8C8B0",
        "navy" to "#1F355E",
        "olive" to "#6B7344",
        "red" to "#D63B2F",
        "blue" to "#2D6CDF",
        "green" to "#2E8B57",
        "yellow" to "#E5B43C",
        "orange" to "#F57519",
        "pink" to "#E38DA3",
        "brown" to "#7A5236",
        "gray" to "#8E8E93",
        "grey" to "#8E8E93",
    )

    fun hex(optionLabel: String?): String? {
        val normalized = optionLabel?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        namedSwatches[normalized]?.let { return it }
        return namedSwatches.entries.firstOrNull { normalized.contains(it.key) }?.value
    }
}

enum class ProductStockTone {
    NORMAL,
    WARNING,
    CRITICAL,
    DRAFT,
}

enum class ProductTabFilter(val title: String) {
    ALL("All"),
    ACTIVE("Active"),
    LOW_STOCK("Low stock"),
    DRAFT("Draft");

    val showsSkuRows: Boolean get() = this == LOW_STOCK
}

enum class StockAdjustMode(val wireValue: String, val title: String, val minimumQuantity: Int) {
    ADD("add", "Add", 1),
    SET_EXACT("set", "Set exact", 0);

    fun resultingStock(currentStock: Int, quantity: Int): Int = when (this) {
        SET_EXACT -> max(0, quantity)
        ADD -> max(0, currentStock + quantity)
    }
}

@Serializable(with = AdminInventoryRowSerializer::class)
data class AdminInventoryRow(
    val itemCode: String,
    val productTitle: String,
    val productTemplate: String,
    val option: String?,
    val variant: String,
    val size: String?,
    val image: String?,
    val stock: Double,
    val committed: Double,
    val isPublished: Boolean,
    val lowStockLevel: Int,
    val availability: InventoryAvailability,
)

object AdminInventoryRowSerializer : KSerializer<AdminInventoryRow> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminInventoryRow")

    override fun deserialize(decoder: Decoder): AdminInventoryRow {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val template = obj.lossyNonEmptyString("product_name") ?: ""
        val stock = obj.lossyDouble("stock", 0.0)
        val levelRaw = obj.lossyInt("low_stock_level", CatalogDefaults.LOW_STOCK_THRESHOLD)
        val level = if (levelRaw > 0) levelRaw else CatalogDefaults.LOW_STOCK_THRESHOLD
        val availability = obj.lossyNonEmptyString("availability")?.let(InventoryAvailability::parse)
            ?: InventoryAvailability.classify(stock.roundToInt(), level)

        return AdminInventoryRow(
            itemCode = obj.lossyString("item_code") ?: "",
            productTitle = obj.lossyNonEmptyString("product") ?: template,
            productTemplate = template,
            option = obj.lossyNonEmptyString("option"),
            variant = obj.lossyNonEmptyString("variant") ?: template,
            size = obj.lossyNonEmptyString("size"),
            image = obj.lossyNonEmptyString("image"),
            stock = stock,
            committed = obj.lossyDouble("committed", 0.0),
            isPublished = obj.lossyBool("is_published"),
            lowStockLevel = level,
            availability = availability,
        )
    }

    override fun serialize(encoder: Encoder, value: AdminInventoryRow) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminInventoryResponseSerializer::class)
data class AdminInventoryResponse(
    val rows: List<AdminInventoryRow> = emptyList(),
    val total: Int = rows.size,
    val lowStockThreshold: Int = CatalogDefaults.LOW_STOCK_THRESHOLD,
)

object AdminInventoryResponseSerializer : KSerializer<AdminInventoryResponse> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminInventoryResponse")

    override fun deserialize(decoder: Decoder): AdminInventoryResponse {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val rowsArr = obj["rows"] as? JsonArray ?: JsonArray(emptyList())
        val rows = rowsArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(AdminInventoryRowSerializer, elem) }.getOrNull()
        }
        return AdminInventoryResponse(
            rows = rows,
            total = obj.lossyInt("total", rows.size),
            lowStockThreshold = obj.lossyInt("low_stock_threshold", CatalogDefaults.LOW_STOCK_THRESHOLD),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminInventoryResponse) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminPricingRowSerializer::class)
data class AdminPricingRow(
    val name: String,
    val title: String,
    val subtitle: String? = null,
    val sku: String? = null,
    val image: String? = null,
    val defaultRate: Double? = null,
    val saleRate: Double? = null,
    val sizeCount: Int = 0,
)

object AdminPricingRowSerializer : KSerializer<AdminPricingRow> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminPricingRow")

    override fun deserialize(decoder: Decoder): AdminPricingRow {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val name = obj.lossyString("name") ?: ""
        return AdminPricingRow(
            name = name,
            title = obj.lossyNonEmptyString("title") ?: name,
            subtitle = obj.lossyNonEmptyString("subtitle"),
            sku = obj.lossyNonEmptyString("sku"),
            image = obj.lossyNonEmptyString("image"),
            defaultRate = obj.lossyDouble("default_rate"),
            saleRate = obj.lossyDouble("sale_rate"),
            sizeCount = obj.lossyInt("size_count", 0),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminPricingRow) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminPricingRowsResponseSerializer::class)
data class AdminPricingRowsResponse(
    val rows: List<AdminPricingRow> = emptyList(),
    val total: Int = rows.size,
    val currency: String? = null,
)

object AdminPricingRowsResponseSerializer : KSerializer<AdminPricingRowsResponse> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminPricingRowsResponse")

    override fun deserialize(decoder: Decoder): AdminPricingRowsResponse {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val rowsArr = obj["rows"] as? JsonArray ?: JsonArray(emptyList())
        val rows = rowsArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(AdminPricingRowSerializer, elem) }.getOrNull()
        }
        return AdminPricingRowsResponse(
            rows = rows,
            total = obj.lossyInt("total", rows.size),
            currency = obj.lossyNonEmptyString("currency"),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminPricingRowsResponse) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminProductSizeSerializer::class)
data class AdminProductSize(
    val size: String? = null,
    val itemCode: String? = null,
    val defaultRate: Double? = null,
    val saleRate: Double? = null,
    val stock: Double = 0.0,
    val committed: Double = 0.0,
)

object AdminProductSizeSerializer : KSerializer<AdminProductSize> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminProductSize")

    override fun deserialize(decoder: Decoder): AdminProductSize {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        return AdminProductSize(
            size = obj.lossyNonEmptyString("size"),
            itemCode = obj.lossyNonEmptyString("item_code"),
            defaultRate = obj.lossyDouble("default_rate"),
            saleRate = obj.lossyDouble("sale_rate"),
            stock = obj.lossyDouble("stock", 0.0),
            committed = obj.lossyDouble("committed", 0.0),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminProductSize) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminProductVariantSerializer::class)
data class AdminProductVariant(
    val name: String,
    val option: String? = null,
    val isPublished: Boolean = false,
    val storefrontUrl: String? = null,
    val sizes: List<AdminProductSize> = emptyList(),
    val images: List<String> = emptyList(),
    val blockers: List<String> = emptyList(),
)

object AdminProductVariantSerializer : KSerializer<AdminProductVariant> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminProductVariant")

    override fun deserialize(decoder: Decoder): AdminProductVariant {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val sizesArr = obj["sizes"] as? JsonArray ?: JsonArray(emptyList())
        val sizes = sizesArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(AdminProductSizeSerializer, elem) }.getOrNull()
        }
        return AdminProductVariant(
            name = obj.lossyString("name") ?: "",
            option = obj.lossyNonEmptyString("option"),
            isPublished = obj.lossyBool("is_published"),
            storefrontUrl = obj.lossyNonEmptyString("storefront_url"),
            sizes = sizes,
            images = obj.lossyStringList("images"),
            blockers = obj.lossyStringList("blockers"),
        )
    }

    override fun serialize(encoder: Encoder, value: AdminProductVariant) {
        error("Serialization not needed")
    }
}

@Serializable(with = AdminProductResponseSerializer::class)
data class AdminProductResponse(
    val name: String,
    val title: String,
    val image: String? = null,
    val category: String? = null,
    val disabled: Boolean = false,
    val restockLevel: Int? = null,
    val optionAttribute: String? = null,
    val sizeOrder: List<String> = emptyList(),
    val variants: List<AdminProductVariant> = emptyList(),
) {
    fun makeListings(
        currency: String,
        swatchHexByOption: Map<String, String> = emptyMap(),
    ): List<ProductListing> {
        val lowLevel = restockLevel?.takeIf { it > 0 } ?: CatalogDefaults.LOW_STOCK_THRESHOLD
        val sellable = variants.filter { v -> v.sizes.any { it.itemCode != null } }
        val siblingIds = sellable.map { it.name }

        return sellable.map { variant ->
            val sizes = variant.sizes.mapNotNull { size ->
                val itemCode = size.itemCode ?: return@mapNotNull null
                ProductSizeSku(
                    itemCode = itemCode,
                    sizeLabel = CatalogDefaults.displayValue(size.size),
                    stock = size.stock.roundToInt(),
                    committed = size.committed.roundToInt(),
                    lowStockLevel = lowLevel,
                    defaultRate = size.defaultRate,
                    saleRate = size.saleRate,
                )
            }
            val option = CatalogDefaults.displayValue(variant.option)
            val images = variant.images.ifEmpty { listOfNotNull(image) }
            ProductListing(
                id = variant.name,
                productTemplate = name,
                title = title,
                optionLabel = option,
                swatchHex = option?.let { swatchHexByOption[it] ?: CatalogSwatchPalette.hex(it) },
                imagePaths = images,
                defaultRate = sizes.firstOrNull()?.defaultRate,
                saleRate = sizes.firstOrNull()?.saleRate,
                currency = currency,
                isPublished = variant.isPublished,
                sizes = sizes,
                siblingVariantIds = siblingIds,
                publishBlockers = variant.blockers,
            )
        }
    }
}

object AdminProductResponseSerializer : KSerializer<AdminProductResponse> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("AdminProductResponse")

    override fun deserialize(decoder: Decoder): AdminProductResponse {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val name = obj.lossyString("name") ?: ""
        val variantsArr = obj["variants"] as? JsonArray ?: JsonArray(emptyList())
        val variants = variantsArr.mapNotNull { elem ->
            runCatching { jsonDecoder.json.decodeFromJsonElement(AdminProductVariantSerializer, elem) }.getOrNull()
        }
        return AdminProductResponse(
            name = name,
            title = obj.lossyNonEmptyString("title") ?: name,
            image = obj.lossyNonEmptyString("image"),
            category = obj.lossyNonEmptyString("category"),
            disabled = obj.lossyBool("disabled"),
            restockLevel = obj.lossyDouble("restock_level")?.toInt(),
            optionAttribute = obj.lossyNonEmptyString("option_attribute"),
            sizeOrder = obj.lossyStringList("size_order"),
            variants = variants,
        )
    }

    override fun serialize(encoder: Encoder, value: AdminProductResponse) {
        error("Serialization not needed")
    }
}

@Serializable
data class BarcodeMatch(
    val barcode: String? = null,
    @SerialName("item_code") val itemCode: String? = null,
    val candidates: List<BarcodeMatch>? = null,
) {
    fun itemFor(code: String): String? {
        val pool = candidates ?: listOf(this)
        val filtered = pool.filter { candidate ->
            candidate.barcode == null || candidate.barcode == code
        }
        val items = filtered.mapNotNull { it.itemCode?.takeIf { c -> c.isNotEmpty() } }.distinct()
        if (items.size > 1) throw CatalogRepositoryException.AmbiguousBarcode(code)
        return items.firstOrNull()
    }
}

data class ProductSizeSku(
    val itemCode: String,
    val sizeLabel: String? = null,
    val barcode: String? = null,
    val stock: Int,
    val committed: Int = 0,
    val lowStockLevel: Int = CatalogDefaults.LOW_STOCK_THRESHOLD,
    val defaultRate: Double? = null,
    val saleRate: Double? = null,
) {
    val isLowStock: Boolean get() = stock <= lowStockLevel
    val isOutOfStock: Boolean get() = stock <= 0
    val availability: InventoryAvailability get() = InventoryAvailability.classify(stock, lowStockLevel)
    val available: Int get() = max(0, stock - committed)
    val chipLabel: String get() = sizeLabel?.let { "$it · $stock" } ?: stock.toString()
}

data class ProductListing(
    val id: String,
    val productTemplate: String,
    val title: String,
    val optionLabel: String? = null,
    val swatchHex: String? = null,
    val imagePaths: List<String> = emptyList(),
    val imagePath: String? = imagePaths.firstOrNull(),
    val defaultRate: Double? = null,
    val saleRate: Double? = null,
    val currency: String = "USD",
    val isPublished: Boolean = true,
    val sizes: List<ProductSizeSku> = emptyList(),
    val siblingVariantIds: List<String> = listOf(id),
    val publishBlockers: List<String> = emptyList(),
) {
    val variantName: String get() = id

    val fullName: String
        get() = if (optionLabel != null) "$title · $optionLabel" else title

    val price: Double get() = saleRate ?: defaultRate ?: 0.0

    val priceText: String get() = if (price > 0) CurrencyFormatter.formatCompactPrice(price, currency) else "No price"

    val isOnSale: Boolean
        get() = saleRate != null && defaultRate != null && saleRate < defaultRate

    val totalStock: Int get() = sizes.sumOf { max(0, it.stock) }
    val hasMultipleSizes: Boolean get() = sizes.size > 1
    val hasSiblings: Boolean get() = siblingVariantIds.size > 1

    val stockWord: String
        get() = if (hasMultipleSizes && lowStockSizes.isNotEmpty()) "total" else "in stock"

    val lowStockSizes: List<ProductSizeSku>
        get() = if (!isPublished) emptyList() else sizes.filter { it.isLowStock }.sortedBy { it.stock }

    val lowStockSummary: String get() = stockNote.first
    val stockTone: ProductStockTone get() = stockNote.second

    val flagLabel: String?
        get() {
            val lows = lowStockSizes
            if (!hasMultipleSizes || totalStock == 0 || lows.isEmpty()) {
                return lowStockSummary.takeIf { stockTone != ProductStockTone.NORMAL }
            }
            val outs = lows.count { it.isOutOfStock }
            val count = if (outs > 0) outs else lows.size
            return "$count ${if (count == 1) "size" else "sizes"} ${if (outs > 0) "out" else "low"}"
        }

    val subtitle: String
        get() = optionLabel ?: if (hasMultipleSizes) "${sizes.size} sizes" else "Single item"

    fun matches(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        val haystack = buildList {
            add(title)
            optionLabel?.let { add(it) }
            for (s in sizes) {
                s.sizeLabel?.let { add(it) }
                add(s.itemCode)
                s.barcode?.let { add(it) }
            }
        }.joinToString(" ")
        return haystack.contains(trimmed, ignoreCase = true)
    }

    fun size(itemCode: String): ProductSizeSku? = sizes.firstOrNull { it.itemCode == itemCode }

    private val stockNote: Pair<String, ProductStockTone>
        get() {
            if (!isPublished) return "Draft" to ProductStockTone.DRAFT
            val total = totalStock
            if (total == 0) return "Sold out" to ProductStockTone.CRITICAL
            val lows = lowStockSizes
            val outs = lows.filter { it.isOutOfStock }
            if (outs.isNotEmpty()) {
                return if (outs.size == 1 && hasMultipleSizes && outs[0].sizeLabel != null) {
                    "Sold out in ${outs[0].sizeLabel}" to ProductStockTone.CRITICAL
                } else {
                    "${outs.size} sizes sold out" to ProductStockTone.CRITICAL
                }
            }
            if (lows.isNotEmpty()) {
                return when {
                    lows.size == 1 && hasMultipleSizes && lows[0].sizeLabel != null ->
                        "${lows[0].stock} left in ${lows[0].sizeLabel}" to ProductStockTone.WARNING
                    !hasMultipleSizes -> "$total left" to ProductStockTone.WARNING
                    else -> "${lows.size} sizes running low" to ProductStockTone.WARNING
                }
            }
            return "$total in stock" to ProductStockTone.NORMAL
        }
}

data class FlatInventorySku(
    val itemCode: String,
    val variantName: String,
    val productTemplate: String,
    val productTitle: String,
    val optionLabel: String? = null,
    val swatchHex: String? = null,
    val sizeLabel: String? = null,
    val barcode: String? = null,
    val imagePath: String? = null,
    val stock: Int,
    val committed: Int = 0,
    val lowStockLevel: Int = CatalogDefaults.LOW_STOCK_THRESHOLD,
    val isPublished: Boolean = true,
    val defaultRate: Double? = null,
    val saleRate: Double? = null,
    val currency: String = "USD",
) {
    val id: String get() = itemCode
    val isOutOfStock: Boolean get() = stock <= 0
    val isLowStock: Boolean get() = isPublished && stock <= lowStockLevel
    val available: Int get() = max(0, stock - committed)

    val variantSubtitle: String
        get() {
            val parts = listOfNotNull(optionLabel, sizeLabel)
            return if (parts.isEmpty()) "Single item" else parts.joinToString(" · ")
        }

    fun matches(scannedCode: String): Boolean {
        val code = scannedCode.trim()
        if (code.isEmpty()) return false
        return barcode == code || itemCode.equals(code, ignoreCase = true)
    }

    fun matchesQuery(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return listOfNotNull(productTitle, optionLabel, sizeLabel, itemCode, barcode)
            .joinToString(" ")
            .contains(trimmed, ignoreCase = true)
    }

    companion object {
        fun fromListing(listing: ProductListing, size: ProductSizeSku) = FlatInventorySku(
            itemCode = size.itemCode,
            variantName = listing.id,
            productTemplate = listing.productTemplate,
            productTitle = listing.title,
            optionLabel = listing.optionLabel,
            swatchHex = listing.swatchHex,
            sizeLabel = size.sizeLabel,
            barcode = size.barcode,
            imagePath = listing.imagePath,
            stock = size.stock,
            committed = size.committed,
            lowStockLevel = size.lowStockLevel,
            isPublished = listing.isPublished,
            defaultRate = size.defaultRate ?: listing.defaultRate,
            saleRate = size.saleRate ?: listing.saleRate ?: listing.defaultRate,
            currency = listing.currency,
        )
    }
}

sealed class CatalogRepositoryException(message: String) : Exception(message) {
    data class ListingNotFound(val id: String) : CatalogRepositoryException("Product listing $id was not found.")
    data class SkuNotFound(val code: String) : CatalogRepositoryException("No variant matches '$code'.")
    data class AmbiguousBarcode(val code: String) :
        CatalogRepositoryException("Multiple variants share barcode '$code'. Enter the exact item code instead.")

    data object InvalidPrice : CatalogRepositoryException("Price must be greater than zero.")
    data object InvalidQuantity : CatalogRepositoryException("Enter a quantity greater than zero.")
    data object StockDecreaseNotSupported :
        CatalogRepositoryException("Stock can only be increased from the app. Use Stock count on the web dashboard to lower it.")

    data class StockChanged(val stock: Int) :
        CatalogRepositoryException("Stock changed to $stock while you were editing. Open the product again and check the count.")

    data class PublishBlocked(val blockers: List<String>) :
        CatalogRepositoryException(blockers.joinToString("\n").ifEmpty { "Listing cannot be published yet." })

    val userMessage: String get() = message ?: "Catalog update failed."
}
