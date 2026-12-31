package com.commera.mobile.ui.features.products

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.commera.mobile.core.catalog.CatalogRepository
import com.commera.mobile.core.catalog.CatalogRepositoryException
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.core.catalog.StockAdjustMode
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.ui.components.ToastMessage
import kotlinx.coroutines.CancellationException

private const val LIST_VIEW_KEY = "commera.productsListView"

@Stable
class ProductsState(
    private val prefs: SharedPreferences,
    initialTab: ProductTabFilter = ProductTabFilter.ALL,
) {
    var selectedTab by mutableStateOf(initialTab)
    var isListView by mutableStateOf(prefs.getBoolean(LIST_VIEW_KEY, false))
        private set
    var listings by mutableStateOf<List<ProductListing>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
    var toast by mutableStateOf<ToastMessage?>(null)

    private var isShowingSaved = false
    private var repository: CatalogRepository? = null
    private var loadedStoreOrigin: String? = null

    fun toggleLayout() {
        isListView = !isListView
        prefs.edit().putBoolean(LIST_VIEW_KEY, isListView).apply()
    }

    val showsRows: Boolean get() = !hasLoaded || errorMessage != null || selectedTab.showsSkuRows || isListView

    val filteredListings: List<ProductListing> get() = listingsIn(selectedTab)

    fun listingsIn(tab: ProductTabFilter): List<ProductListing> = listings.filter { listing ->
        when (tab) {
            ProductTabFilter.ALL -> true
            ProductTabFilter.ACTIVE -> listing.isPublished
            ProductTabFilter.LOW_STOCK -> listing.lowStockSizes.isNotEmpty()
            ProductTabFilter.DRAFT -> !listing.isPublished
        }
    }

    val lowStockSkus: List<FlatInventorySku>
        get() = listings
            .flatMap { l -> l.sizes.map { FlatInventorySku.fromListing(l, it) } }
            .filter { it.isLowStock }
            .sortedWith(compareBy<FlatInventorySku> { it.stock }.thenBy { it.productTitle })

    val lowStockBannerText: String
        get() {
            val count = lowStockSkus.size
            return if (count == 1) "1 item low on stock" else "$count items low on stock"
        }

    suspend fun load(repo: CatalogRepository, storeOrigin: String?, saved: CatalogRepository? = null) {
        repository = repo
        if (loadedStoreOrigin != storeOrigin) {
            listings = emptyList()
            hasLoaded = false
            errorMessage = null
        }
        isLoading = true
        try {
            if (!hasLoaded && saved != null) {
                runCatching { saved.fetchListings() }.onSuccess {
                    show(it, isSaved = true)
                    loadedStoreOrigin = storeOrigin
                }
            }
            show(repo.fetchListings(), isSaved = false)
            loadedStoreOrigin = storeOrigin
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = formatCatalogError(e)
            if (!hasLoaded) errorMessage = msg else if (e !is CommeraApiException.Offline) toast = ToastMessage(msg)
        } finally {
            isLoading = false
        }
    }

    suspend fun refresh() {
        val repo = repository ?: return
        isLoading = true
        try {
            show(repo.fetchListings(), isSaved = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is CommeraApiException.Offline) toast = ToastMessage(formatCatalogError(e))
        } finally {
            isLoading = false
        }
    }

    private fun show(items: List<ProductListing>, isSaved: Boolean) {
        listings = items
        isShowingSaved = isSaved
        hasLoaded = true
        errorMessage = null
    }

    suspend fun adjustStock(sku: FlatInventorySku, mode: StockAdjustMode, quantity: Int) {
        val repo = repository ?: return
        if (isShowingSaved) throw CommeraApiException.Offline
        val updated = repo.adjustStock(sku, mode, quantity)
        listings = listings.map { listing ->
            if (listing.id != updated.variantName && listing.size(updated.itemCode) == null) {
                listing
            } else {
                listing.copy(
                    sizes = listing.sizes.map { size ->
                        if (size.itemCode == updated.itemCode) {
                            size.copy(stock = updated.stock, committed = updated.committed)
                        } else {
                            size
                        }
                    },
                )
            }
        }
        toast = ToastMessage("Stock updated · ${updated.stock} in stock", isSuccess = true)
    }

    fun setPreviewListingsForTesting(items: List<ProductListing>) {
        listings = items
        hasLoaded = true
        errorMessage = null
    }
}

@Stable
class EditProductState(private val initialListingId: String) {
    var siblings by mutableStateOf<List<ProductListing>>(emptyList())
        private set
    var currentId by mutableStateOf(initialListingId)
        private set
    var draftPriceText by mutableStateOf("0")
    var draftPublished by mutableStateOf(false)
    var draftStocks by mutableStateOf<Map<String, Int>>(emptyMap())
    var isLoading by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var loadErrorMessage by mutableStateOf<String?>(null)
    var errorMessage by mutableStateOf<String?>(null)
    var toast by mutableStateOf<ToastMessage?>(null)

    private var repository: CatalogRepository? = null

    val listing: ProductListing? get() = siblings.firstOrNull { it.id == currentId }
    val isShowingInitialListing: Boolean get() = currentId == initialListingId
    val draftPrice: Double get() = draftPriceText.trim().toDoubleOrNull() ?: 0.0

    val hasPriceChange: Boolean
        get() {
            val current = listing ?: return false
            return kotlin.math.abs(draftPrice - current.price) > 0.0001
        }

    val hasChanges: Boolean
        get() {
            val current = listing ?: return false
            return hasPriceChange ||
                draftPublished != current.isPublished ||
                current.sizes.any { (draftStocks[it.itemCode] ?: it.stock) != it.stock }
        }

    val draftTotalStock: Int
        get() {
            val current = listing ?: return 0
            return current.sizes.sumOf { maxOf(0, draftStocks[it.itemCode] ?: it.stock) }
        }

    fun draftStockFor(itemCode: String): Int =
        draftStocks[itemCode] ?: listing?.size(itemCode)?.stock ?: 0

    fun setDraftStock(itemCode: String, quantity: Int) {
        draftStocks = draftStocks + (itemCode to quantity)
        errorMessage = null
    }

    suspend fun load(repo: CatalogRepository) {
        repository = repo
        if (hasLoaded) return
        isLoading = true
        try {
            val all = repo.fetchListings()
            val base = all.firstOrNull { it.id == initialListingId }
                ?: throw CatalogRepositoryException.ListingNotFound(initialListingId)
            val family = runCatching { repo.fetchProductListings(base.productTemplate) }
                .getOrElse { all.filter { l -> l.productTemplate == base.productTemplate } }
                .ifEmpty { listOf(base) }
            val ordered = family.sortedBy { l ->
                val idx = base.siblingVariantIds.indexOf(l.id)
                if (idx >= 0) idx else Int.MAX_VALUE
            }.toMutableList()
            if (ordered.none { it.id == currentId }) ordered.add(0, base)
            siblings = ordered
            resetDraft()
            loadErrorMessage = null
            hasLoaded = true
        } catch (e: Exception) {
            loadErrorMessage = formatCatalogError(e)
        } finally {
            isLoading = false
        }
    }

    fun selectSibling(siblingId: String) {
        if (siblingId == currentId || siblings.none { it.id == siblingId }) return
        currentId = siblingId
        errorMessage = null
        resetDraft()
    }

    suspend fun save() {
        if (isSaving) return
        val repo = repository ?: return
        var current = listing ?: return
        if (!hasChanges) {
            toast = ToastMessage("No changes to save")
            return
        }
        val price = draftPrice
        if (hasPriceChange && price <= 0.0) {
            errorMessage = CatalogRepositoryException.InvalidPrice.userMessage
            return
        }
        if (current.sizes.any { draftStockFor(it.itemCode) < it.stock }) {
            errorMessage = CatalogRepositoryException.StockDecreaseNotSupported.userMessage
            return
        }

        isSaving = true
        errorMessage = null
        try {
            if (hasPriceChange) {
                val isSalePrice = current.saleRate != null
                current = repo.updatePrice(
                    listing = current,
                    defaultRate = if (isSalePrice) null else price,
                    saleRate = if (isSalePrice) price else null,
                )
                replace(current)
            }
            if (draftPublished != current.isPublished) {
                current = repo.setPublished(current, draftPublished)
                replace(current)
            }
            for (size in current.sizes) {
                val target = draftStocks[size.itemCode] ?: size.stock
                if (target == size.stock) continue
                val updated = repo.adjustStock(
                    sku = FlatInventorySku.fromListing(current, size),
                    mode = StockAdjustMode.SET_EXACT,
                    quantity = target,
                )
                current = current.copy(
                    sizes = current.sizes.map { s ->
                        if (s.itemCode == size.itemCode) s.copy(stock = updated.stock, committed = updated.committed) else s
                    },
                )
                replace(current)
            }
            resetDraft()
            toast = ToastMessage("Changes saved", isSuccess = true)
        } catch (e: Exception) {
            errorMessage = formatCatalogError(e)
        } finally {
            isSaving = false
        }
    }

    suspend fun addStockToAll(quantity: Int) {
        val repo = repository ?: return
        val current = listing ?: return
        val updated = repo.receiveStock(current, quantity)
        val nextStocks = draftStocks.toMutableMap()
        current.sizes.forEach { size ->
            nextStocks[size.itemCode] = minOf(99_999, (nextStocks[size.itemCode] ?: size.stock) + quantity)
        }
        draftStocks = nextStocks
        replace(updated)
        errorMessage = null
        toast = ToastMessage("Added $quantity to all ${updated.sizes.size} sizes", isSuccess = true)
    }

    private fun resetDraft() {
        val current = listing ?: return
        val whole = current.price.toLong().toDouble() == current.price
        draftPriceText = if (current.price <= 0.0) "" else if (whole) current.price.toLong().toString() else current.price.toString()
        draftPublished = current.isPublished
        draftStocks = current.sizes.associate { it.itemCode to it.stock }
    }

    private fun replace(updated: ProductListing) {
        siblings = siblings.map { if (it.id == updated.id) updated else it }
    }
}

fun formatCatalogError(error: Throwable): String = when (error) {
    is CatalogRepositoryException -> error.userMessage
    is CommeraApiException -> error.userMessage
    else -> error.message ?: "Something went wrong."
}
