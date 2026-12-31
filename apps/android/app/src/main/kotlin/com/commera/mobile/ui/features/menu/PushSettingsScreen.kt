package com.commera.mobile.ui.features.menu

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSection
import com.commera.mobile.ui.components.asHeading
import com.commera.mobile.ui.components.fadesUnderHeader
import com.commera.mobile.ui.components.switchable
import com.commera.mobile.ui.features.orders.OrderTopBar
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens

@Composable
fun PushSettingsScreen(onBack: () -> Unit) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val context = LocalContext.current
    val prefs = session.notificationPreferences

    var notificationsGranted by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsGranted = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    val scrollState = rememberScrollState()
    Scaffold(
        containerColor = colors.paper,
        topBar = { OrderTopBar(title = "Notification settings", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .fadesUnderHeader(scrollState, colors.paper)
                .verticalScroll(scrollState)
                .padding(CommeraSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            Text(
                text = "On this phone",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.asHeading(),
            )

            MerchantSection {
                Column {
                    PushValueRow(
                        title = "Permission",
                        value = if (notificationsGranted) "Enabled" else "Not enabled",
                    )
                    if (!notificationsGranted) {
                        MerchantHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(role = Role.Button) {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                    )
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Turn on in phone settings",
                                color = colors.hot,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }

            MerchantSection {
                Column {
                    PushToggleRow(
                        title = "Orders",
                        checked = prefs.newOrders,
                        onCheckedChange = { session.updateNotificationPreferences(prefs.copy(newOrders = it)) },
                    )
                    MerchantHairlineDivider()
                    PushToggleRow(
                        title = "Low stock",
                        checked = prefs.lowStock,
                        onCheckedChange = { session.updateNotificationPreferences(prefs.copy(lowStock = it)) },
                    )
                }
            }

            session.activeStore?.let { store ->
                Text(
                    text = "Store",
                    color = colors.sub,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.asHeading(),
                )
                MerchantSection {
                    Column {
                        PushValueRow("Name", store.storeName)
                        MerchantHairlineDivider()
                        PushValueRow("Web address", store.hostDisplay)
                    }
                }
            }
        }
    }
}

@Composable
private fun PushToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .switchable(checked, onCheckedChange)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.ink,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.paper,
                checkedTrackColor = colors.good,
            ),
        )
    }
}

@Composable
private fun PushValueRow(title: String, value: String) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = colors.ink, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, color = colors.sub, style = MaterialTheme.typography.bodyLarge)
    }
}
