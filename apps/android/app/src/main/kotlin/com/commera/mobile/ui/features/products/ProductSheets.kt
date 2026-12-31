package com.commera.mobile.ui.features.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.FlatInventorySku
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.catalog.StockAdjustMode
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.components.PrimaryCapsuleButton
import com.commera.mobile.ui.components.StockStepper
import com.commera.mobile.ui.components.SwatchDot
import com.commera.mobile.ui.components.announced
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockAdjustSheet(
    sku: FlatInventorySku,
    onSubmit: suspend (StockAdjustMode, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(StockAdjustMode.ADD) }
    var quantity by remember { mutableIntStateOf(5) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = CommeraRadii.sheet, topEnd = CommeraRadii.sheet),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.lg)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            MerchantSheetHeader(title = "Restock", onDismiss = { if (!isSaving) onDismiss() })

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                AuthenticatedProductImage(
                    path = sku.imagePath,
                    swatchHex = sku.swatchHex,
                    modifier = Modifier.size(52.dp),
                    cornerRadius = CommeraRadii.control,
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
                        Text(
                            text = sku.variantSubtitle,
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            StockModeSegmented(
                mode = mode,
                onSelect = { next ->
                    mode = next
                    quantity = if (next == StockAdjustMode.ADD) 5 else sku.stock
                    errorMessage = null
                },
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (mode == StockAdjustMode.ADD) "Quantity to add" else "In stock",
                        color = colors.ink,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                    )
                    StockStepper(
                        value = quantity,
                        onValueChange = {
                            quantity = it
                            errorMessage = null
                        },
                        range = mode.minimumQuantity..99_999,
                        decreaseFloor = if (mode == StockAdjustMode.ADD) 1 else sku.stock,
                        label = if (mode == StockAdjustMode.ADD) "Quantity to add" else "Stock on hand",
                    )
                }
                StockPreviewText(currentStock = sku.stock, mode = mode, quantity = quantity)
            }

            errorMessage?.let { err ->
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
                    Text(err, color = colors.bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.announced())
                }
            }

            PrimaryCapsuleButton(
                title = if (mode == StockAdjustMode.ADD) "Add stock" else "Update stock",
                enabled = mode == StockAdjustMode.ADD || quantity > sku.stock,
                isLoading = isSaving,
                onClick = {
                    if (isSaving) return@PrimaryCapsuleButton
                    isSaving = true
                    scope.launch {
                        errorMessage = null
                        try {
                            onSubmit(mode, quantity)
                            onDismiss()
                        } catch (e: Exception) {
                            errorMessage = formatCatalogError(e)
                            isSaving = false
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStockToAllSheet(
    listing: ProductListing,
    onSubmit: suspend (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    var quantity by remember { mutableIntStateOf(5) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = CommeraRadii.sheet, topEnd = CommeraRadii.sheet),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.lg)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            MerchantSheetHeader(title = "Add stock to all", onDismiss = { if (!isSaving) onDismiss() })
            Text(
                text = "Adds this quantity to all ${listing.sizes.size} sizes of ${listing.fullName}.",
                color = colors.sub,
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Quantity to add",
                    color = colors.ink,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.weight(1f),
                )
                StockStepper(
                    value = quantity,
                    onValueChange = {
                        quantity = it
                        errorMessage = null
                    },
                    range = 1..99_999,
                    label = "Quantity to add",
                )
            }
            errorMessage?.let { err ->
                Text(err, color = colors.bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.announced())
            }
            PrimaryCapsuleButton(
                title = "Add stock",
                isLoading = isSaving,
                onClick = {
                    if (isSaving) return@PrimaryCapsuleButton
                    isSaving = true
                    scope.launch {
                        errorMessage = null
                        try {
                            onSubmit(quantity)
                            onDismiss()
                        } catch (e: Exception) {
                            errorMessage = formatCatalogError(e)
                            isSaving = false
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockModeSegmented(
    mode: StockAdjustMode,
    onSelect: (StockAdjustMode) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        StockAdjustMode.entries.forEachIndexed { idx, entry ->
            SegmentedButton(
                selected = mode == entry,
                icon = {},
                onClick = { onSelect(entry) },
                shape = SegmentedButtonDefaults.itemShape(idx, StockAdjustMode.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = colors.ink,
                    activeContentColor = colors.paper,
                    activeBorderColor = colors.ink,
                    inactiveContainerColor = colors.paper,
                    inactiveContentColor = colors.ink,
                    inactiveBorderColor = colors.line,
                ),
            ) {
                Text(entry.title)
            }
        }
    }
}

@Composable
fun StockPreviewText(
    currentStock: Int,
    mode: StockAdjustMode,
    quantity: Int,
) {
    val colors = CommeraThemeTokens.colors
    val target = mode.resultingStock(currentStock, quantity)
    val text = when (mode) {
        StockAdjustMode.ADD -> "$currentStock now, $target after adding"
        StockAdjustMode.SET_EXACT ->
            if (target == currentStock) "$currentStock in stock. Stock can only be increased here."
            else "$currentStock now, $target after update"
    }
    Text(
        text = text,
        color = colors.sub,
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
    )
}
