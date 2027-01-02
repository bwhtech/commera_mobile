package com.commera.mobile.ui.features.menu

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.commera.mobile.R
import com.commera.mobile.core.push.NotificationPreferences
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.MenuRow
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSection
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.fadesUnderHeader
import com.commera.mobile.ui.components.switchable
import com.commera.mobile.ui.navigation.DashboardDestination
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.AppAppearance
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.features.stores.SignOutDialog
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun MenuScreen(
    onOpenStoreSwitcher: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenDestination: (DashboardDestination) -> Unit,
    scrollToTop: Flow<Unit> = emptyFlow(),
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollToTop) { scrollToTop.collect { scrollState.animateScrollTo(0) } }
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .statusBarsPadding()
            .fadesUnderHeader(scrollState, colors.paper)
            .verticalScroll(scrollState)
            .padding(horizontal = CommeraSpacing.lg)
            .padding(top = CommeraSpacing.sm, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
    ) {
        Text(
            text = "Menu",
            color = colors.ink,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.asHeading(),
        )

        MerchantSection {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onOpenStoreSwitcher)
                        .padding(vertical = CommeraSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                ) {
                    CommeraMark(size = 34.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.activeStore?.storeName ?: "Commera",
                            color = colors.ink,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "Switch store",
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
                MenuRow(
                    title = "Connect another store",
                    iconRes = R.drawable.ic_commera_plus,
                    onClick = onOpenSignIn,
                )
            }
        }

        MerchantHairlineDivider()

        MerchantSection {
            Column {
                MenuRow(
                    title = "Scan inventory",
                    iconRes = R.drawable.ic_commera_scan_barcode,
                    onClick = onOpenScanner,
                )
            }
        }

        MerchantHairlineDivider()

        MerchantSection {
            NotificationsRow()
            AppearanceRow()
        }

        MerchantHairlineDivider()

        Column(Modifier.padding(top = CommeraSpacing.sm), verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
            Text(
                text = "Store dashboard",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.asHeading(),
            )
            MerchantSection {
                Column {
                    MenuRow("Add product", R.drawable.ic_commera_package_plus) { onOpenDestination(DashboardDestination.addProduct) }
                    MenuRow("Customers", R.drawable.ic_commera_customers) { onOpenDestination(DashboardDestination.customers) }
                    MenuRow("Discounts", R.drawable.ic_commera_discounts) { onOpenDestination(DashboardDestination.discounts) }
                    MenuRow("Full analytics", R.drawable.ic_commera_analytics) { onOpenDestination(DashboardDestination.analytics) }
                    MenuRow("Store settings", R.drawable.ic_commera_storefront) { onOpenDestination(DashboardDestination.storeSettings) }
                }
            }
        }

        MerchantHairlineDivider()

        Column(Modifier.padding(top = CommeraSpacing.sm), verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
            Text(
                text = "Help and legal",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.asHeading(),
            )
            MerchantSection {
                Column {
                    MenuRow("Privacy policy", R.drawable.ic_commera_receipt_text, opensBrowser = true) {
                        runCatching { uriHandler.openUri("https://commera.app/privacy") }
                    }
                    MenuRow("Report content or user", R.drawable.ic_commera_triangle_alert, opensBrowser = true) {
                        runCatching { CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse("https://commera.app/report/")) }
                    }
                }
            }
        }

        MerchantHairlineDivider()

        SignOutRow()
    }
}

@Composable
private fun SignOutRow() {
    val colors = CommeraThemeTokens.colors
    val store = LocalAppSession.current.activeStore ?: return
    var isConfirming by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(role = Role.Button) { isConfirming = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Icon(Icons.AutoMirrored.Outlined.Logout, null, Modifier.width(34.dp).height(22.dp), tint = colors.bad)
        Text(
            text = "Sign out",
            color = colors.bad,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
        )
    }
    if (isConfirming) SignOutDialog(store, onDismiss = { isConfirming = false })
}

@Composable
private fun NotificationsRow() {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val context = LocalContext.current
    val prefs = session.notificationPreferences
    var isAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val isOn = isAllowed && (prefs.newOrders || prefs.lowStock)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .switchable(isOn) {
                session.updateNotificationPreferences(NotificationPreferences(newOrders = it, lowStock = it, payouts = it))
                if (it && !isAllowed) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                    )
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Icon(painterResource(R.drawable.ic_commera_bell), null, Modifier.width(34.dp).height(22.dp), tint = colors.ink)
        Text(
            text = "Notifications",
            color = colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = isOn,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.paper,
                checkedTrackColor = colors.good,
                uncheckedThumbColor = colors.sub,
                uncheckedBorderColor = colors.sub,
            ),
        )
    }
}

@Composable
private fun AppearanceRow() {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val current = session.appearance
    var isOpen by remember { mutableStateOf(false) }

    val icon = when (current) {
        AppAppearance.SYSTEM -> Icons.Outlined.Contrast
        AppAppearance.LIGHT -> Icons.Outlined.LightMode
        AppAppearance.DARK -> Icons.Outlined.DarkMode
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(role = Role.DropdownList) { isOpen = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
    ) {
        Icon(icon, null, Modifier.width(34.dp).height(22.dp), tint = colors.ink)
        Text(
            text = "Appearance",
            color = colors.ink,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.weight(1f),
        )
        Box {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.sm)) {
                Text(current.title, color = colors.sub, style = MaterialTheme.typography.bodyLarge)
                Icon(painterResource(R.drawable.ic_commera_chevron_down), null, Modifier.size(15.dp), tint = colors.sub)
            }
            DropdownMenu(
                expanded = isOpen,
                onDismissRequest = { isOpen = false },
                shape = RoundedCornerShape(CommeraRadii.card),
                containerColor = colors.paper,
                border = BorderStroke(1.dp, colors.line),
            ) {
                AppAppearance.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(mode.title, style = MaterialTheme.typography.bodyLarge) },
                        trailingIcon = {
                            if (mode == current) Icon(painterResource(R.drawable.ic_commera_check), null, Modifier.size(18.dp), tint = colors.ink)
                        },
                        onClick = {
                            isOpen = false
                            session.updateAppearance(mode)
                        },
                        modifier = Modifier.semantics { selected = mode == current }.testTag("appearance_${mode.wireValue}"),
                    )
                }
            }
        }
    }
}
