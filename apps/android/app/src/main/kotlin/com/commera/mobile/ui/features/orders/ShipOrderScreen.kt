package com.commera.mobile.ui.features.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.orders.OrderDetail
import com.commera.mobile.core.orders.OrderLineItem
import com.commera.mobile.core.orders.OrderShipmentPick
import com.commera.mobile.core.orders.OrderWording
import com.commera.mobile.core.orders.ShippingCarrier
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.BottomFade
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.LoadingLayout
import com.commera.mobile.ui.components.MerchantSection
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.PrimaryCapsuleButton
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.announced
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.fadesUnderHeader
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShipOrderScreen(
    orderId: String,
    initialOrder: OrderDetail? = null,
    onBack: () -> Unit,
    onShipped: (OrderDetail) -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()

    var order by remember { mutableStateOf(initialOrder) }
    var carrier by remember {
        mutableStateOf(ShippingCarrier.defaultForCurrency(initialOrder?.currency ?: "USD"))
    }
    var trackingNumber by remember { mutableStateOf("") }
    var isCarrierMenuOpen by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var shippedOrder by remember { mutableStateOf<OrderDetail?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loadErrorMessage by remember { mutableStateOf<String?>(null) }

    val selectedQuantities = remember {
        mutableStateMapOf<String, Int>().apply {
            initialOrder?.let { loaded ->
                itemsToShip(loaded).forEach { item -> put(item.id, remainingQuantity(item)) }
            }
        }
    }

    var loadAttempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(orderId, loadAttempt) {
        if (order == null) {
            try {
                val loaded = session.makeOrdersRepository().fetchOrder(orderId)
                order = loaded
                carrier = ShippingCarrier.defaultForCurrency(loaded.currency)
                itemsToShip(loaded).forEach { item -> selectedQuantities[item.id] = remainingQuantity(item) }
            } catch (e: Exception) {
                loadErrorMessage = formatOrderError(e)
            }
        }
    }

    val loadedOrder = order
    val items = remember(loadedOrder) { loadedOrder?.let(::itemsToShip) ?: emptyList() }
    val selectedUnitCount = items.sumOf { selectedQuantities[it.id] ?: 0 }
    val totalUnitCount = items.sumOf { remainingQuantity(it) }
    val canSubmit = loadedOrder != null && (loadedOrder.canShip || loadedOrder.needsConfirmation) && selectedUnitCount > 0

    val scrollState = rememberScrollState()
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = colors.paper,
        topBar = { OrderTopBar(title = loadedOrder?.let { "${it.wording.verb} ${it.displayNumber}" } ?: "Order details", onBack = onBack) },
        bottomBar = {
            if (loadedOrder != null) {
                Surface(color = colors.paper, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = CommeraSpacing.lg, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        errorMessage?.let { err ->
                            Text(text = err, color = colors.bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.announced())
                        }
                        val ctaTitle = when {
                            shippedOrder != null -> loadedOrder.wording.shipped
                            selectedUnitCount == 0 -> "Select items to ${loadedOrder.wording.verb.lowercase()}"
                            selectedUnitCount < totalUnitCount -> "${loadedOrder.wording.verb} $selectedUnitCount of $totalUnitCount items"
                            else -> loadedOrder.wording.markShipped
                        }
                        PrimaryCapsuleButton(
                            title = ctaTitle,
                            enabled = canSubmit && shippedOrder == null,
                            isLoading = isSubmitting,
                            modifier = Modifier.testTag("markAsShippedButton"),
                            onClick = {
                                if (isSubmitting) return@PrimaryCapsuleButton
                                isSubmitting = true
                                scope.launch {
                                    errorMessage = null
                                    val picks = if (selectedUnitCount < totalUnitCount) {
                                        items.mapNotNull { item ->
                                            val q = selectedQuantities[item.id] ?: 0
                                            if (q > 0) OrderShipmentPick(item.id, q) else null
                                        }
                                    } else {
                                        null
                                    }
                                    try {
                                        val shipped = session.makeOrdersRepository().shipOrder(
                                            id = loadedOrder.name,
                                            carrier = carrier.wireValue,
                                            trackingNumber = trackingNumber.trim().takeIf { it.isNotEmpty() },
                                            trackingUrl = null,
                                            items = picks,
                                        )
                                        withContext(NonCancellable) {
                                            if (!shipped.canShip) {
                                                scrollState.animateScrollTo(0)
                                                shippedOrder = shipped
                                                isSubmitting = false
                                                delay(1000)
                                            }
                                            onShipped(shipped)
                                        }
                                    } catch (e: Exception) {
                                        errorMessage = formatOrderError(e)
                                        isSubmitting = false
                                    }
                                }
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .fadesUnderHeader(scrollState, colors.paper)
                    .verticalScroll(scrollState)
                    .padding(horizontal = CommeraSpacing.lg)
                    .padding(top = CommeraSpacing.sm, bottom = CommeraSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
            ) {
                when {
                    loadedOrder != null -> {
                        OrderSummaryBlock(order = shippedOrder ?: loadedOrder)

                        val allSelected = selectedUnitCount == totalUnitCount && totalUnitCount > 0
                        MerchantSection {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Package ${loadedOrder.packages.size + 1} ($selectedUnitCount)",
                                        color = colors.ink,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f).asHeading(),
                                    )
                                    if (items.size > 1 || totalUnitCount > 1) {
                                        Text(
                                            text = if (allSelected) "Unselect all" else "Select all",
                                            color = colors.hot,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier
                                                .clickable(role = Role.Button) {
                                                    items.forEach { item ->
                                                        selectedQuantities[item.id] = if (allSelected) 0 else remainingQuantity(item)
                                                    }
                                                }
                                                .defaultMinSize(minHeight = 48.dp)
                                                .wrapContentHeight()
                                                .testTag("toggleAllShipItems"),
                                        )
                                    }
                                }

                                items.forEachIndexed { idx, item ->
                                    if (idx > 0) MerchantHairlineDivider()
                                    val remaining = remainingQuantity(item)
                                    val chosen = selectedQuantities[item.id] ?: 0
                                    ShipPackageItemRow(
                                        item = item,
                                        remainingQuantity = remaining,
                                        selectedQuantity = chosen,
                                        currency = loadedOrder.currency,
                                        onToggle = {
                                            selectedQuantities[item.id] = if (chosen > 0) 0 else remaining
                                        },
                                        onChangeQuantity = { newQty ->
                                            selectedQuantities[item.id] = newQty.coerceIn(0, remaining)
                                        },
                                    )
                                }

                                if (selectedUnitCount in 1 until totalUnitCount) {
                                    val leftOver = totalUnitCount - selectedUnitCount
                                    val noun = if (leftOver == 1) "item" else "items"
                                    MerchantHairlineDivider()
                                    Text(
                                        text = "$leftOver $noun will ${if (loadedOrder.wording == OrderWording.PICKUP) "be prepared" else "ship"} later.",
                                        color = colors.sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 6.dp),
                                    )
                                }
                            }
                        }

                        if (loadedOrder.wording == OrderWording.DELIVERY) {
                            MerchantSection {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 56.dp)
                                            .clickable(role = Role.DropdownList) { isCarrierMenuOpen = true },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Carrier",
                                            color = colors.ink,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Text(text = carrier.title, color = colors.ink, style = MaterialTheme.typography.bodyLarge)
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_commera_chevron_down),
                                                    contentDescription = null,
                                                    tint = colors.ink,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = isCarrierMenuOpen,
                                                onDismissRequest = { isCarrierMenuOpen = false },
                                            ) {
                                                ShippingCarrier.entries.forEach { option ->
                                                    DropdownMenuItem(
                                                        text = { Text(option.title) },
                                                        onClick = {
                                                            carrier = option
                                                            isCarrierMenuOpen = false
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    MerchantHairlineDivider()

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 56.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                                    ) {
                                        Text(
                                            text = "Tracking",
                                            color = colors.ink,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(colors.light, RoundedCornerShape(CommeraRadii.control))
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (trackingNumber.isEmpty()) {
                                                Text(
                                                    text = "Optional",
                                                    color = colors.sub,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                )
                                            }
                                            BasicTextField(
                                                value = trackingNumber,
                                                onValueChange = { trackingNumber = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                    color = colors.ink,
                                                ),
                                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                                cursorBrush = SolidColor(colors.brand),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .semantics { contentDescription = "Tracking number" }
                                                    .testTag("trackingNumberField"),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OrderShipToSection(loadedOrder)
                    }
                    loadErrorMessage != null -> {
                        StateNotice("Couldn't load order", loadErrorMessage.orEmpty(), "Try again") {
                            loadErrorMessage = null
                            loadAttempt += 1
                        }
                    }
                    else -> {
                        CommeraLoadingView(
                            title = "Loading order",
                            layout = LoadingLayout.CARDS,
                        )
                    }
                }
            }
            BottomFade(colors.paper, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun ShipPackageItemRow(
    item: OrderLineItem,
    remainingQuantity: Int,
    selectedQuantity: Int,
    currency: String,
    onToggle: () -> Unit,
    onChangeQuantity: (Int) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    val isSelected = selectedQuantity > 0
    val displayAmount = if (item.quantity > 0 && (if (isSelected) selectedQuantity else remainingQuantity) != item.quantity) {
        item.rate * (if (isSelected) selectedQuantity else remainingQuantity)
    } else {
        item.amount
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .toggleable(isSelected, role = Role.Checkbox) { onToggle() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .then(
                        if (isSelected) {
                            Modifier.background(colors.ink)
                        } else {
                            Modifier.border(1.6.dp, colors.sub.copy(alpha = 0.8f), CircleShape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_check),
                        contentDescription = null,
                        tint = colors.paper,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            AuthenticatedProductImage(
                path = item.imagePath,
                swatchHex = item.swatchHex,
                modifier = Modifier
                    .size(50.dp)
                    .alpha(if (isSelected) 1f else 0.48f),
                cornerRadius = CommeraRadii.control,
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    color = if (isSelected) colors.ink else colors.sub,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val qtyText = if (remainingQuantity > 1) {
                    val count = "${if (isSelected) selectedQuantity else 0}\u00A0of\u00A0$remainingQuantity"
                    if (isSelected) "${CurrencyFormatter.format(displayAmount, currency)} · $count" else count
                } else {
                    "Qty\u00A0$remainingQuantity"
                }
                val subtitle = item.variantLabel?.let { "$it · $qtyText" } ?: qtyText
                Text(
                    text = subtitle,
                    color = colors.sub,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (remainingQuantity > 1 && isSelected) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(CommeraRadii.control))
                    .background(colors.light),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button) { onChangeQuantity(selectedQuantity - 1) }
                        .testTag("decShipQty_${item.itemCode}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_minus),
                        contentDescription = "Decrease quantity",
                        tint = colors.ink,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = selectedQuantity.toString(),
                    color = colors.ink,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button, enabled = selectedQuantity < remainingQuantity) {
                            onChangeQuantity(min(remainingQuantity, selectedQuantity + 1))
                        }
                        .testTag("incShipQty_${item.itemCode}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_plus),
                        contentDescription = "Increase quantity",
                        tint = if (selectedQuantity < remainingQuantity) colors.ink else colors.sub.copy(alpha = 0.4f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        } else {
            Text(
                text = CurrencyFormatter.format(displayAmount, currency),
                color = if (isSelected) colors.ink else colors.sub.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}

private fun itemsToShip(order: OrderDetail): List<OrderLineItem> {
    val remaining = order.items.filter { it.deliveredQuantity < it.quantity }
    return remaining.ifEmpty { order.items }
}

private fun remainingQuantity(item: OrderLineItem): Int =
    max(1, item.quantity - item.deliveredQuantity)
