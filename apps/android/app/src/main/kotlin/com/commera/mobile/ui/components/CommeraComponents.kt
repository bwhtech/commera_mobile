package com.commera.mobile.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.core.catalog.ProductStockTone
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import com.commera.mobile.ui.theme.parseHexColor
import kotlin.math.PI
import kotlin.math.sin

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

fun ProductStockTone.toPillTone(): StatusPillTone = when (this) {
    ProductStockTone.NORMAL -> StatusPillTone.GREEN
    ProductStockTone.WARNING -> StatusPillTone.GOLD
    ProductStockTone.CRITICAL -> StatusPillTone.RED
    ProductStockTone.DRAFT -> StatusPillTone.GRAY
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
fun MerchantCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CommeraRadii.card,
    contentPadding: PaddingValues = PaddingValues(horizontal = CommeraSpacing.lg, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = colors.paper,
        shadowElevation = if (colors.isDark) 0.dp else 1.5.dp,
        border = if (colors.isDark) BorderStroke(1.dp, colors.line.copy(alpha = 0.6f)) else null,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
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
            .clip(RoundedCornerShape(8.dp))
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

@Composable
fun IconCircleButton(
    contentDescription: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showsDot: Boolean = false,
    isOnGroupedBackground: Boolean = false,
) {
    val colors = CommeraThemeTokens.colors
    val fill = if (isOnGroupedBackground) colors.paper else colors.light
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = fill,
            shadowElevation = if (isOnGroupedBackground && !colors.isDark) 1.5.dp else 0.dp,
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
        if (showsDot) {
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
            .padding(horizontal = CommeraSpacing.xl, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEach { tab ->
            val selected = tab == selectedTab
            Surface(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(CircleShape)
                    .selectable(selected = selected, role = Role.Tab) { onSelect(tab) },
                shape = CircleShape,
                color = animateColorAsState(if (selected) colors.ink else colors.light, tween(150)).value,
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
    isOnGroupedBackground: Boolean = false,
) {
    val colors = CommeraThemeTokens.colors
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(14.dp)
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
            .background(if (isOnGroupedBackground) colors.paper else colors.light, shape)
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
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.ink,
            contentColor = colors.paper,
            disabledContainerColor = colors.ink.copy(alpha = 0.35f),
            disabledContentColor = colors.paper.copy(alpha = 0.7f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colors.paper,
                strokeWidth = 2.2.dp,
            )
        } else {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun StockStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    range: IntRange = 0..99_999,
    decreaseFloor: Int = range.first,
) {
    val colors = CommeraThemeTokens.colors
    val decEnabled = value > decreaseFloor
    val incEnabled = value < range.last

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.light)
            .semantics { contentDescription = "$label: $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clickable(enabled = decEnabled, role = Role.Button) {
                    onValueChange((value - 1).coerceIn(range))
                },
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
                .clickable(enabled = incEnabled, role = Role.Button) {
                    onValueChange((value + 1).coerceIn(range))
                },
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
fun AttentionRow(
    title: String,
    @DrawableRes iconRes: Int,
    iconColor: Color,
    badgeFill: Color,
    trailingValue: String = "",
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(CommeraRadii.badge))
                .background(badgeFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp),
            )
        }

        Text(
            text = title,
            color = colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )

        if (trailingValue.isNotEmpty()) {
            Text(
                text = trailingValue,
                color = colors.ink,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Icon(
            painter = painterResource(R.drawable.ic_commera_chevron_right),
            contentDescription = null,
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
            modifier = Modifier.weight(1f),
        )
        IconCircleButton(
            contentDescription = "Close",
            iconRes = R.drawable.ic_commera_x,
            onClick = onDismiss,
        )
    }
}

@Composable
fun ToastBanner(
    message: String?,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = colors.ink,
            shadowElevation = 6.dp,
        ) {
            Text(
                text = message.orEmpty(),
                color = colors.paper,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
            )
        }
    }
}

enum class LoaderIllustration {
    STOREFRONT,
    CATALOG_SHUFFLE,
    ON_THE_MOVE,
}

@Composable
fun CommeraLoadingView(
    title: String,
    illustration: LoaderIllustration = LoaderIllustration.STOREFRONT,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    val transition = rememberInfiniteTransition(label = "commera_loader")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600),
            repeatMode = RepeatMode.Restart,
        ),
        label = "loader_phase",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        val bounce = sin(phase * 2f * PI.toFloat())
        Box(
            modifier = Modifier
                .size(92.dp)
                .offset(y = (bounce * 4f).dp),
            contentAlignment = Alignment.Center,
        ) {
            val iconRes = when (illustration) {
                LoaderIllustration.STOREFRONT -> R.drawable.ic_commera_storefront
                LoaderIllustration.CATALOG_SHUFFLE -> R.drawable.ic_commera_products
                LoaderIllustration.ON_THE_MOVE -> R.drawable.ic_commera_truck
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.tint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = colors.brand,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Text(
            text = title,
            color = colors.ink,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}
