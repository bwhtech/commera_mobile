package com.commera.mobile.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlin.math.atan2
import kotlin.math.sqrt

private val SearchButtonSize = 56.dp
private val SearchArcRadius = 36.dp
private val SearchArcFillet = 10.dp
private val SearchCenterDrop = 14.dp

@Composable
fun CommeraBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val topEdge = topEdgePath()
                val fill = Path().apply {
                    addPath(topEdge)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(fill, colors.paper)
                drawPath(topEdge, colors.line, style = Stroke(1.dp.toPx()))
            }
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 4.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomBarTab(AppTab.HOME, selectedTab, onSelectTab)
            BottomBarTab(AppTab.ORDERS, selectedTab, onSelectTab)
            Spacer(Modifier.width(SearchArcRadius * 2))
            BottomBarTab(AppTab.PRODUCTS, selectedTab, onSelectTab)
            BottomBarTab(AppTab.MENU, selectedTab, onSelectTab)
        }

        Surface(
            onClick = onOpenSearch,
            modifier = Modifier.offset(y = SearchCenterDrop - SearchButtonSize / 2).size(SearchButtonSize),
            shape = CircleShape,
            color = colors.ink,
            contentColor = colors.paper,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_commera_search),
                    contentDescription = "Search store",
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarTab(tab: AppTab, selectedTab: AppTab, onSelectTab: (AppTab) -> Unit) {
    val colors = CommeraThemeTokens.colors
    val isSelected = tab == selectedTab
    val color = if (isSelected) colors.hot else colors.sub
    Column(
        modifier = Modifier
            .weight(1f)
            .height(64.dp)
            .selectable(isSelected, role = Role.Tab) { onSelectTab(tab) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(painter = painterResource(tab.iconRes), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        BasicText(
            text = tab.title,
            modifier = Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                color = color,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(8.sp, 12.sp),
        )
    }
}

private fun DrawScope.topEdgePath() = Path().apply {
    val radius = SearchArcRadius.toPx()
    val fillet = SearchArcFillet.toPx()
    val centerX = size.width / 2
    val drop = SearchCenterDrop.toPx()
    val rise = fillet + drop
    val filletOffset = sqrt((radius + fillet) * (radius + fillet) - rise * rise)
    val angle = Math.toDegrees(atan2(rise, filletOffset).toDouble()).toFloat()
    moveTo(0f, 0f)
    arcTo(Rect(Offset(centerX - filletOffset, -fillet), fillet), 90f, angle - 90f, false)
    arcTo(Rect(Offset(centerX, drop), radius), 180f + angle, 180f - 2 * angle, false)
    arcTo(Rect(Offset(centerX + filletOffset, -fillet), fillet), 180f - angle, angle - 90f, false)
    lineTo(size.width, 0f)
}
