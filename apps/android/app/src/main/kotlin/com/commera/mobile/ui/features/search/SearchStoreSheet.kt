package com.commera.mobile.ui.features.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.orders.OrderListItem
import com.commera.mobile.core.orders.OrderListQuery
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.components.SearchFieldBar
import com.commera.mobile.ui.navigation.DashboardDestination
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchStoreSheet(
    onDismiss: () -> Unit,
    onSelectOrder: (String) -> Unit,
    onSelectProduct: (String) -> Unit,
    onOpenDestination: (DashboardDestination) -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors

    var query by remember { mutableStateOf("") }
    var orders by remember { mutableStateOf<List<OrderListItem>>(emptyList()) }
    var listings by remember { mutableStateOf<List<ProductListing>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(session.activeStore?.siteOrigin) {
        isLoading = true
        coroutineScope {
            val oTask = async {
                runCatching {
                    session.makeOrdersRepository().fetchOrders(OrderListQuery(tab = OrderTabFilter.ALL, pageLength = 40)).orders
                }.getOrDefault(emptyList())
            }
            val pTask = async {
                runCatching { session.makeCatalogRepository().fetchListings() }.getOrDefault(emptyList())
            }
            orders = oTask.await()
            listings = pTask.await()
        }
        isLoading = false
    }

    val trimmed = query.trim()
    val matchingOrders = remember(orders, trimmed) {
        if (trimmed.isEmpty()) orders.take(2)
        else orders.filter {
            it.displayNumber.contains(trimmed, ignoreCase = true) ||
                it.name.contains(trimmed, ignoreCase = true) ||
                it.customerName.contains(trimmed, ignoreCase = true)
        }.take(8)
    }
    val matchingListings = remember(listings, trimmed) {
        if (trimmed.isEmpty()) listings.take(3)
        else listings.filter { it.matches(trimmed) }.take(8)
    }
    val matchingDestinations = remember(trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else DashboardDestination.allDestinations.filter {
            it.title.contains(trimmed, ignoreCase = true) || it.path.contains(trimmed, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(680.dp)
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            MerchantSheetHeader(title = "Search store", onDismiss = onDismiss)
            SearchFieldBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Orders, customers, products",
                isOnGroupedBackground = true,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                when {
                    isLoading && orders.isEmpty() && listings.isEmpty() -> {
                        CommeraLoadingView(title = "Loading store index")
                    }
                    matchingOrders.isEmpty() && matchingListings.isEmpty() && matchingDestinations.isEmpty() -> {
                        Text(
                            text = "No results found",
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                    else -> {
                        if (matchingOrders.isNotEmpty()) {
                            SearchSectionTitle(if (trimmed.isEmpty()) "Recent orders" else "Orders")
                            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                                Column {
                                    matchingOrders.forEachIndexed { idx, order ->
                                        if (idx > 0) MerchantHairlineDivider()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 52.dp)
                                                .clickable {
                                                    onDismiss()
                                                    onSelectOrder(order.name)
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(CommeraRadii.badge))
                                                    .background(colors.tint),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_commera_orders),
                                                    contentDescription = null,
                                                    tint = colors.brand,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${order.displayNumber} · ${order.customerName}",
                                                    color = colors.ink,
                                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${CurrencyFormatter.format(order.grandTotal, order.currency)} · ${order.fulfilmentLabel}",
                                                    color = colors.sub,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (matchingListings.isNotEmpty()) {
                            SearchSectionTitle("Products")
                            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                                Column {
                                    matchingListings.forEachIndexed { idx, listing ->
                                        if (idx > 0) MerchantHairlineDivider()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 56.dp)
                                                .clickable {
                                                    onDismiss()
                                                    onSelectProduct(listing.id)
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                                        ) {
                                            AuthenticatedProductImage(
                                                path = listing.imagePath,
                                                swatchHex = listing.swatchHex,
                                                modifier = Modifier.size(44.dp),
                                                cornerRadius = 10.dp,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = listing.title,
                                                    color = colors.ink,
                                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val sub = listOfNotNull(
                                                    listing.optionLabel,
                                                    CurrencyFormatter.formatCompactPrice(listing.price, listing.currency),
                                                    listing.lowStockSummary,
                                                ).filter { it.isNotEmpty() }.joinToString(" · ")
                                                Text(
                                                    text = sub,
                                                    color = colors.sub,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (matchingDestinations.isNotEmpty()) {
                            SearchSectionTitle("Dashboard areas")
                            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                                Column {
                                    matchingDestinations.forEachIndexed { idx, dest ->
                                        if (idx > 0) MerchantHairlineDivider()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clickable {
                                                    onDismiss()
                                                    onOpenDestination(dest)
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                                        ) {
                                            Icon(
                                                painter = painterResource(
                                                    if (dest == DashboardDestination.flow) R.drawable.ic_commera_flow else R.drawable.ic_commera_storefront,
                                                ),
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(text = dest.title, color = colors.ink, style = MaterialTheme.typography.bodyLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        color = CommeraThemeTokens.colors.sub,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
    )
}
