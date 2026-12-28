package com.commera.mobile.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.commera.mobile.ui.theme.CommeraThemeTokens

@Composable
fun FloatingBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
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
            shape = CircleShape,
            color = colors.paper,
            shadowElevation = if (colors.isDark) 0.dp else 3.dp,
            border = BorderStroke(1.dp, colors.line),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomBarTab(AppTab.HOME, selectedTab, onSelectTab)
                BottomBarTab(AppTab.ORDERS, selectedTab, onSelectTab)
                BottomBarTab(AppTab.PRODUCTS, selectedTab, onSelectTab)
                BottomBarTab(AppTab.MENU, selectedTab, onSelectTab)
            }
        }
    }
}

@Composable
private fun RowScope.BottomBarTab(tab: AppTab, selectedTab: AppTab, onSelectTab: (AppTab) -> Unit) {
    val colors = CommeraThemeTokens.colors
    val isSelected = tab == selectedTab
    val maxTextScale = if (LocalConfiguration.current.screenWidthDp < 360) 1f else 1.25f
    val contentColor by animateColorAsState(if (isSelected) colors.hot else colors.ink, tween(150))
    val pillColor by animateColorAsState(if (isSelected) colors.tint else colors.tint.copy(alpha = 0f), tween(150))
    Column(
        modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .clip(CircleShape)
            .background(pillColor)
            .selectable(isSelected, role = Role.Tab) { onSelectTab(tab) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painter = painterResource(tab.iconRes),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = tab.title,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = with(LocalDensity.current) { (12.dp * fontScale.coerceAtMost(maxTextScale)).toSp() },
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}
