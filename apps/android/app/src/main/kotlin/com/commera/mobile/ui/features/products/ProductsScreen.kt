package com.commera.mobile.ui.features.products

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.catalog.ProductSizeSku
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.FilterTabStrip
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.LoadingLayout
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.QuickAction
import com.commera.mobile.ui.components.QuickActionsBox
import com.commera.mobile.ui.components.ScrollEdge
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.components.SwatchDot
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.fadesInAfter
import com.commera.mobile.ui.components.stockLine
import com.commera.mobile.ui.components.textColor
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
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
    onOpenSearch: () -> Unit,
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

    LaunchedEffect(storeOrigin, session.reconnects) {
        if (session.activeStore != null) {
            state.load(session.makeCatalogRepository(), storeOrigin, session.savedCatalogRepository())
        }
    }

    LaunchedEffect(scrollToTop) {
        scrollToTop.collect {
            launch { listState.animateScrollToItem(0) }
            launch { gridState.animateScrollToItem(0) }
        }
    }

    LaunchedEffect(state.toast) {
        if (state.toast != null) {
            delay(2400)
            state.toast = null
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
            Column(Modifier.fillMaxSize()) {
                ProductsHeader(
                    state = state,
                    onOpenSearch = onOpenSearch,
                    onOpenScanner = onOpenScanner,
                    onTabSelected = {
                        scope.launch { listState.scrollToItem(0) }
                        scope.launch { gridState.scrollToItem(0) }
                    },
                )
                ScrollEdge(
                    if (state.showsRows) listState else gridState,
                    colors.paper,
                    Modifier.fadesInAfter(!state.hasLoaded && state.errorMessage == null),
                ) {
                    if (state.showsRows) {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            item(key = "top") { Spacer(Modifier.height(1.dp)) }
                            when {
                                state.isLoading && !state.hasLoaded -> {
                                    item(key = "loading") {
                                        CommeraLoadingView(
                                            title = "Loading catalog",
                                            layout = if (state.isListView || state.selectedTab.showsSkuRows) LoadingLayout.ROWS else LoadingLayout.GRID,
                                            modifier = Modifier.padding(horizontal = CommeraSpacing.xl, vertical = CommeraSpacing.md),
                                        )
                                    }
                                }
                                state.errorMessage != null && !state.hasLoaded -> {
                                    item(key = "error") {
                                        StateNotice("Couldn't load products", state.errorMessage.orEmpty(), "Try again") {
                                            scope.launch { state.load(session.makeCatalogRepository(), storeOrigin, session.savedCatalogRepository()) }
                                        }
                                    }
                                }
                                state.selectedTab.showsSkuRows -> {
                                    val skus = state.lowStockSkus
                                    if (skus.isEmpty()) {
                                        item(key = "empty_low") {
                                            EmptyProductListings(state)
                                        }
                                    } else {
                                        item(key = "low_banner") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = CommeraSpacing.xl)
                                                    .padding(top = CommeraSpacing.md, bottom = CommeraSpacing.xs),
                                                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                                            ) {
                                                Text(state.lowStockBannerText, Modifier.weight(1f), color = colors.sub, style = MaterialTheme.typography.bodyMedium)
                                                Text("Tap + to restock", color = colors.sub, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                        itemsIndexed(skus, key = { _, s -> s.id }) { idx, sku ->
                                            Column(modifier = Modifier.animateItem().padding(horizontal = CommeraSpacing.xl)) {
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
                                                    onRestock = { restockSku = it },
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
                        val columns = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "top") { Spacer(Modifier.height(1.dp)) }
                            if (listings.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_grid") { EmptyProductListings(state) }
                            }
                            itemsIndexed(listings, key = { _, listing -> listing.id }) { index, listing ->
                                val colIndex = index % columns
                                ProductGridCard(
                                    listing = listing,
                                    onClick = { onOpenProduct(listing.id, null) },
                                    onRestock = { restockSku = it },
                                    modifier = Modifier.padding(
                                        start = if (colIndex == 0) CommeraSpacing.xl else 0.dp,
                                        end = if (colIndex == columns - 1) CommeraSpacing.xl else 0.dp,
                                        top = CommeraSpacing.md,
                                        bottom = 10.dp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        ToastBanner(
            toast = state.toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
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
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun ProductsHeader(
    state: ProductsState,
    onOpenSearch: () -> Unit,
    onOpenScanner: () -> Unit,
    onTabSelected: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Column {
        Row(
            modifier = Modifier
                .padding(start = CommeraSpacing.xl, end = 16.dp)
                .padding(top = 10.dp, bottom = CommeraSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
        ) {
            Text(
                text = "Products",
                color = colors.ink,
                style = MaterialTheme.typography.displaySmall.copy(letterSpacing = (-0.6).sp),
                modifier = Modifier.weight(1f).asHeading(),
            )
            IconCircleButton(
                contentDescription = "Search products",
                iconRes = R.drawable.ic_commera_search,
                onClick = onOpenSearch,
            )
            if (!state.selectedTab.showsSkuRows) {
                IconCircleButton(
                    contentDescription = if (state.isListView) "Show as grid" else "Show as list",
                    iconRes = if (state.isListView) R.drawable.ic_commera_layout_grid else R.drawable.ic_commera_list,
                    onClick = { state.isListView = !state.isListView },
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
        ProductFilterTabs(state, onTabSelected)
    }
}

fun ProductListing.restockActions(onRestock: (FlatInventorySku) -> Unit) = sizes.map { size ->
    val title = if (hasMultipleSizes) "Add stock · ${size.sizeLabel ?: size.itemCode}" else "Add stock"
    QuickAction(title, R.drawable.ic_commera_package_plus) { onRestock(FlatInventorySku.fromListing(this, size)) }
}

@Composable
private fun ProductGridCard(
    listing: ProductListing,
    onClick: () -> Unit,
    onRestock: (FlatInventorySku) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    QuickActionsBox(listing.title, listing.restockActions(onRestock), onClick, modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box {
                AuthenticatedProductImage(
                    path = listing.imagePath,
                    swatchHex = listing.swatchHex,
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.82f),
                    cornerRadius = CommeraRadii.card,
                )
                listing.flagLabel?.let { flag ->
                    val tone = listing.stockTone.textColor()
                    val shape = RoundedCornerShape(CommeraRadii.chip)
                    Text(
                        text = flag,
                        color = tone,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(CommeraSpacing.sm)
                            .background(colors.paper, shape)
                            .border(1.dp, tone.copy(alpha = 0.7f), shape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
            ) {
                Text(
                    text = listing.title,
                    color = colors.ink,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = CurrencyFormatter.formatCompactPrice(listing.price, listing.currency),
                    color = colors.ink,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm)) {
                val separator = if (LocalConfiguration.current.screenWidthDp < 360 || LocalDensity.current.fontScale >= 1.2f) "\n" else " · "
                Text(
                    text = if (listing.totalStock > 0) "${listing.subtitle}$separator${"${listing.totalStock} ${listing.stockWord}".unbroken()}" else listing.subtitle,
                    color = colors.sub,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                listing.defaultRate?.takeIf { listing.isOnSale }?.let { fullPrice ->
                    Text(
                        text = CurrencyFormatter.formatCompactPrice(fullPrice, listing.currency),
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = TextDecoration.LineThrough,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductListRow(
    listing: ProductListing,
    onClick: () -> Unit,
    onRestock: (FlatInventorySku) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    QuickActionsBox(listing.title, listing.restockActions(onRestock), onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(vertical = CommeraSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            AuthenticatedProductImage(
                path = listing.imagePath,
                swatchHex = listing.swatchHex,
                modifier = Modifier.size(56.dp),
                cornerRadius = CommeraRadii.control,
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
                    }.joinToString(" · ")
                    Text(
                        text = if (listing.hasMultipleSizes) AnnotatedString(parts) else stockLine(parts, listing),
                        color = colors.sub,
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
                                style = MaterialTheme.typography.labelMedium,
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
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(CommeraRadii.chip))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
fun LowStockSkuRow(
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
                .clickable(role = Role.Button, onClick = onOpenEditor),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            AuthenticatedProductImage(
                path = sku.imagePath,
                swatchHex = sku.swatchHex,
                modifier = Modifier.size(56.dp),
                cornerRadius = CommeraRadii.control,
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = sku.productTitle,
                    color = colors.ink,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .defaultMinSize(minWidth = 112.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(CommeraRadii.control))
                .background(tone.background())
                .clickable(role = Role.Button, onClick = onRestock)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (sku.isOutOfStock) "Sold out" else "${sku.stock} left",
                modifier = Modifier.padding(end = 6.dp),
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
    when (state.selectedTab) {
        ProductTabFilter.ALL -> StateNotice("No products yet", "Products you add to your store will appear here.")
        ProductTabFilter.ACTIVE -> StateNotice("No active products", "Published products will appear here.")
        ProductTabFilter.LOW_STOCK -> StateNotice("Nothing low on stock", "Every published size is above its low-stock level.")
        ProductTabFilter.DRAFT -> StateNotice("No drafts", "Unpublished products will appear here.")
    }
}

private fun String.unbroken() = replace(' ', '\u00A0')
