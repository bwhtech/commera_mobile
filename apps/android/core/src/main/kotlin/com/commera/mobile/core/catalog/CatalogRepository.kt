package com.commera.mobile.core.catalog

import com.commera.mobile.core.networking.CommeraAdminEndpoints
import com.commera.mobile.core.networking.CommeraApiClientProtocol
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.core.networking.CommeraEndpoint
import com.commera.mobile.core.networking.UnconfirmedBookings
import com.commera.mobile.core.networking.post
import com.commera.mobile.core.networking.request
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.min
import kotlin.math.roundToInt

interface CatalogRepository {
    suspend fun fetchListings(): List<ProductListing>
    suspend fun fetchProductListings(productTemplate: String): List<ProductListing>
    suspend fun fetchInventorySKUs(): List<FlatInventorySku>
    suspend fun fetchLowStockSKUs(): List<FlatInventorySku>
    suspend fun lookupSKU(barcode: String): FlatInventorySku?
    suspend fun updatePrice(listing: ProductListing, defaultRate: Double?, saleRate: Double?): ProductListing
    suspend fun setPublished(listing: ProductListing, isPublished: Boolean): ProductListing
    suspend fun adjustStock(sku: FlatInventorySku, mode: StockAdjustMode, quantity: Int): FlatInventorySku
    suspend fun receiveStock(listing: ProductListing, quantityPerSize: Int): ProductListing
}

class LiveCatalogRepository(
    private val client: CommeraApiClientProtocol,
    private val currency: String,
) : CatalogRepository {

    override suspend fun fetchListings(): List<ProductListing> = coroutineScope {
        val inventoryTask = async {
            val page = client.request<AdminInventoryResponse>(CommeraAdminEndpoints.inventory())
            if (page.rows.size >= page.total) page else client.request(CommeraAdminEndpoints.inventory(pageLength = page.total))
        }
        val pricingTask = async {
            try {
                val page = client.request<AdminPricingRowsResponse>(CommeraAdminEndpoints.pricingRows())
                if (page.rows.size >= page.total) page else client.request(CommeraAdminEndpoints.pricingRows(pageLength = page.total))
            } catch (denied: CommeraApiException.ServerErrors) {
                if (denied.statusCode == 403) null else throw denied
            }
        }
        val inventory = inventoryTask.await()
        val pricing = pricingTask.await()
        composeListings(
            inventory = inventory.rows,
            pricing = pricing?.rows ?: emptyList(),
            currency = pricing?.currency ?: currency,
        )
    }

    override suspend fun fetchProductListings(productTemplate: String): List<ProductListing> {
        val product = client.request<AdminProductResponse>(CommeraAdminEndpoints.product(productTemplate))
        return product.makeListings(currency = currency)
    }

    override suspend fun fetchInventorySKUs(): List<FlatInventorySku> =
        fetchListings().flatMap { listing -> listing.sizes.map { FlatInventorySku.fromListing(listing, it) } }

    override suspend fun fetchLowStockSKUs(): List<FlatInventorySku> =
        fetchInventorySKUs()
            .filter { it.isLowStock }
            .sortedWith(compareBy<FlatInventorySku> { it.stock }.thenBy { it.productTitle })

    override suspend fun lookupSKU(barcode: String): FlatInventorySku? {
        val code = barcode.trim()
        if (code.isEmpty()) return null

        val match = try {
            client.request<BarcodeMatch>(CommeraEndpoint.scanBarcode(code))
        } catch (error: CommeraApiException) {
            val status = when (error) {
                is CommeraApiException.ServerErrors -> error.statusCode
                is CommeraApiException.UnexpectedStatusCode -> error.statusCode
                else -> null
            }
            if (status == 403 || status == 404) {
                return inventorySku(itemCode = code, barcode = null) ?: throw error
            }
            throw error
        }

        val item = match.itemFor(code)
        val sku = inventorySku(
            itemCode = item ?: code,
            barcode = if (item == null) null else code,
        )
        // Barcode scanners may report 12-digit UPC-A labels as 13-digit EAN-13 with leading zero.
        if (sku == null && item == null && code.length == 13 && code.startsWith("0") && code.all { it.isDigit() }) {
            return lookupSKU(code.drop(1))
        }
        return sku
    }

    private suspend fun inventorySku(itemCode: String, barcode: String?): FlatInventorySku? {
        var start = 0
        while (true) {
            val response = client.request<AdminInventoryResponse>(
                CommeraAdminEndpoints.inventory(search = itemCode, start = start, pageLength = 100, sorted = true),
            )
            val row = response.rows.firstOrNull { it.itemCode.equals(itemCode, ignoreCase = true) }
            if (row != null) {
                val option = CatalogDefaults.displayValue(row.option)
                return FlatInventorySku(
                    itemCode = row.itemCode,
                    variantName = row.variant,
                    productTemplate = row.productTemplate,
                    productTitle = row.productTitle,
                    optionLabel = option,
                    swatchHex = CatalogSwatchPalette.hex(option),
                    sizeLabel = CatalogDefaults.displayValue(row.size),
                    barcode = barcode,
                    imagePath = row.image,
                    stock = row.stock.roundToInt(),
                    committed = row.committed.roundToInt(),
                    lowStockLevel = row.lowStockLevel,
                    isPublished = row.isPublished,
                    currency = currency,
                )
            }
            start += response.rows.size
            if (response.rows.isEmpty() || start >= response.total) return null
        }
    }

    override suspend fun updatePrice(
        listing: ProductListing,
        defaultRate: Double?,
        saleRate: Double?,
    ): ProductListing {
        if (defaultRate != null && defaultRate <= 0.0) throw CatalogRepositoryException.InvalidPrice
        if (saleRate != null && saleRate <= 0.0) throw CatalogRepositoryException.InvalidPrice
        if (defaultRate == null && saleRate == null) return listing

        val params = linkedMapOf<String, JsonElement>(
            "style_attribute_variant" to JsonPrimitive(listing.id),
        )
        defaultRate?.let { params["default_rate"] = JsonPrimitive(it) }
        saleRate?.let { params["sale_rate"] = JsonPrimitive(it) }

        client.post<JsonElement>(CommeraAdminEndpoints.setVariantPrice, parameters = params)
        return refreshedListing(listing)
    }

    override suspend fun setPublished(listing: ProductListing, isPublished: Boolean): ProductListing {
        client.post<JsonElement>(
            CommeraAdminEndpoints.setVariantPublished,
            parameters = mapOf(
                "style_attribute_variant" to JsonPrimitive(listing.id),
                "publish" to JsonPrimitive(if (isPublished) 1 else 0),
            ),
        )
        return refreshedListing(listing)
    }

    override suspend fun adjustStock(
        sku: FlatInventorySku,
        mode: StockAdjustMode,
        quantity: Int,
    ): FlatInventorySku {
        val target = mode.resultingStock(sku.stock, quantity)
        val delta = target - sku.stock
        if (mode == StockAdjustMode.ADD && quantity <= 0) throw CatalogRepositoryException.InvalidQuantity
        if (mode == StockAdjustMode.SET_EXACT) {
            val latest = refreshedSku(sku.itemCode, sku.variantName, sku.productTemplate)
            if (latest.stock != sku.stock) throw CatalogRepositoryException.StockChanged(latest.stock)
            if (delta == 0) return latest
        }
        if (delta < 0) {
            val count = mapOf("item_code" to JsonPrimitive(sku.itemCode), "quantity" to JsonPrimitive(target), "expected_quantity" to JsonPrimitive(sku.stock))
            client.post<JsonElement>(CommeraAdminEndpoints.setStock, parameters = mapOf("counts" to JsonArray(listOf(JsonObject(count)))))
            return refreshedSku(sku.itemCode, sku.variantName, sku.productTemplate)
        }

        return UnconfirmedBookings.book("receive ${sku.itemCode} $delta onto ${sku.stock}") { requestKey ->
            client.post<JsonElement>(
                CommeraAdminEndpoints.receiveStock,
                parameters = mapOf(
                    "received_quantities" to JsonObject(mapOf(sku.itemCode to JsonPrimitive(delta))),
                    "request_key" to requestKey,
                ),
            )
            refreshedSku(sku.itemCode, sku.variantName, sku.productTemplate)
        }
    }

    override suspend fun receiveStock(listing: ProductListing, quantityPerSize: Int): ProductListing {
        if (quantityPerSize <= 0) throw CatalogRepositoryException.InvalidQuantity
        val quantities = JsonObject(listing.sizes.associate { it.itemCode to JsonPrimitive(quantityPerSize) })
        return UnconfirmedBookings.book("receive ${listing.id} $quantityPerSize onto ${listing.sizes.map { it.stock }}") { requestKey ->
            client.post<JsonElement>(
                CommeraAdminEndpoints.receiveProductStock,
                parameters = mapOf(
                    "style_attribute_variant" to JsonPrimitive(listing.id),
                    "received_quantities" to quantities,
                    "request_key" to requestKey,
                ),
            )
            refreshedListing(listing)
        }
    }

    private suspend fun refreshedListing(listing: ProductListing): ProductListing {
        val listings = fetchProductListings(listing.productTemplate)
        val refreshed = listings.firstOrNull { it.id == listing.id }
            ?: throw CatalogRepositoryException.ListingNotFound(listing.id)
        return if (refreshed.imagePath == null && listing.imagePath != null) {
            refreshed.copy(imagePath = listing.imagePath)
        } else {
            refreshed
        }
    }

    private suspend fun refreshedSku(itemCode: String, variant: String, productTemplate: String): FlatInventorySku {
        val listings = fetchProductListings(productTemplate)
        val listing = listings.firstOrNull { it.id == variant }
            ?: listings.firstOrNull { it.size(itemCode) != null }
            ?: throw CatalogRepositoryException.SkuNotFound(itemCode)
        val size = listing.size(itemCode) ?: throw CatalogRepositoryException.SkuNotFound(itemCode)
        return FlatInventorySku.fromListing(listing, size)
    }

    companion object {
        fun composeListings(
            inventory: List<AdminInventoryRow>,
            pricing: List<AdminPricingRow>,
            currency: String,
        ): List<ProductListing> {
            val rowsByVariant = linkedMapOf<String, MutableList<AdminInventoryRow>>()
            for (row in inventory) {
                rowsByVariant.getOrPut(row.variant) { mutableListOf() }.add(row)
            }

            val templateByVariant = mutableMapOf<String, String>()
            val variantsByTemplate = linkedMapOf<String, MutableList<String>>()
            for ((variant, rows) in rowsByVariant) {
                val template = rows.firstOrNull()?.productTemplate ?: continue
                templateByVariant[variant] = template
                variantsByTemplate.getOrPut(template) { mutableListOf() }.add(variant)
            }

            val pricingByVariant = pricing.associateBy { it.name }
            val templateOrder = mutableListOf<String>()
            for (row in pricing) {
                val template = templateByVariant[row.name]
                if (template != null && template !in templateOrder) {
                    templateOrder.add(template)
                }
            }
            for (template in variantsByTemplate.keys) {
                if (template !in templateOrder) templateOrder.add(template)
            }

            return templateOrder.flatMap { template ->
                val siblings = variantsByTemplate[template] ?: emptyList()
                siblings.mapNotNull { variant ->
                    val rows = rowsByVariant[variant] ?: return@mapNotNull null
                    val first = rows.firstOrNull() ?: return@mapNotNull null
                    val price = pricingByVariant[variant]
                    val sizes = rows.map { row ->
                        ProductSizeSku(
                            itemCode = row.itemCode,
                            sizeLabel = CatalogDefaults.displayValue(row.size),
                            stock = row.stock.roundToInt(),
                            committed = row.committed.roundToInt(),
                            lowStockLevel = row.lowStockLevel,
                            defaultRate = if (price?.sku == row.itemCode) price.defaultRate else null,
                            saleRate = if (price?.sku == row.itemCode) price.saleRate else null,
                        )
                    }
                    val optionLabel = CatalogDefaults.displayValue(first.option)
                    val resolvedImage = rows.firstNotNullOfOrNull { it.image } ?: price?.image
                    ProductListing(
                        id = variant,
                        productTemplate = template,
                        title = first.productTitle,
                        optionLabel = optionLabel,
                        swatchHex = CatalogSwatchPalette.hex(optionLabel),
                        imagePaths = listOfNotNull(resolvedImage),
                        imagePath = resolvedImage,
                        defaultRate = price?.defaultRate,
                        saleRate = price?.saleRate,
                        currency = currency,
                        isPublished = first.isPublished,
                        sizes = sizes,
                        siblingVariantIds = siblings,
                    )
                }
            }
        }
    }
}

object DemoCatalogSeed {
    const val CURRENCY = "USD"
    const val LOW_STOCK_LEVEL = 5

    private data class UnitSeed(val size: String?, val stock: Int, val code: String)
    private data class GroupSeed(
        val label: String?,
        val swatch: String?,
        val price: Double,
        val active: Boolean,
        val photo: String?,
        val units: List<UnitSeed>,
    )

    private data class ProductSeed(val name: String, val groups: List<GroupSeed>)

    fun makeListings(): List<ProductListing> {
        val products = listOf(
            ProductSeed(
                "Studio Chair",
                listOf(
                    GroupSeed("Black", "#2b2d30", 189.0, true, "chair", listOf(UnitSeed(null, 12, "8901003110"))),
                ),
            ),
            ProductSeed(
                "Dome Pendant",
                listOf(
                    GroupSeed("Brass", "#b0894f", 145.0, true, "pendant", listOf(UnitSeed("Small", 9, "8901003120"), UnitSeed("Large", 3, "8901003121"))),
                    GroupSeed("White", "#eceae4", 145.0, true, "pendant-white", listOf(UnitSeed("Small", 14, "8901003122"), UnitSeed("Large", 8, "8901003123"))),
                ),
            ),
            ProductSeed(
                "Round Vase",
                listOf(
                    GroupSeed("Ivory", "#e8e0d2", 68.0, true, "vase", listOf(UnitSeed("Medium", 11, "8901003124"), UnitSeed("Large", 0, "8901003125"))),
                ),
            ),
            ProductSeed(
                "Desk Planter",
                listOf(
                    GroupSeed("Mint", "#a9dccb", 24.0, true, "planter", listOf(UnitSeed("Small", 26, "8901003126"), UnitSeed("Large", 12, "8901003127"))),
                ),
            ),
            ProductSeed(
                "Everyday Mug",
                listOf(
                    GroupSeed("White", "#eceae4", 18.0, true, "mug", listOf(UnitSeed(null, 40, "8901003130"))),
                ),
            ),
            ProductSeed(
                "Velvet Sofa",
                listOf(
                    GroupSeed("Forest", "#1f4f47", 1290.0, true, "sofa", listOf(UnitSeed("2 seat", 4, "8901003140"), UnitSeed("3 seat", 6, "8901003141"))),
                ),
            ),
            ProductSeed(
                "Dining Chair",
                listOf(
                    GroupSeed("Dove", "#8d8a88", 165.0, true, "dining", listOf(UnitSeed(null, 22, "8901003142"))),
                ),
            ),
            ProductSeed(
                "Stoneware Cups",
                listOf(
                    GroupSeed("Sand", "#d8c3a0", 42.0, true, "cups", listOf(UnitSeed("Set of 2", 18, "8901003150"), UnitSeed("Set of 4", 3, "8901003151"))),
                ),
            ),
            ProductSeed(
                "Task Lamp",
                listOf(
                    GroupSeed("Graphite", "#4b4d50", 95.0, true, "task", listOf(UnitSeed(null, 16, "8901003152"))),
                ),
            ),
            ProductSeed(
                "Wood Stool",
                listOf(
                    GroupSeed("Grey", "#b9bcc0", 79.0, true, "stool", listOf(UnitSeed(null, 13, "8901003160"))),
                ),
            ),
            ProductSeed(
                "Amber Candle",
                listOf(
                    GroupSeed(null, null, 28.0, true, "candle", listOf(UnitSeed(null, 5, "8901003170"))),
                ),
            ),
            ProductSeed(
                "Steel Bottle",
                listOf(
                    GroupSeed("Sage", "#5f8a6b", 32.0, false, "bottle", listOf(UnitSeed("500 ml", 21, "8901003180"), UnitSeed("750 ml", 17, "8901003181"))),
                ),
            ),
            ProductSeed(
                "The Product-Minded Engineer",
                listOf(
                    GroupSeed(null, null, 18.0, true, null, listOf(UnitSeed(null, 10, "X002H650WL"))),
                ),
            ),
        )

        return products.flatMap { product ->
            val slug = slugify(product.name)
            val template = "ITEM-$slug"
            val ids = product.groups.map { group ->
                group.label?.let { "SAV-$slug-${slugify(it)}" } ?: "SAV-$slug"
            }
            ids.zip(product.groups).map { (id, group) ->
                ProductListing(
                    id = id,
                    productTemplate = template,
                    title = product.name,
                    optionLabel = group.label,
                    swatchHex = group.swatch,
                    imagePaths = listOfNotNull(group.photo?.let { "file:///android_asset/demo/$it.webp" }),
                    defaultRate = group.price,
                    currency = CURRENCY,
                    isPublished = group.active,
                    sizes = group.units.map { unit ->
                        ProductSizeSku(
                            itemCode = unit.code,
                            sizeLabel = unit.size,
                            barcode = unit.code,
                            stock = unit.stock,
                            lowStockLevel = LOW_STOCK_LEVEL,
                            defaultRate = group.price,
                        )
                    },
                    siblingVariantIds = ids,
                )
            }
        }
    }

    fun makeSkus(): List<FlatInventorySku> =
        makeListings().flatMap { listing -> listing.sizes.map { FlatInventorySku.fromListing(listing, it) } }

    private fun slugify(value: String): String =
        value.uppercase().split(Regex("[^A-Z0-9]+")).filter { it.isNotEmpty() }.joinToString("-")
}

class DemoCatalogRepository(
    initialListings: List<ProductListing> = DemoCatalogSeed.makeListings(),
) : CatalogRepository {
    private val mutex = Mutex()
    private val listings = initialListings.toMutableList()

    override suspend fun fetchListings(): List<ProductListing> = mutex.withLock { listings.toList() }

    override suspend fun fetchProductListings(productTemplate: String): List<ProductListing> = mutex.withLock {
        val matches = listings.filter { it.productTemplate == productTemplate }
        if (matches.isEmpty()) throw CatalogRepositoryException.ListingNotFound(productTemplate)
        matches
    }

    override suspend fun fetchInventorySKUs(): List<FlatInventorySku> = mutex.withLock { flatSkus() }

    override suspend fun fetchLowStockSKUs(): List<FlatInventorySku> = mutex.withLock {
        flatSkus().withIndex()
            .filter { it.value.isLowStock }
            .sortedWith(compareBy<IndexedValue<FlatInventorySku>> { it.value.stock }.thenBy { it.index })
            .map { it.value }
    }

    override suspend fun lookupSKU(barcode: String): FlatInventorySku? = mutex.withLock {
        flatSkus().firstOrNull { it.matches(barcode) }
    }

    override suspend fun updatePrice(
        listing: ProductListing,
        defaultRate: Double?,
        saleRate: Double?,
    ): ProductListing = mutex.withLock {
        if (defaultRate != null && defaultRate <= 0.0) throw CatalogRepositoryException.InvalidPrice
        if (saleRate != null && saleRate <= 0.0) throw CatalogRepositoryException.InvalidPrice

        mutateListing(listing.id) { stored ->
            stored.copy(
                defaultRate = defaultRate ?: stored.defaultRate,
                saleRate = saleRate ?: stored.saleRate,
                sizes = stored.sizes.map { s ->
                    s.copy(
                        defaultRate = defaultRate ?: s.defaultRate,
                        saleRate = saleRate ?: s.saleRate,
                    )
                },
            )
        }
    }

    override suspend fun setPublished(listing: ProductListing, isPublished: Boolean): ProductListing = mutex.withLock {
        mutateListing(listing.id) { it.copy(isPublished = isPublished) }
    }

    override suspend fun adjustStock(
        sku: FlatInventorySku,
        mode: StockAdjustMode,
        quantity: Int,
    ): FlatInventorySku = mutex.withLock {
        if (mode == StockAdjustMode.ADD && quantity <= 0) throw CatalogRepositoryException.InvalidQuantity
        if (mode == StockAdjustMode.SET_EXACT && quantity < 0) throw CatalogRepositoryException.InvalidQuantity

        val listingIndex = listings.indexOfFirst { it.size(sku.itemCode) != null }
        if (listingIndex < 0) throw CatalogRepositoryException.SkuNotFound(sku.itemCode)
        val existing = listings[listingIndex]
        val sizeIndex = existing.sizes.indexOfFirst { it.itemCode == sku.itemCode }
        if (sizeIndex < 0) throw CatalogRepositoryException.SkuNotFound(sku.itemCode)

        val current = existing.sizes[sizeIndex]
        val updatedStock = min(99_999, mode.resultingStock(current.stock, quantity))
        val updatedSizes = existing.sizes.toMutableList().apply {
            set(sizeIndex, current.copy(stock = updatedStock))
        }
        val updatedListing = existing.copy(sizes = updatedSizes)
        listings[listingIndex] = updatedListing
        FlatInventorySku.fromListing(updatedListing, updatedSizes[sizeIndex])
    }

    override suspend fun receiveStock(listing: ProductListing, quantityPerSize: Int): ProductListing = mutex.withLock {
        if (quantityPerSize <= 0) throw CatalogRepositoryException.InvalidQuantity
        mutateListing(listing.id) { stored ->
            stored.copy(
                sizes = stored.sizes.map { s -> s.copy(stock = min(99_999, s.stock + quantityPerSize)) },
            )
        }
    }

    private fun flatSkus(): List<FlatInventorySku> =
        listings.flatMap { listing -> listing.sizes.map { FlatInventorySku.fromListing(listing, it) } }

    private fun mutateListing(id: String, transform: (ProductListing) -> ProductListing): ProductListing {
        val idx = listings.indexOfFirst { it.id == id }
        if (idx < 0) throw CatalogRepositoryException.ListingNotFound(id)
        val updated = transform(listings[idx])
        listings[idx] = updated
        return updated
    }
}
