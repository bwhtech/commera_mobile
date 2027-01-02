package com.commera.mobile.ui.features.orders

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.R
import com.commera.mobile.core.orders.OrderDetail
import com.commera.mobile.core.orders.OrderLineItem
import com.commera.mobile.core.orders.OrderPackage
import com.commera.mobile.core.support.CommeraDateParser
import com.commera.mobile.core.support.CurrencyFormatter
import com.commera.mobile.core.orders.OrderWording
import com.commera.mobile.ui.components.AuthenticatedProductImage
import com.commera.mobile.ui.components.BottomFade
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.IconCircleButton
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSection
import com.commera.mobile.ui.components.PrimaryCapsuleButton
import com.commera.mobile.ui.components.RefreshBox
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.components.StrongEaseOut
import com.commera.mobile.ui.components.ToastBanner
import com.commera.mobile.ui.components.ToastMessage
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.fadesUnderHeader
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface OrderDetailAction {
    data object Confirm : OrderDetailAction
    data object MarkPaid : OrderDetailAction
    data object Ship : OrderDetailAction
    data class MarkDelivered(val pkg: OrderPackage) : OrderDetailAction
    data object Done : OrderDetailAction

    fun title(order: OrderDetail): String = when (this) {
        Confirm -> "Confirm order"
        MarkPaid -> "Mark as paid"
        Ship -> if (order.packages.isNotEmpty()) "${order.wording.verb} remaining" else "${order.wording.verb} order"
        is MarkDelivered -> order.wording.markDelivered
        Done -> "Done"
    }

    companion object {
        fun resolve(order: OrderDetail): OrderDetailAction {
            val deliverable = order.packages.filter { it.canMarkDelivered }
            return when {
                order.needsConfirmation -> Confirm
                order.isCod && order.canShip -> Ship
                order.canMarkPaid && !order.isCod -> MarkPaid
                order.canShip -> Ship
                deliverable.size == 1 -> MarkDelivered(deliverable.first())
                order.canMarkPaid -> MarkPaid
                else -> Done
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    orderId: String,
    isRecordingPayment: Boolean = false,
    initialOrder: OrderDetail? = null,
    refreshTrigger: Int = 0,
    onBack: () -> Unit,
    onShipOrder: (OrderDetail) -> Unit,
    onOrderUpdated: (OrderDetail) -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()

    var order by remember { mutableStateOf(initialOrder) }
    var isSaved by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<ToastMessage?>(null) }
    var isShowingMarkPaidSheet by remember { mutableStateOf(false) }
    var packageToDeliver by remember { mutableStateOf<OrderPackage?>(null) }
    var deliveringPackageId by remember { mutableStateOf<String?>(null) }
    var isConfirming by remember { mutableStateOf(false) }
    var reloadToken by remember { mutableIntStateOf(0) }

    suspend fun loadOrder() {
        isRefreshing = true
        try {
            order = session.makeOrdersRepository().fetchOrder(orderId)
            isSaved = false
            errorMessage = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = formatOrderError(e)
            if (order == null && e is CommeraApiException.Offline) {
                order = runCatching { session.savedOrdersRepository()?.fetchOrder(orderId) }.getOrNull()
                isSaved = order != null
            }
            if (order == null) errorMessage = msg else toast = ToastMessage(msg)
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(orderId, reloadToken, refreshTrigger, session.reconnects) {
        if (initialOrder == null || reloadToken > 0 || refreshTrigger > 0) {
            loadOrder()
        }
    }

    val opensPayment = isRecordingPayment && order?.canMarkPaid == true && !isSaved
    LaunchedEffect(opensPayment) { if (opensPayment) isShowingMarkPaidSheet = true }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2400)
            toast = null
        }
    }

    fun didUpdate(updated: OrderDetail, message: String) {
        order = updated
        toast = ToastMessage(message, isSuccess = true)
        onOrderUpdated(updated)
    }

    fun triggerMarkDelivered(pkg: OrderPackage, currentOrder: OrderDetail) {
        if (currentOrder.isCod && currentOrder.amountDue > 0.0) {
            packageToDeliver = pkg
        } else {
            scope.launch {
                deliveringPackageId = pkg.deliveryNote
                try {
                    val updated = session.makeOrdersRepository().markPackageDelivered(
                        orderId = currentOrder.name,
                        deliveryNote = pkg.deliveryNote,
                    )
                    didUpdate(updated, "Package ${pkg.packageNumber} marked as ${updated.wording.delivered.lowercase()}")
                } catch (e: Exception) {
                    toast = ToastMessage(formatOrderError(e))
                } finally {
                    deliveringPackageId = null
                }
            }
        }
    }

    val scrollState = rememberScrollState()
    Scaffold(
        containerColor = colors.paper,
        topBar = {
            OrderTopBar(title = order?.displayNumber ?: "Order details", onBack = onBack)
        },
        bottomBar = {
            order?.takeUnless { isSaved }?.let { loadedOrder ->
                val action = OrderDetailAction.resolve(loadedOrder)
                Surface(
                    color = colors.paper,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = CommeraSpacing.lg, vertical = 10.dp),
                    ) {
                        PrimaryCapsuleButton(
                            title = action.title(loadedOrder),
                            isLoading = isConfirming || deliveringPackageId != null,
                            modifier = Modifier.testTag("orderDetailPrimaryButton"),
                            onClick = {
                                when (action) {
                                    OrderDetailAction.Confirm -> scope.launch {
                                        isConfirming = true
                                        try {
                                            val updated = session.makeOrdersRepository().confirmOrder(loadedOrder.name)
                                            didUpdate(updated, "Order confirmed")
                                        } catch (e: Exception) {
                                            toast = ToastMessage(formatOrderError(e))
                                        } finally {
                                            isConfirming = false
                                        }
                                    }
                                    OrderDetailAction.MarkPaid -> isShowingMarkPaidSheet = true
                                    OrderDetailAction.Ship -> onShipOrder(loadedOrder)
                                    is OrderDetailAction.MarkDelivered -> triggerMarkDelivered(action.pkg, loadedOrder)
                                    OrderDetailAction.Done -> onBack()
                                }
                            },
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
            RefreshBox(isRefreshing = isRefreshing && order != null, onRefresh = { loadOrder() }) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .fadesUnderHeader(scrollState, colors.paper)
                        .verticalScroll(scrollState)
                        .padding(horizontal = CommeraSpacing.lg)
                        .padding(top = CommeraSpacing.sm, bottom = CommeraSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xl),
                ) {
                    val current = order
                    when {
                        current != null -> {
                            OrderSummaryBlock(order = current)

                            if (current.packages.isEmpty()) {
                                OrderItemsSection(
                                    title = "Items (${current.itemCount})",
                                    items = current.items,
                                    currency = current.currency,
                                )
                            } else {
                                val remainingItems = unfulfilledItems(current)
                                val remainingUnits = remainingItems.sumOf { it.quantity }

                                if (remainingItems.isNotEmpty() && current.fulfilmentStateKey != "cancelled") {
                                    OrderItemsSection(
                                        title = "${current.wording.toShip} ($remainingUnits)",
                                        items = remainingItems,
                                        currency = current.currency,
                                    )
                                }

                                current.packages.forEachIndexed { index, pkg ->
                                    if (index > 0 || remainingItems.isNotEmpty()) MerchantHairlineDivider()
                                    OrderPackageSection(
                                        pkg = pkg,
                                        wording = current.wording,
                                        orderItems = current.items,
                                        currency = current.currency,
                                        fallbackToAllItems = current.packages.size == 1 && remainingItems.isEmpty(),
                                        isMarkingDelivered = deliveringPackageId == pkg.deliveryNote,
                                        onMarkDelivered = if (!isSaved && pkg.canMarkDelivered && OrderDetailAction.resolve(current) != OrderDetailAction.MarkDelivered(pkg)) {
                                            { triggerMarkDelivered(pkg, current) }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }

                            if (current.discounts.isNotEmpty()) OrderDiscounts(current)

                            MerchantHairlineDivider()
                            OrderCustomerSection(order = current)
                        }
                        errorMessage != null -> {
                            StateNotice("Couldn't load order", errorMessage.orEmpty(), "Try again") {
                                errorMessage = null
                                reloadToken += 1
                            }
                        }
                        else -> {
                            CommeraLoadingView(
                                title = "Loading order",
                            )
                        }
                    }
                }
            }

            BottomFade(colors.paper, Modifier.align(Alignment.BottomCenter))
            ToastBanner(
                toast = toast,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            )
        }
    }

    if (isShowingMarkPaidSheet && order != null) {
        MarkPaidSheet(
            order = order!!,
            repository = session.makeOrdersRepository(),
            onPaid = { updated -> didUpdate(updated, "Payment recorded") },
            onDismiss = { isShowingMarkPaidSheet = false },
        )
    }

    val pendingPkg = packageToDeliver
    if (pendingPkg != null && order != null) {
        MarkDeliveredSheet(
            order = order!!,
            pkg = pendingPkg,
            repository = session.makeOrdersRepository(),
            onDelivered = { updated ->
                didUpdate(updated, "Package ${pendingPkg.packageNumber} marked as ${updated.wording.delivered.lowercase()}")
            },
            onDismiss = { packageToDeliver = null },
        )
    }
}

@Composable
fun OrderTopBar(
    title: String,
    onBack: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.paper)
            .statusBarsPadding()
            .padding(horizontal = CommeraSpacing.lg, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconCircleButton(
            contentDescription = "Back",
            iconRes = R.drawable.ic_commera_chevron_left,
            onClick = onBack,
            modifier = Modifier.testTag("navBackButton"),
        )
        Text(
            text = title,
            color = colors.ink,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f).asHeading(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
fun OrderSummaryBlock(order: OrderDetail) {
    val colors = CommeraThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
        if (order.placedDateLabel.isNotEmpty()) {
            Text(text = order.placedDateLabel, color = colors.sub, style = MaterialTheme.typography.bodyLarge)
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
        ) {
            Text(
                text = order.customerName,
                color = colors.ink,
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.weight(1f).alignByBaseline().asHeading(),
            )
            Text(
                text = CurrencyFormatter.format(order.grandTotal, order.currency),
                color = colors.ink,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.alignByBaseline(),
            )
        }
        if (order.fulfilmentStateKey in setOf("cancelled", "returned", "partially_returned", "Closed") || order.fulfilmentStateKey.startsWith("gift_card")) {
            OrderStatusPills(order.isPaid, order.paymentLabel, order.fulfilmentStateKey, order.fulfilmentLabel)
        } else {
            OrderProgress(order)
        }
    }
}

@Composable
private fun OrderProgress(order: OrderDetail) {
    val colors = CommeraThemeTokens.colors
    val allPacked = order.packages.isNotEmpty() && unfulfilledItems(order).isEmpty()
    val delivered = order.fulfilmentStateKey in setOf("delivered", "closed") || allPacked && order.packages.all { it.status == "delivered" }
    val shipped = delivered || allPacked && order.packages.all { it.isShipped && !it.isHeld }
    val payment = order.paymentLabel to order.isPaid
    val shipping = when {
        shipped -> order.wording.shipped
        order.fulfilmentStateKey == "awaiting_payment" -> order.wording.toShip
        else -> order.fulfilmentLabel
    } to shipped
    val delivery = (if (delivered) order.wording.delivered else order.wording.toDeliver) to delivered
    val steps = if (order.isCod) listOf(shipping, delivery, payment) else listOf(payment, shipping, delivery)
    val current = steps.indexOfFirst { !it.second }
    val owesNow = steps.getOrNull(current) == payment

    Row(
        modifier = Modifier.padding(top = CommeraSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
    ) {
        steps.forEachIndexed { index, (label, isDone) ->
            val reached by animateFloatAsState(if (isDone || index == current) 1f else 0f, tween(400, delayMillis = 300, easing = StrongEaseOut))
            val done by animateFloatAsState(if (isDone) 1f else 0f, tween(400, easing = StrongEaseOut))
            val stepColor = if (label == order.paymentLabel) colors.bad else colors.brand
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics(mergeDescendants = true) {
                        stateDescription = if (isDone) "Done" else if (index == current) "Current step" else "Not yet"
                    },
                verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(colors.line)
                        .drawBehind {
                            drawRect(stepColor, size = size.copy(width = size.width * reached))
                            drawRect(colors.good, size = size.copy(width = size.width * done))
                        },
                )
                Text(
                    text = label,
                    color = if (isDone) colors.ink else if (index == current) { if (owesNow) colors.bad else colors.hot } else colors.sub,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun OrderItemsSection(
    title: String,
    items: List<OrderLineItem>,
    currency: String,
) {
    Column {
        Text(
            text = title,
            color = CommeraThemeTokens.colors.ink,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.asHeading().padding(bottom = CommeraSpacing.xs),
        )
        items.forEach { OrderLineItemRow(item = it, currency = currency) }
    }
}

@Composable
fun OrderLineItemRow(
    item: OrderLineItem,
    currency: String,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AuthenticatedProductImage(
            path = item.imagePath,
            swatchHex = item.swatchHex,
            modifier = Modifier.size(68.dp),
            cornerRadius = CommeraRadii.control,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.title,
                color = colors.ink,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val qtyText = "Qty\u00A0${item.quantity}"
            val sub = item.variantLabel?.let { "$it · $qtyText" } ?: qtyText
            Text(
                text = sub,
                color = colors.sub,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = CurrencyFormatter.format(item.amount, currency),
            color = colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun OrderDiscounts(order: OrderDetail) {
    val colors = CommeraThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
        order.discounts.forEach { discount ->
            Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                Text(discount.title, Modifier.weight(1f), color = colors.sub, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "-" + CurrencyFormatter.format(discount.amount, order.currency),
                    color = colors.ink,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

@Composable
private fun OrderPackageSection(
    pkg: OrderPackage,
    wording: OrderWording,
    orderItems: List<OrderLineItem>,
    currency: String,
    fallbackToAllItems: Boolean,
    isMarkingDelivered: Boolean,
    onMarkDelivered: (() -> Unit)?,
) {
    val colors = CommeraThemeTokens.colors
    val context = LocalContext.current

    val resolvedItems = remember(pkg, orderItems, fallbackToAllItems) {
        if (pkg.lines.isEmpty()) {
            if (fallbackToAllItems) orderItems else emptyList()
        } else {
            val byId = orderItems.associateBy { it.id }
            val byCode = orderItems.associateBy { it.itemCode }
            pkg.lines.map { line ->
                val matched = line.soDetail?.let { byId[it] } ?: byCode[line.itemCode]
                val rate = if (line.rate > 0.0) line.rate else (matched?.rate ?: 0.0)
                val amount = if (line.amount > 0.0) line.amount else rate * line.quantity
                OrderLineItem(
                    id = line.id,
                    itemCode = line.itemCode,
                    title = matched?.title ?: line.itemCode,
                    variantLabel = matched?.variantLabel,
                    imagePath = matched?.imagePath,
                    swatchHex = matched?.swatchHex,
                    quantity = line.quantity,
                    deliveredQuantity = line.quantity,
                    rate = rate,
                    amount = amount,
                )
            }
        }
    }
    val unitCount = resolvedItems.sumOf { it.quantity }
    val tone = when {
        pkg.isHeld -> StatusPillTone.RED
        pkg.status == "delivered" -> StatusPillTone.GREEN
        pkg.status == "in_progress" -> StatusPillTone.GOLD
        else -> StatusPillTone.BLUE
    }

    val metaLine = remember(pkg) {
        val parts = listOfNotNull(
            pkg.courier?.takeIf { it.isNotEmpty() },
            pkg.trackingNumber?.takeIf { it.isNotEmpty() },
        )
        when {
            parts.isNotEmpty() -> parts.joinToString(" · ")
            pkg.deliveredAt != null -> "${wording.delivered} ${CommeraDateParser.formatAbbreviatedDateTime(pkg.deliveredAt)}"
            pkg.fulfilledAt != null -> "${wording.shipped} ${CommeraDateParser.formatAbbreviatedDateTime(pkg.fulfilledAt)}"
            else -> null
        }
    }

    Column {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (unitCount > 0) "Package ${pkg.packageNumber} ($unitCount)" else "Package ${pkg.packageNumber}",
                    color = colors.ink,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f).asHeading(),
                )
                StatusPill(text = pkg.statusLabel(wording), tone = tone)
            }

            if (metaLine != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_truck),
                        contentDescription = null,
                        tint = colors.sub,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = metaLine,
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    pkg.trackingUrl?.takeIf { it.startsWith("http") }?.let { rawUrl ->
                        Text(
                            text = "Track",
                            color = colors.hot,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier
                                .clickable(role = Role.Button) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl))) }
                                }
                                .defaultMinSize(minHeight = 48.dp)
                                .wrapContentHeight(),
                        )
                    }
                    pkg.trackingNumber?.takeIf { it.isNotEmpty() }?.let { CopyButton("tracking number", it) }
                }
            }

            resolvedItems.forEach { OrderLineItemRow(item = it, currency = currency) }

            if (pkg.canMarkDelivered && onMarkDelivered != null) {
                MerchantHairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(role = Role.Button, enabled = !isMarkingDelivered, onClick = onMarkDelivered)
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isMarkingDelivered) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.brand, strokeWidth = 2.dp)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_commera_package_check),
                            contentDescription = null,
                            tint = colors.hot,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = wording.markDelivered,
                        color = colors.hot,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderCustomerSection(order: OrderDetail) {
    val colors = CommeraThemeTokens.colors
    val context = LocalContext.current
    Column {
        OrderAddress(order.wording, order.shippingAddressLines)
        listOfNotNull(order.email?.let { "mailto" to it }, order.phone?.let { "tel" to it }).forEach { (scheme, value) ->
            Text(
                text = value,
                color = colors.hot,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) {
                        val action = if (scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_SENDTO
                        runCatching { context.startActivity(Intent(action, Uri.fromParts(scheme, value, null))) }
                    }
                    .defaultMinSize(minHeight = 48.dp)
                    .wrapContentHeight(),
            )
        }
    }
}

@Composable
fun OrderShipToSection(order: OrderDetail) {
    MerchantSection {
        OrderAddress(order.wording, order.shippingAddressLines)
    }
}

@Composable
private fun OrderAddress(wording: OrderWording, addressLines: List<String>) {
    val colors = CommeraThemeTokens.colors
    Row(verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = wording.address,
                color = colors.ink,
                modifier = Modifier.asHeading(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            if (addressLines.isEmpty()) {
                Text(text = if (wording == OrderWording.PICKUP) "No pickup address" else "No shipping address", color = colors.sub, style = MaterialTheme.typography.bodyMedium)
            }
            addressLines.forEach { line ->
                Text(text = line, color = colors.ink, style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (addressLines.isNotEmpty()) CopyButton("address", addressLines.joinToString("\n"))
    }
}

fun Context.copyText(label: String, text: String) {
    getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun CopyButton(label: String, text: String) {
    val context = LocalContext.current
    IconButton(modifier = Modifier.offset(x = 15.dp), onClick = { context.copyText(label, text) }) {
        Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = "Copy $label",
            tint = CommeraThemeTokens.colors.sub,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun unfulfilledItems(order: OrderDetail): List<OrderLineItem> =
    order.items.mapNotNull { item ->
        val remaining = item.remainingQuantity
        if (remaining <= 0) return@mapNotNull null
        val amount = if (item.quantity > 0) (item.amount * remaining) / item.quantity else item.rate * remaining
        item.copy(quantity = remaining, amount = amount)
    }
