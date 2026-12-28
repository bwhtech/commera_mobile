package com.commera.mobile.ui.features.products

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.BottomFade
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.LoaderIllustration
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.PrimaryCapsuleButton
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.components.StockStepper
import com.commera.mobile.ui.components.SwatchDot
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.announced
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.features.orders.OrderTopBar
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EditProductScreen(
    listingId: String,
    focusSku: String? = null,
    onBack: () -> Unit,
    onCatalogMutated: () -> Unit = {},
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    val state = remember(listingId) { EditProductState(listingId) }
    var isShowingAddToAll by remember { mutableStateOf(false) }
    var pendingLeave by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun leave(action: () -> Unit) {
        if (state.isSaving) return
        if (state.hasChanges) pendingLeave = action else action()
    }

    BackHandler(enabled = state.hasChanges || state.isSaving) { leave(onBack) }

    pendingLeave?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingLeave = null },
            containerColor = colors.paper,
            title = { Text("Discard changes?") },
            text = { Text("Your edits to ${state.listing?.fullName} haven't been saved.") },
            confirmButton = {
                TextButton(onClick = { pendingLeave = null; action() }) { Text("Discard", color = colors.bad) }
            },
            dismissButton = {
                TextButton(onClick = { pendingLeave = null }) { Text("Keep editing", color = colors.ink) }
            },
        )
    }

    LaunchedEffect(listingId) {
        state.load(session.makeCatalogRepository())
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            if (state.toastMessage == "Changes saved" || state.toastMessage?.startsWith("Added") == true) {
                onCatalogMutated()
            }
            delay(2400)
            state.toastMessage = null
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = colors.surface,
        topBar = { OrderTopBar(title = "Edit product", onBack = { leave(onBack) }) },
        bottomBar = {
            if (state.listing != null) {
                Surface(color = colors.surface, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = CommeraSpacing.lg, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
                    ) {
                        state.errorMessage?.let { err ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_commera_triangle_alert),
                                    contentDescription = null,
                                    tint = colors.bad,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(err, color = colors.bad, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.announced())
                            }
                        }
                        PrimaryCapsuleButton(
                            title = "Save changes",
                            enabled = state.hasChanges,
                            isLoading = state.isSaving,
                            modifier = Modifier.testTag("saveProductChangesButton"),
                            onClick = { scope.launch { state.save() } },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val listing = state.listing
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CommeraSpacing.lg)
                    .padding(top = CommeraSpacing.xs, bottom = CommeraSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
            ) {
                when {
                    listing != null -> {
                        if (state.siblings.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
                            ) {
                                state.siblings.forEach { sibling ->
                                    val selected = sibling.id == listing.id
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .selectable(selected, enabled = !selected, role = Role.RadioButton) { leave { state.selectSibling(sibling.id) } },
                                        shape = CircleShape,
                                        color = if (selected) colors.ink else colors.paper,
                                        border = if (selected) null else BorderStroke(1.dp, colors.line),
                                    ) {
                                        Row(
                                            modifier = Modifier.defaultMinSize(minHeight = 40.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            SwatchDot(hex = sibling.swatchHex, size = 10.dp)
                                            Text(
                                                text = sibling.optionLabel ?: sibling.title,
                                                color = if (selected) colors.paper else colors.ink,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AuthenticatedProductImage(
                            path = listing.imagePath,
                            swatchHex = listing.swatchHex,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            cornerRadius = 20.dp,
                        )

                        Column(
                            modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = listing.title,
                                color = colors.ink,
                                style = MaterialTheme.typography.displaySmall.copy(letterSpacing = (-0.6).sp),
                                modifier = Modifier.asHeading(),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (listing.optionLabel != null) SwatchDot(hex = listing.swatchHex)
                                Text(
                                    text = buildSubtitle(listing, state.draftTotalStock),
                                    color = colors.sub,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }

                        MerchantCard(contentPadding = PaddingValues(CommeraSpacing.lg)) {
                            Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Price (${listing.currency})",
                                            color = colors.ink,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        BasicTextField(
                                            value = state.draftPriceText,
                                            onValueChange = { state.draftPriceText = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                                color = colors.ink,
                                                fontWeight = FontWeight.SemiBold,
                                                textAlign = TextAlign.End,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            cursorBrush = SolidColor(colors.brand),
                                            modifier = Modifier
                                                .width(140.dp)
                                                .background(colors.light, RoundedCornerShape(12.dp))
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                                .semantics { contentDescription = "Price (${listing.currency})" }
                                                .testTag("editPriceField"),
                                        )
                                    }
                                    if (listing.hasMultipleSizes) {
                                        Text(
                                            text = "Applies to all sizes.",
                                            color = colors.sub,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }

                                MerchantHairlineDivider()

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .toggleable(state.draftPublished, role = Role.Switch) { state.draftPublished = it },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Published",
                                        color = colors.ink,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = state.draftPublished,
                                        onCheckedChange = null,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.paper,
                                            checkedTrackColor = colors.good,
                                        ),
                                    )
                                }

                                if (!listing.isPublished && listing.publishBlockers.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listing.publishBlockers.forEach { blocker ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_commera_triangle_alert),
                                                    contentDescription = null,
                                                    tint = colors.warn,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(blocker, color = colors.warn, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MerchantCard(contentPadding = PaddingValues(start = 16.dp, top = if (listing.hasMultipleSizes) 4.dp else 16.dp, end = 16.dp, bottom = 16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm)) {
                                if (listing.hasMultipleSizes) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "Sizes",
                                            color = colors.ink,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.weight(1f).asHeading(),
                                        )
                                        Row(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(role = Role.Button) { isShowingAddToAll = true }
                                                .padding(start = 6.dp)
                                                .testTag("addToAllButton"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_commera_package_plus),
                                                contentDescription = null,
                                                tint = colors.hot,
                                                modifier = Modifier.size(17.dp),
                                            )
                                            Text(
                                                text = "Add to all",
                                                color = colors.hot,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            )
                                        }
                                    }

                                    listing.sizes.forEachIndexed { idx, size ->
                                        if (idx > 0) MerchantHairlineDivider()
                                        val highlighted = state.isShowingInitialListing && size.itemCode == focusSku
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (highlighted) colors.tint.copy(alpha = 0.7f) else Color.Transparent)
                                                .padding(horizontal = if (highlighted) CommeraSpacing.sm else 0.dp, vertical = CommeraSpacing.sm),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = size.sizeLabel ?: "One Size",
                                                    color = colors.ink,
                                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                                )
                                                Text(
                                                    text = size.itemCode,
                                                    color = colors.sub,
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                                if (size.isOutOfStock || size.isLowStock) {
                                                    StatusPill(
                                                        text = if (size.isOutOfStock) "Sold out" else "Low stock",
                                                        tone = if (size.isOutOfStock) StatusPillTone.RED else StatusPillTone.GOLD,
                                                        showsDot = false,
                                                        modifier = Modifier.padding(top = 4.dp),
                                                    )
                                                }
                                            }
                                            StockStepper(
                                                value = state.draftStockFor(size.itemCode),
                                                onValueChange = { state.setDraftStock(size.itemCode, it) },
                                                label = size.sizeLabel ?: size.itemCode,
                                                decreaseFloor = size.stock,
                                            )
                                        }
                                    }
                                } else {
                                    listing.sizes.firstOrNull()?.let { singleSize ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 40.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_commera_store),
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = "Main warehouse",
                                                color = colors.ink,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "In stock",
                                                color = colors.ink,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.weight(1f),
                                            )
                                            StockStepper(
                                                value = state.draftStockFor(singleSize.itemCode),
                                                onValueChange = { state.setDraftStock(singleSize.itemCode, it) },
                                                label = "Stock on hand",
                                                decreaseFloor = singleSize.stock,
                                            )
                                        }
                                        singleSize.barcode?.let { code ->
                                            MerchantHairlineDivider()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 40.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "Barcode",
                                                    color = colors.ink,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = code,
                                                    color = colors.sub,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Stock can only be increased here.",
                                    color = colors.sub,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                    state.loadErrorMessage != null -> {
                        StateNotice("Couldn't load product", state.loadErrorMessage.orEmpty(), "Try again") {
                            state.loadErrorMessage = null
                            scope.launch { state.load(session.makeCatalogRepository()) }
                        }
                    }
                    else -> {
                        CommeraLoadingView(
                            title = "Loading product",
                            illustration = LoaderIllustration.CATALOG_SHUFFLE,
                            modifier = Modifier.padding(top = 60.dp),
                        )
                    }
                }
            }

            BottomFade(colors.surface, Modifier.align(Alignment.BottomCenter))
            ToastBanner(
                message = state.toastMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            )
        }
    }

    if (isShowingAddToAll && state.listing != null) {
        AddStockToAllSheet(
            listing = state.listing!!,
            onSubmit = { qty -> state.addStockToAll(qty) },
            onDismiss = { isShowingAddToAll = false },
        )
    }
}

private fun buildSubtitle(listing: ProductListing, draftTotalStock: Int): String {
    val stock = "$draftTotalStock ${listing.stockWord}"
    val sizes = if (listing.hasMultipleSizes) "${listing.sizes.size} sizes" else null
    if (listing.optionLabel != null) {
        return listOfNotNull(listing.optionLabel, sizes, stock).joinToString(" · ")
    }
    if (sizes != null) return "$sizes · $stock"
    return "Single item · ${listing.sizes.firstOrNull()?.itemCode ?: stock}"
}
