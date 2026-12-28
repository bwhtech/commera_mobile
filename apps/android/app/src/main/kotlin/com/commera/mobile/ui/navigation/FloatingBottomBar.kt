package com.commera.mobile.ui.navigation

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.ui.theme.CommeraThemeTokens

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
            .padding(horizontal = 10.dp, vertical = 8.dp),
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
                Surface(
                    modifier = Modifier.padding(horizontal = if (compact) 2.dp else 6.dp).size(if (compact) 48.dp else 52.dp),
                    onClick = onOpenSearch,
                    shape = CircleShape,
                    color = colors.paper,
                    contentColor = colors.ink,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_commera_search),
                            contentDescription = "Search store",
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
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
