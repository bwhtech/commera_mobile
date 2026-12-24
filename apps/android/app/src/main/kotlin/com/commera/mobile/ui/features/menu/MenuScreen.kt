package com.commera.mobile.ui.features.menu

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.commera.mobile.R
import com.commera.mobile.ui.components.AttentionRow
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.navigation.DashboardDestination
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.AppAppearance
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens

@Composable
fun MenuScreen(
    onOpenStoreSwitcher: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPushSettings: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenLowStock: () -> Unit,
    onOpenDestination: (DashboardDestination) -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    val lowStockValue = session.homeMetrics?.attention?.lowStock?.toString() ?: ""

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CommeraSpacing.lg)
            .padding(top = CommeraSpacing.sm, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
    ) {
        Text(
            text = "Menu",
            color = colors.ink,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
        )

        MerchantCard(
            modifier = Modifier.clickable(onClick = onOpenStoreSwitcher),
            contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                CommeraMark(size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.activeStore?.storeName ?: "Commera",
                        color = colors.ink,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Store details",
                        color = colors.sub,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_commera_chevron_right),
                    contentDescription = null,
                    tint = colors.sub,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
            Column {
                AttentionRow(
                    title = "Notifications",
                    iconRes = R.drawable.ic_commera_bell,
                    iconColor = colors.brand,
                    badgeFill = colors.tint,
                    onClick = onOpenNotifications,
                )
                MerchantHairlineDivider()
                AttentionRow(
                    title = "Notification settings",
                    iconRes = R.drawable.ic_commera_settings2,
                    iconColor = colors.ink,
                    badgeFill = colors.light,
                    onClick = onOpenPushSettings,
                )
            }
        }

        MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
            Column {
                AttentionRow(
                    title = "Scan inventory",
                    iconRes = R.drawable.ic_commera_scan_barcode,
                    iconColor = colors.cool,
                    badgeFill = colors.ice,
                    onClick = onOpenScanner,
                )
                MerchantHairlineDivider()
                AttentionRow(
                    title = "Low stock",
                    iconRes = R.drawable.ic_commera_package,
                    iconColor = colors.warn,
                    badgeFill = colors.yellow,
                    trailingValue = lowStockValue,
                    onClick = onOpenLowStock,
                )
            }
        }

        AppearanceCard()

        Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm)) {
            Text(
                text = "Store dashboard",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
            )
            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                Column {
                    DashboardMenuRow("Customers", R.drawable.ic_commera_customers) { onOpenDestination(DashboardDestination.customers) }
                    MerchantHairlineDivider()
                    DashboardMenuRow("Discounts", R.drawable.ic_commera_discounts) { onOpenDestination(DashboardDestination.discounts) }
                    MerchantHairlineDivider()
                    DashboardMenuRow("Full analytics", R.drawable.ic_commera_analytics) { onOpenDestination(DashboardDestination.analytics) }
                    MerchantHairlineDivider()
                    DashboardMenuRow("Store settings", R.drawable.ic_commera_storefront) { onOpenDestination(DashboardDestination.storeSettings) }
                    MerchantHairlineDivider()
                    AttentionRow(
                        title = "Connect Frappe store",
                        iconRes = R.drawable.ic_commera_plus,
                        iconColor = colors.brand,
                        badgeFill = colors.tint,
                        onClick = onOpenSignIn,
                    )
                    MerchantHairlineDivider()
                    DashboardMenuRow("Privacy policy", R.drawable.ic_commera_receipt_text) {
                        runCatching { uriHandler.openUri("https://commera.app/privacy") }
                    }
                    MerchantHairlineDivider()
                    DashboardMenuRow("Report content or user", R.drawable.ic_commera_receipt_text) {
                        runCatching { CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse("https://commera.app/report/")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMenuRow(
    title: String,
    iconRes: Int,
    onClick: () -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    AttentionRow(
        title = title,
        iconRes = iconRes,
        iconColor = colors.ink,
        badgeFill = colors.light,
        onClick = onClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceCard() {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val current = session.appearance

    val icon = when (current) {
        AppAppearance.SYSTEM -> Icons.Default.BrightnessAuto
        AppAppearance.LIGHT -> Icons.Default.LightMode
        AppAppearance.DARK -> Icons.Default.DarkMode
    }

    MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = 14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(CommeraRadii.badge))
                        .background(colors.light),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "Appearance",
                    color = colors.ink,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AppAppearance.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = current == mode,
                        onClick = { session.updateAppearance(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, AppAppearance.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = colors.ink,
                            activeContentColor = colors.paper,
                            activeBorderColor = colors.line,
                            inactiveContainerColor = colors.paper,
                            inactiveContentColor = colors.ink,
                            inactiveBorderColor = colors.line,
                        ),
                        modifier = Modifier.testTag("appearance_${mode.wireValue}"),
                    ) {
                        Text(mode.title)
                    }
                }
            }
        }
    }
}
