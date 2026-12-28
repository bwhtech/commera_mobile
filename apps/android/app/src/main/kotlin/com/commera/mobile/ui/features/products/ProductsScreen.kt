package com.commera.mobile.ui.features.products

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.catalog.ProductSizeSku
import com.commera.mobile.core.catalog.ProductStockTone
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.FilterTabStrip
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.LoaderIllustration
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.SearchFieldBar
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.components.SwatchDot
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.textColor
import com.commera.mobile.ui.components.toPillTone
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductsScreen(
    state: ProductsState,
    onOpenProduct: (listingId: String, focusSku: String?) -> Unit,
    onOpenScanner: () -> Unit,
    scrollToTop: Flow<Unit> = emptyFlow(),
) {
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    val storeOrigin = session.activeStore?.siteOrigin
    var restockSku by remember { mutableStateOf<FlatInventorySku?>(null) }

    LaunchedEffect(storeOrigin) {
        if (session.activeStore != null) {
            state.load(session.makeCatalogRepository(), storeOrigin)
        }
    }

    LaunchedEffect(scrollToTop) {
        scrollToTop.collect {
            launch { listState.animateScrollToItem(0) }
            launch { gridState.animateScrollToItem(0) }
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2400)
            state.toastMessage = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .statusBarsPadding(),
    ) {
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.hasLoaded,
            onRefresh = { scope.launch { state.refresh() } },
            modifier = Modifier.fillMaxSize(),
        ) {
            if (!state.hasLoaded || state.errorMessage != null || state.selectedTab.showsSkuRows || state.isListView) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    item(key = "header") {
                        ProductsHeader(
                            isListView = state.isListView,
                            showsLayoutToggle = !state.selectedTab.showsSkuRows,
                            onToggleLayout = { state.isListView = !state.isListView },
                            onOpenScanner = onOpenScanner,
                        )
                    }
                    item(key = "search") {
                        SearchFieldBar(
                            query = state.searchText,
                            onQueryChange = { state.searchText = it },
                            placeholder = state.searchPrompt,
                            modifier = Modifier
                                .padding(horizontal = CommeraSpacing.xl)
                                .padding(top = CommeraSpacing.md),
                        )
                    }
                    stickyHeader(key = "tabs") {
                        ProductFilterTabs(state) {
                            if (listState.firstVisibleItemIndex > 2) scope.launch { listState.scrollToItem(2) }
                        }
                    }

                    when {
                        state.isLoading && !state.hasLoaded -> {
                            item(key = "loading") {
                                CommeraLoadingView(
                                    title = "Loading catalog",
                                    illustration = LoaderIllustration.CATALOG_SHUFFLE,
                                    modifier = Modifier.padding(top = 40.dp),
                                )
                            }
                        }
                        state.errorMessage != null && !state.hasLoaded -> {
                            item(key = "error") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = CommeraSpacing.xl, vertical = 48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text("Couldn't load products", color = colors.ink, style = MaterialTheme.typography.titleMedium)
                                    Text(state.errorMessage.orEmpty(), color = colors.sub, style = MaterialTheme.typography.bodyMedium)
                                    Button(
                                        onClick = { scope.launch { state.load(session.makeCatalogRepository(), storeOrigin) } },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.ink, contentColor = colors.paper),
                                    ) {
                                        Text("Try again")
                                    }
                                }
                            }
                        }
                        state.selectedTab.showsSkuRows -> {
                            val skus = state.filteredLowStockSkus
                            if (skus.isEmpty()) {
                                item(key = "empty_low") {
                                    ProductsEmptyNotice(
                                        title = if (state.hasSearchQuery) "No results" else "No low-stock variants",
                                        subtitle = if (state.hasSearchQuery) {
                                            "Try searching for a different SKU or product name."
                                        } else {
                                            "Every published size is above its low-stock level."
                                        },
                                    )
                                }
                            } else {
                                item(key = "low_banner") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = CommeraSpacing.xl)
                                            .padding(top = CommeraSpacing.md, bottom = CommeraSpacing.xs),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(state.lowStockBannerText, color = colors.sub, style = MaterialTheme.typography.bodyMedium)
                                        Text("Tap + to restock", color = colors.sub, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                itemsIndexed(skus, key = { _, s -> s.id }) { idx, sku ->
                                    Column(modifier = Modifier.padding(horizontal = CommeraSpacing.xl)) {
                                        if (idx > 0) MerchantHairlineDivider()
                                        LowStockSkuRow(
                                            sku = sku,
                                            onOpenEditor = { onOpenProduct(sku.variantName, sku.itemCode) },
                                            onRestock = { restockSku = sku },
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            val items = state.filteredListings
                            if (items.isEmpty()) {
                                item(key = "empty_list") { EmptyProductListings(state) }
                            } else {
                                itemsIndexed(items, key = { _, l -> l.id }) { idx, listing ->
                                    Column(modifier = Modifier.padding(horizontal = CommeraSpacing.xl)) {
                                        if (idx > 0) MerchantHairlineDivider()
                                        ProductListRow(
                                            listing = listing,
                                            onClick = { onOpenProduct(listing.id, null) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "spacer") { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                val listings = state.filteredListings
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 44.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(span = { GridItemSpan(2) }, key = "grid_header_block") {
                        Column {
                            ProductsHeader(
                                isListView = state.isListView,
                                showsLayoutToggle = !state.selectedTab.showsSkuRows,
                                onToggleLayout = { state.isListView = !state.isListView },
                                onOpenScanner = onOpenScanner,
                            )
                            SearchFieldBar(
                                query = state.searchText,
                                onQueryChange = { state.searchText = it },
                                placeholder = state.searchPrompt,
                                modifier = Modifier
                                    .padding(horizontal = CommeraSpacing.xl)
                                    .padding(top = CommeraSpacing.md),
                            )
                        }
                    }

                    stickyHeader(key = "tabs") {
                        ProductFilterTabs(state) {
                            if (gridState.firstVisibleItemIndex > 1) scope.launch { gridState.scrollToItem(1) }
                        }
                    }

                    if (listings.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "empty_grid") { EmptyProductListings(state) }
                    }
                    itemsIndexed(listings, key = { _, listing -> listing.id }) { index, listing ->
                        val colIndex = index % 2
                        ProductGridCard(
                            listing = listing,
                            onClick = { onOpenProduct(listing.id, null) },
                            modifier = Modifier.padding(
                                start = if (colIndex == 0) CommeraSpacing.xl else 0.dp,
                                end = if (colIndex == 1) CommeraSpacing.xl else 0.dp,
                                top = CommeraSpacing.md,
                                bottom = 10.dp,
                            ),
                        )
                    }
                }
            }
        }

        ToastBanner(
            message = state.toastMessage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 44.dp),
        )
    }

    val targetSku = restockSku
    if (targetSku != null) {
        StockAdjustSheet(
            sku = targetSku,
            onSubmit = { mode, qty -> state.adjustStock(targetSku, mode, qty) },
            onDismiss = { restockSku = null },
        )
    }
}

@Composable
private fun ProductFilterTabs(state: ProductsState, onSelected: () -> Unit) {
    FilterTabStrip(
        tabs = ProductTabFilter.entries,
        selectedTab = state.selectedTab,
        titleFor = { it.title },
        onSelect = {
            state.selectedTab = it
            onSelected()
        },
        modifier = Modifier.background(CommeraThemeTokens.colors.paper).padding(vertical = 6.dp),
    )
}

@Composable
private fun ProductsHeader(
    isListView: Boolean,
    showsLayoutToggle: Boolean,
    onToggleLayout: () -> Unit,
    onOpenScanner: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CommeraSpacing.xl)
            .padding(top = CommeraSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
    ) {
        Text(
            text = "Products",
            color = colors.ink,
            style = MaterialTheme.typography.displaySmall.copy(letterSpacing = (-0.6).sp),
            modifier = Modifier.weight(1f),
        )
        if (showsLayoutToggle) {
            IconCircleButton(
                contentDescription = if (isListView) "Show as grid" else "Show as list",
                iconRes = if (isListView) R.drawable.ic_commera_layout_grid else R.drawable.ic_commera_list,
                onClick = onToggleLayout,
                modifier = Modifier.testTag("toggleProductLayoutButton"),
            )
        }
        IconCircleButton(
            contentDescription = "Scan inventory",
            iconRes = R.drawable.ic_commera_scan_barcode,
            onClick = onOpenScanner,
            modifier = Modifier.testTag("openScannerButton"),
        )
    }
}

@Composable
private fun ProductGridCard(
    listing: ProductListing,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.16f),
        ) {
            AuthenticatedProductImage(
                path = listing.imagePath,
                swatchHex = listing.swatchHex,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 16.dp,
            )
            listing.flagLabel?.let { flag ->
                StatusPill(
                    text = flag,
                    tone = listing.stockTone.toPillTone(),
                    showsDot = false,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(CommeraSpacing.sm),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = listing.title,
            color = colors.ink,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SwatchDot(hex = listing.swatchHex)
            Text(
                text = listing.subtitle,
                color = colors.sub,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val priceFormatted = CurrencyFormatter.formatCompactPrice(listing.price, listing.currency)
        val defaultRate = listing.defaultRate
        if (listing.isOnSale && defaultRate != null) {
            Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = priceFormatted,
                        color = colors.ink,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    )
                    Text(
                        text = CurrencyFormatter.formatCompactPrice(defaultRate, listing.currency),
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = TextDecoration.LineThrough,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
                Text(
                    text = listing.lowStockSummary,
                    color = listing.stockTone.textColor(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            val stockScope = when {
                !listing.hasMultipleSizes || listing.lowStockSizes.isEmpty() -> "in stock"
                listing.sizes.any { it.isOutOfStock } -> "in other sizes"
                else -> "across all sizes"
            }
            Text(
                text = if (listing.totalStock > 0) "$priceFormatted · ${listing.totalStock} $stockScope" else priceFormatted,
                color = colors.ink,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductListRow(
    listing: ProductListing,
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick)
            .padding(vertical = CommeraSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        AuthenticatedProductImage(
            path = listing.imagePath,
            swatchHex = listing.swatchHex,
            modifier = Modifier.size(56.dp),
            cornerRadius = 12.dp,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = listing.title,
                color = colors.ink,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SwatchDot(hex = listing.swatchHex)
                val parts = buildList {
                    listing.optionLabel?.let { add(it) }
                    add(CurrencyFormatter.formatCompactPrice(listing.price, listing.currency))
                    if (!listing.hasMultipleSizes) add(listing.lowStockSummary)
                }
                Text(
                    text = parts.joinToString(" · "),
                    color = if (listing.hasMultipleSizes) colors.sub else listing.stockTone.textColor(),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (listing.hasMultipleSizes) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listing.sizes.take(4).forEach { size ->
                        SizeStockChip(size)
                    }
                    if (listing.sizes.size > 4) {
                        Text(
                            text = "+${listing.sizes.size - 4}",
                            color = colors.sub,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
        if (!listing.isPublished) {
            StatusPill(text = "Draft", tone = StatusPillTone.GRAY, showsDot = false)
        }
        Icon(
            painter = painterResource(R.drawable.ic_commera_chevron_right),
            contentDescription = null,
            tint = colors.sub,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SizeStockChip(size: ProductSizeSku) {
    val colors = CommeraThemeTokens.colors
    val (bg, fg) = when {
        size.isOutOfStock -> colors.rose to colors.bad
        size.isLowStock -> colors.yellow to colors.warn
        else -> colors.light to colors.sub
    }
    Text(
        text = size.chipLabel,
        color = fg,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun LowStockSkuRow(
    sku: FlatInventorySku,
    onOpenEditor: () -> Unit,
    onRestock: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val tone = if (sku.isOutOfStock) StatusPillTone.RED else StatusPillTone.GOLD

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CommeraSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenEditor),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            AuthenticatedProductImage(
                path = sku.imagePath,
                swatchHex = sku.swatchHex,
                modifier = Modifier.size(56.dp),
                cornerRadius = 12.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = sku.productTitle,
                    color = colors.ink,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (sku.optionLabel != null) SwatchDot(hex = sku.swatchHex)
                    val subtitle = buildList {
                        add(sku.variantSubtitle)
                        sku.saleRate?.let { add(CurrencyFormatter.formatCompactPrice(it, sku.currency)) }
                    }.joinToString(" · ")
                    Text(
                        text = subtitle,
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tone.background())
                .clickable(onClick = onRestock)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (sku.isOutOfStock) "Sold out" else "${sku.stock} left",
                color = tone.foreground(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Icon(
                painter = painterResource(R.drawable.ic_commera_plus),
                contentDescription = "Restock",
                tint = tone.foreground(),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun EmptyProductListings(state: ProductsState) {
    if (state.hasSearchQuery) {
        ProductsEmptyNotice("No matching products", "Try a different name, color, or size.")
    } else {
        ProductsEmptyNotice("No products", "Nothing to show in ${state.selectedTab.title}.")
    }
}

@Composable
private fun ProductsEmptyNotice(title: String, subtitle: String) {
    val colors = CommeraThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CommeraSpacing.xl, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = colors.ink, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(subtitle, color = colors.sub, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
