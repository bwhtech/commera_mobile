package com.commera.mobile.ui.features.menu

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantHairlineDivider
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

    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= 33) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            },
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsGranted = granted
    }

    Scaffold(
        containerColor = colors.surface,
        topBar = { OrderTopBar(title = "Notification settings", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(CommeraSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                Column {
                    PushToggleRow(
                        title = "New orders",
                        checked = prefs.newOrders,
                        onCheckedChange = { session.updateNotificationPreferences(prefs.copy(newOrders = it)) },
                    )
                    MerchantHairlineDivider()
                    PushToggleRow(
                        title = "Low stock",
                        checked = prefs.lowStock,
                        onCheckedChange = { session.updateNotificationPreferences(prefs.copy(lowStock = it)) },
                    )
                    MerchantHairlineDivider()
                    PushToggleRow(
                        title = "Payouts",
                        checked = prefs.payouts,
                        onCheckedChange = { session.updateNotificationPreferences(prefs.copy(payouts = it)) },
                    )
                }
            }

            Text(
                text = "Push delivery",
                color = colors.sub,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
            )

            MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                Column {
                    PushValueRow(
                        title = "Permission",
                        value = if (notificationsGranted) "Enabled" else "Not enabled",
                    )
                    if (!notificationsGranted && Build.VERSION.SDK_INT >= 33) {
                        MerchantHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Enable push notifications",
                                color = colors.brand,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }

            session.activeStore?.let { store ->
                Text(
                    text = "Target store",
                    color = colors.sub,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = CommeraSpacing.xs),
                )
                MerchantCard(contentPadding = PaddingValues(horizontal = CommeraSpacing.lg, vertical = CommeraSpacing.xs)) {
                    Column {
                        PushValueRow("Store", store.storeName)
                        MerchantHairlineDivider()
                        PushValueRow("Origin", store.hostDisplay)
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
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.brand,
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
