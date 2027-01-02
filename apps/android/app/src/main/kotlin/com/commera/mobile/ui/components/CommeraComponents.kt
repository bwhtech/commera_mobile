package com.commera.mobile.ui.components

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.commera.mobile.core.networking.CommeraApiException
import com.commera.mobile.R
import com.commera.mobile.core.catalog.ProductListing
import com.commera.mobile.core.catalog.ProductStockTone
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import com.commera.mobile.ui.theme.parseHexColor
import kotlinx.coroutines.launch

enum class StatusPillTone {
    GREEN,
    GOLD,
    BLUE,
    RED,
    GRAY,
    PEACH;

    @Composable
    fun foreground(): Color {
        val c = CommeraThemeTokens.colors
        return when (this) {
            GREEN -> c.good
            GOLD -> c.warn
            BLUE -> c.cool
            RED -> c.bad
            GRAY -> c.sub
            PEACH -> c.hot
        }
    }

    @Composable
    fun background(): Color {
        val c = CommeraThemeTokens.colors
        return when (this) {
            GREEN -> c.mint
            GOLD -> c.yellow
            BLUE -> c.ice
            RED -> c.rose
            GRAY -> c.light
            PEACH -> c.tint
        }
    }

    val usesHollowDot: Boolean get() = this == GOLD
}

@Composable
fun ProductStockTone.textColor(): Color {
    val c = CommeraThemeTokens.colors
    return when (this) {
        ProductStockTone.NORMAL -> c.sub
        ProductStockTone.WARNING -> c.warn
        ProductStockTone.CRITICAL -> c.bad
        ProductStockTone.DRAFT -> c.sub
    }
}

@Composable
fun stockLine(prefix: String, listing: ProductListing): AnnotatedString {
    val tone = listing.stockTone.textColor()
    return buildAnnotatedString {
        append("$prefix · ")
        withStyle(SpanStyle(color = tone)) { append(listing.lowStockSummary) }
    }
}

@Composable
fun CommeraMark(size: Dp = 32.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_commera_mark),
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.25f)),
    )
}

@Composable
fun MerchantSection(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = CommeraSpacing.xs), content = content)
}

@Composable
fun MerchantHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 0.8.dp,
        color = CommeraThemeTokens.colors.line,
    )
}

@Composable
fun StatusPill(
    text: String,
    tone: StatusPillTone,
    modifier: Modifier = Modifier,
    showsDot: Boolean = true,
) {
    val fg = tone.foreground()
    val bg = tone.background()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(CommeraRadii.chip))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showsDot) {
            Canvas(modifier = Modifier.size(7.dp)) {
                if (tone.usesHollowDot) {
                    drawCircle(
                        color = fg,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                    )
                } else {
                    drawCircle(color = fg.copy(alpha = 0.85f))
                }
            }
        }
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SwatchDot(
    hex: String?,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier,
) {
    val parsed = parseHexColor(hex) ?: return
    val colors = CommeraThemeTokens.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(parsed)
            .border(0.8.dp, colors.ink.copy(alpha = 0.14f), CircleShape),
    )
}

fun Modifier.asHeading() = semantics { heading() }

fun Modifier.announced() = semantics { liveRegion = LiveRegionMode.Polite }

@Composable
fun IconCircleButton(
    contentDescription: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dotDescription: String? = null,
) {
    val colors = CommeraThemeTokens.colors
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { dotDescription?.let { stateDescription = it } },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = colors.light,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = contentDescription,
                    tint = colors.ink,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (dotDescription != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-5).dp, y = 5.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(colors.brand)
                    .border(1.5.dp, colors.paper, CircleShape),
            )
        }
    }
}

@Composable
fun <T> FilterTabStrip(
    tabs: List<T>,
    selectedTab: T,
    titleFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = CommeraSpacing.lg, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { tab ->
            val selected = tab == selectedTab
            Surface(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(CircleShape)
                    .selectable(selected = selected, role = Role.Tab) { onSelect(tab) },
                shape = CircleShape,
                color = if (selected) colors.ink else colors.light,
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = titleFor(tab),
                        color = if (selected) colors.paper else colors.ink,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SearchFieldBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(CommeraRadii.control)
    var focused by remember { mutableStateOf(false) }

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
        cursorBrush = SolidColor(colors.brand),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = placeholder }
            .background(colors.light, shape)
            .then(if (focused) Modifier.border(1.5.dp, colors.brand, shape) else Modifier),
        decorationBox = { input ->
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(start = 14.dp, end = if (query.isEmpty()) 14.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_commera_search),
                    contentDescription = null,
                    tint = colors.sub,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = colors.sub,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    input()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, "Clear search", Modifier.size(18.dp), tint = colors.sub)
                    }
                }
            }
        },
    )
}

@Composable
fun PrimaryCapsuleButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val colors = CommeraThemeTokens.colors
    val interactions = remember { MutableInteractionSource() }
    val isPressed by interactions.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (isPressed) 0.97f else 1f, tween(120, easing = StrongEaseOut))
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interactions,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.ink,
            contentColor = colors.paper,
            disabledContainerColor = colors.line,
            disabledContentColor = colors.sub,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colors.sub,
                strokeWidth = 2.2.dp,
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun StockStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    range: IntRange = 0..99_999,
) {
    val colors = CommeraThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val step = { by: Int ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onValueChange((value + by).coerceIn(range))
    }
    val decEnabled = value > range.first
    val incEnabled = value < range.last

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(CommeraRadii.control))
            .background(colors.light)
            .semantics { contentDescription = "$label: $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(enabled = decEnabled, role = Role.Button) { step(-1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_commera_minus),
                contentDescription = "Decrease $label",
                tint = if (decEnabled) colors.ink else colors.sub.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
            )
        }

        BasicTextField(
            value = value.toString(),
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }
                if (digits.isEmpty()) {
                    onValueChange(range.first)
                } else {
                    digits.toIntOrNull()?.let { onValueChange(it.coerceIn(range)) }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(
                color = colors.ink,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions.Default,
            cursorBrush = SolidColor(colors.brand),
            modifier = Modifier.width(60.dp),
        )

        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(enabled = incEnabled, role = Role.Button) { step(1) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_commera_plus),
                contentDescription = "Increase $label",
                tint = if (incEnabled) colors.ink else colors.sub.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun Modifier.switchable(isOn: Boolean, onChange: (Boolean) -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    return toggleable(isOn, role = Role.Switch) {
        haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        onChange(it)
    }
}

class QuickAction(val title: String, @DrawableRes val iconRes: Int, val onClick: () -> Unit)

@Composable
fun QuickActionsBox(
    title: String,
    actions: List<QuickAction>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    var isOpen by remember { mutableStateOf(false) }
    Box(
        modifier.combinedClickable(
            role = Role.Button,
            onClick = onClick,
            onLongClickLabel = "Show quick actions",
            onLongClick = { isOpen = true },
        ),
    ) {
        content()
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            shape = RoundedCornerShape(CommeraRadii.card),
            containerColor = colors.paper,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Text(
                text = title,
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = CommeraSpacing.md, vertical = CommeraSpacing.sm),
            )
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.title, style = MaterialTheme.typography.bodyLarge) },
                    leadingIcon = { Icon(painterResource(action.iconRes), null, Modifier.size(20.dp), tint = colors.ink) },
                    onClick = {
                        isOpen = false
                        action.onClick()
                    },
                )
            }
        }
    }
}

/** Swiping the row left past a third of its width runs [action], then the row slides back. */
@Composable
fun SwipeAction(action: QuickAction?, content: @Composable () -> Unit) {
    if (action == null) return content()
    val colors = CommeraThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    val currentAction by rememberUpdatedState(action)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                currentAction.onClick()
            }
            false
        },
        positionalThreshold = { it / 3 },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) Row(
                modifier = Modifier.fillMaxSize().background(colors.hot).padding(horizontal = CommeraSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(action.iconRes), null, Modifier.size(20.dp), tint = colors.paper)
                Text(action.title, color = colors.paper, style = MaterialTheme.typography.titleSmall)
            }
        },
    ) {
        Box(Modifier.background(colors.paper)) { content() }
    }
}

@Composable
fun MenuRow(
    title: String,
    @DrawableRes iconRes: Int,
    opensBrowser: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Icon(painterResource(iconRes), null, Modifier.width(34.dp).height(22.dp), tint = colors.ink)
        Text(
            text = title,
            color = colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )

        Icon(
            painter = if (opensBrowser) rememberVectorPainter(Icons.AutoMirrored.Outlined.OpenInNew) else painterResource(R.drawable.ic_commera_chevron_right),
            contentDescription = if (opensBrowser) "Opens in browser" else null,
            tint = colors.sub,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
fun MerchantSheetHeader(
    title: String,
    onDismiss: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.ink,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).asHeading(),
        )
        IconCircleButton(
            contentDescription = "Close",
            iconRes = R.drawable.ic_commera_x,
            onClick = onDismiss,
            modifier = Modifier.offset(x = 4.dp),
        )
    }
}

@Composable
fun StateNotice(
    title: String,
    message: String,
    actionTitle: String? = null,
    onAction: () -> Unit = {},
    secondaryTitle: String? = null,
    onSecondary: () -> Unit = {},
) {
    val colors = CommeraThemeTokens.colors
    val isOffline = message == CommeraApiException.Offline.userMessage
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CommeraSpacing.lg, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isOffline) {
            Icon(painterResource(R.drawable.ic_commera_wifi_off), contentDescription = null, tint = colors.sub, modifier = Modifier.size(32.dp))
        }
        Text(text = if (isOffline) "No connection" else title, color = colors.ink, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.announced())
        Text(text = message, color = colors.sub, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (actionTitle != null) {
            OutlinedButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(text = actionTitle, color = colors.hot, fontWeight = FontWeight.SemiBold)
            }
        }
        if (secondaryTitle != null) {
            TextButton(onClick = onSecondary) { Text(secondaryTitle, color = colors.ink) }
        }
    }
}

fun Modifier.fadesUnderHeader(state: ScrollableState, color: Color) = drawWithContent {
    drawContent()
    val height = 16.dp.toPx()
    if (state.canScrollBackward) {
        drawRect(Brush.verticalGradient(listOf(color, color.copy(alpha = 0f)), endY = height), size = size.copy(height = height))
    }
}

@Composable
fun Modifier.fadesInAfter(isLoading: Boolean): Modifier {
    val shown by animateFloatAsState(if (isLoading) 0f else 1f, tween(200, easing = StrongEaseOut), label = "content")
    return graphicsLayer { alpha = if (isLoading) 1f else shown }
}

@Composable
fun SavedDataBanner(isVisible: Boolean) {
    val colors = CommeraThemeTokens.colors
    AnimatedVisibility(
        visible = isVisible,
        enter = expandVertically(tween(200, easing = StrongEaseOut)) + fadeIn(tween(200)),
        exit = shrinkVertically(tween(150, easing = StrongEaseOut)) + fadeOut(tween(150)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs).announced(),
            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_commera_wifi_off), contentDescription = null, tint = colors.sub, modifier = Modifier.size(16.dp))
            Text("No connection. Showing saved data.", color = colors.sub, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun OnReconnect(onReconnect: () -> Unit) {
    val context = LocalContext.current
    val currentOnReconnect by rememberUpdatedState(onReconnect)
    val scope = rememberCoroutineScope()
    DisposableEffect(context) {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            private var wasOffline = connectivity.activeNetwork == null

            override fun onLost(network: Network) {
                wasOffline = true
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                if (!wasOffline || !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
                wasOffline = false
                scope.launch { currentOnReconnect() }
            }
        }
        connectivity.registerDefaultNetworkCallback(callback)
        onDispose { connectivity.unregisterNetworkCallback(callback) }
    }
}

@Composable
fun BottomFade(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(16.dp).background(Brush.verticalGradient(listOf(color.copy(alpha = 0f), color))))
}

val StrongEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

data class ToastMessage(val message: String, val isSuccess: Boolean = false)

@Composable
fun ToastBanner(toast: ToastMessage?, modifier: Modifier = Modifier) {
    val colors = CommeraThemeTokens.colors
    val haptics = LocalHapticFeedback.current
    var shown by remember { mutableStateOf(ToastMessage("")) }
    if (toast != null) shown = toast
    LaunchedEffect(toast) {
        if (toast != null) haptics.performHapticFeedback(if (toast.isSuccess) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
    }
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically(tween(200, easing = StrongEaseOut)) { it / 2 } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(150, easing = StrongEaseOut)) { it / 2 } + fadeOut(tween(150)),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(CommeraRadii.card),
            color = colors.ink,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
            ) {
                if (shown.isSuccess) {
                    Box(Modifier.size(20.dp).background(colors.good, CircleShape), Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_commera_check), null, Modifier.size(12.dp), tint = colors.paper)
                    }
                }
                Text(
                    text = shown.message,
                    modifier = Modifier.announced(),
                    color = colors.paper,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
fun productGridColumns(): Int {
    val columnsPerPhoneWidth = if (LocalDensity.current.fontScale >= 1.3f) 1 else 2
    return columnsPerPhoneWidth * maxOf(1, LocalConfiguration.current.screenWidthDp / 360)
}

enum class LoadingLayout { ROWS, GRID, CARDS, HOME }

@Composable
fun CommeraLoadingView(
    title: String,
    modifier: Modifier = Modifier,
    layout: LoadingLayout = LoadingLayout.ROWS,
    rows: Int = 6,
) {
    val pulse by rememberInfiniteTransition(label = "loading").animateFloat(
        initialValue = 1f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "loading_pulse",
    )
    val gridColumns = productGridColumns()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = title }
            .graphicsLayer { alpha = pulse },
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xxl),
    ) {
        when (layout) {
            LoadingLayout.ROWS -> repeat(rows) { LoadingRow(photoSize = 64.dp) }
            LoadingLayout.GRID -> repeat(maxOf(2, gridColumns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                    repeat(gridColumns) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                            LoadingBlock(Modifier.fillMaxWidth().aspectRatio(0.82f), CommeraRadii.card)
                            LoadingLines()
                        }
                    }
                }
            }
            LoadingLayout.CARDS -> repeat(2) {
                LoadingBlock(Modifier.fillMaxWidth().height(240.dp), CommeraRadii.card)
                LoadingLines()
            }
            LoadingLayout.HOME -> {
                Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                    LoadingBlock(Modifier.size(width = 88.dp, height = 14.dp))
                    LoadingBlock(Modifier.size(width = 184.dp, height = 36.dp))
                    LoadingBlock(Modifier.fillMaxWidth().height(176.dp), CommeraRadii.control)
                    Row { repeat(3) { Box(Modifier.weight(1f)) { LoadingLines(width = 72.dp) } } }
                }
                LoadingBlock(Modifier.size(width = 152.dp, height = 20.dp))
                repeat(3) { LoadingRow(photoSize = 52.dp) }
            }
        }
    }
}

@Composable
private fun LoadingRow(photoSize: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
        LoadingBlock(Modifier.size(photoSize), CommeraRadii.control)
        LoadingLines()
        Spacer(Modifier.weight(1f))
        LoadingBlock(Modifier.size(width = 48.dp, height = 14.dp))
    }
}

@Composable
private fun LoadingLines(width: Dp = 136.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm)) {
        LoadingBlock(Modifier.size(width = width, height = 14.dp))
        LoadingBlock(Modifier.size(width = width * 0.65f, height = 12.dp))
    }
}

@Composable
private fun LoadingBlock(modifier: Modifier, radius: Dp = CommeraRadii.chip) {
    Box(modifier.background(CommeraThemeTokens.colors.line, RoundedCornerShape(radius)))
}
