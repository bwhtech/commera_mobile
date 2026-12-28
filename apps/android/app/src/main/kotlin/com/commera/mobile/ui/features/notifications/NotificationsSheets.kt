package com.commera.mobile.ui.features.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.core.notifications.MerchantNotification
import com.commera.mobile.core.notifications.MerchantNotificationKind
import com.commera.mobile.ui.components.CommeraLoadingView
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.components.StateNotice
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    onDismiss: () -> Unit,
    onSelectOrder: (String) -> Unit,
    onSelectLowStock: (String) -> Unit,
    onOpenPushSettings: () -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors

    var notifications by remember { mutableStateOf<List<MerchantNotification>>(emptyList()) }
    var hasLoaded by remember { mutableStateOf(false) }
    var readIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(session.activeStore?.siteOrigin) {
        notifications = session.makeNotificationsRepository().fetchNotifications(
            ordersRepository = session.makeOrdersRepository(),
            catalogRepository = session.makeCatalogRepository(),
        )
        hasLoaded = true
    }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.xl)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            MerchantSheetHeader(title = "Notifications", onDismiss = onDismiss)

            if (!hasLoaded && notifications.isEmpty()) {
                CommeraLoadingView(title = "Loading notifications")
            } else {
                Column {
                    if (notifications.isEmpty()) StateNotice("All caught up", "New orders and low stock will appear here.")
                    notifications.forEach { item ->
                        val (iconRes, iconColor, badgeFill) = when (item.kind) {
                            MerchantNotificationKind.NEW_ORDER -> Triple(R.drawable.ic_commera_orders, colors.hot, colors.tint)
                            MerchantNotificationKind.LOW_STOCK -> Triple(R.drawable.ic_commera_package, colors.warn, colors.yellow)
                        }
                        NotificationRow(
                            title = item.title,
                            subtitle = item.subtitle,
                            iconRes = iconRes,
                            iconColor = iconColor,
                            badgeFill = badgeFill,
                            isUnread = item.isUnread && item.id !in readIds,
                            onClick = {
                                readIds = readIds + item.id
                                when (item.kind) {
                                    MerchantNotificationKind.NEW_ORDER -> {
                                        item.targetOrderId?.let { id ->
                                            onDismiss()
                                            onSelectOrder(id)
                                        }
                                    }
                                    MerchantNotificationKind.LOW_STOCK -> {
                                        item.targetSkuCode?.let { code ->
                                            onDismiss()
                                            onSelectLowStock(code)
                                        }
                                    }
                                }
                            },
                        )
                        MerchantHairlineDivider()
                    }

                    NotificationRow(
                        title = "Notification settings",
                        subtitle = null,
                        iconRes = R.drawable.ic_commera_settings2,
                        iconColor = colors.ink,
                        badgeFill = colors.light,
                        isUnread = false,
                        onClick = {
                            onDismiss()
                            onOpenPushSettings()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    title: String,
    subtitle: String?,
    iconRes: Int,
    iconColor: Color,
    badgeFill: Color,
    isUnread: Boolean,
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (isUnread) stateDescription = "Unread" }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(CommeraRadii.badge))
                .background(badgeFill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.ink,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    text = it,
                    color = colors.sub,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isUnread) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.brand),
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
