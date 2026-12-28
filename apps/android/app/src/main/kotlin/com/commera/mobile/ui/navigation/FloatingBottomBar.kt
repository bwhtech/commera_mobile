package com.commera.mobile.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlin.math.atan2
import kotlin.math.sqrt

private val SearchRise = 10.dp

private object RaisedCenterShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = with(density) {
        val center = size.width / 2
        val top = SearchRise.toPx()
        val barHeight = size.height - top
        val radius = 30.dp.toPx()
        val fillet = 10.dp.toPx()
        val dy = radius - top + fillet
        val dx = sqrt((radius + fillet) * (radius + fillet) - dy * dy)
        val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
        Outline.Generic(Path().apply {
            arcTo(Rect(0f, top, barHeight, size.height), 90f, 180f, true)
            arcTo(Rect(Offset(center - dx, top - fillet), fillet), 90f, angle - 90f, false)
            arcTo(Rect(Offset(center, radius), radius), 180f + angle, 180f - 2 * angle, false)
            arcTo(Rect(Offset(center + dx, top - fillet), fillet), 180f - angle, angle - 90f, false)
            arcTo(Rect(size.width - barHeight, top, size.width, size.height), -90f, 180f, false)
            close()
        })
    }
}

@Composable
fun FloatingBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    val compact = LocalConfiguration.current.screenWidthDp < 360
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .background(if (selectedTab == AppTab.ORDERS || selectedTab == AppTab.PRODUCTS) colors.paper else colors.surface)
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth(),
            shape = RaisedCenterShape,
            color = colors.paper,
            shadowElevation = if (colors.isDark) 0.dp else 3.dp,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(start = 4.dp, top = SearchRise + 4.dp, end = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomBarTab(AppTab.HOME, selectedTab, onSelectTab)
                BottomBarTab(AppTab.ORDERS, selectedTab, onSelectTab)
                Spacer(Modifier.width(if (compact) 56.dp else 64.dp))
                BottomBarTab(AppTab.PRODUCTS, selectedTab, onSelectTab)
                BottomBarTab(AppTab.MENU, selectedTab, onSelectTab)
            }
        }
        Surface(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(52.dp),
            onClick = onOpenSearch,
            shape = CircleShape,
            color = Color.Transparent,
            contentColor = colors.ink,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_commera_search),
                    contentDescription = "Search store",
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarTab(tab: AppTab, selectedTab: AppTab, onSelectTab: (AppTab) -> Unit) {
    val colors = CommeraThemeTokens.colors
    val isSelected = tab == selectedTab
    Column(
        modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .clip(CircleShape)
            .background(animateColorAsState(if (isSelected) colors.tint else Color.Transparent).value)
            .selectable(isSelected, role = Role.Tab) { onSelectTab(tab) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painter = painterResource(tab.iconRes),
            contentDescription = null,
            tint = if (isSelected) colors.hot else colors.ink,
            modifier = Modifier.size(22.dp),
        )
        BasicText(
            text = tab.title,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (isSelected) colors.hot else colors.ink,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(8.sp, 12.sp),
        )
    }
}
