package com.commera.mobile.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.commera.mobile.R
import com.commera.mobile.ui.theme.CommeraThemeTokens

/**
 * Floating glass-like pill navigation bar (`Home`, `Orders`, `Products`, `Menu`) paired with
 * a detached circular Search button, matching `FloatingTabBarView.swift` and `docs/screenshots/home.png`.
 */
@Composable
fun FloatingBottomBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    withGradientBackdrop: Boolean = true,
) {
    val colors = CommeraThemeTokens.colors
    val pillBackground = colors.paper.copy(alpha = if (colors.isDark) 0.94f else 0.92f)
    val borderColor = colors.line.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (withGradientBackdrop) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.45f to colors.surface.copy(alpha = 0.88f),
                                0.95f to colors.surface,
                            ),
                        ),
                    )
                } else {
                    Modifier.background(colors.surface)
                },
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .padding(top = 10.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = CircleShape,
                color = pillBackground,
                shadowElevation = if (colors.isDark) 4.dp else 10.dp,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTab.entries.filter { it != AppTab.FLOW }.forEach { tab ->
                        val isSelected = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.tint else Color.Transparent)
                                .clickable(role = Role.Tab) { onSelectTab(tab) }
                                .semantics { selected = isSelected },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    painter = painterResource(tab.iconRes),
                                    contentDescription = tab.title,
                                    tint = if (isSelected) colors.hot else colors.ink,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = tab.title,
                                    color = if (isSelected) colors.hot else colors.ink,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenSearch),
                shape = CircleShape,
                color = pillBackground,
                shadowElevation = if (colors.isDark) 4.dp else 10.dp,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_commera_search),
                        contentDescription = "Search store",
                        tint = colors.ink,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
        }
    }
}
