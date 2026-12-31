package com.commera.mobile.ui.features.stores

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.commera.mobile.core.stores.StoreAccount
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.MerchantSection
import com.commera.mobile.ui.components.MerchantHairlineDivider
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.components.StatusPill
import com.commera.mobile.ui.components.StatusPillTone
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreSwitcherSheet(
    onDismiss: () -> Unit,
    onConnectFrappeStore: () -> Unit,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val scope = rememberCoroutineScope()
    var pendingRemoval by remember { mutableStateOf<StoreAccount?>(null) }

    ModalBottomSheet(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismissRequest = onDismiss,
        containerColor = colors.paper,
        shape = RoundedCornerShape(topStart = CommeraRadii.sheet, topEnd = CommeraRadii.sheet),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CommeraSpacing.lg)
                .padding(bottom = CommeraSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg),
        ) {
            MerchantSheetHeader(title = "Stores", onDismiss = onDismiss)

            MerchantSection {
                Column {
                    session.stores.forEachIndexed { index, store ->
                        if (index > 0) MerchantHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable(role = Role.Button) {
                                    scope.launch {
                                        session.selectStore(store)
                                        onDismiss()
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                        ) {
                            CommeraMark(size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = store.storeName,
                                        color = colors.ink,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    StatusPill(
                                        text = if (store.isDemo) "Demo" else "Live",
                                        tone = if (store.isDemo) StatusPillTone.PEACH else StatusPillTone.GREEN,
                                        showsDot = false,
                                    )
                                }
                                Text(
                                    text = store.hostDisplay,
                                    color = colors.sub,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (store.id == session.activeStore?.id) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Active",
                                    tint = colors.brand,
                                )
                            }
                            IconButton(onClick = { pendingRemoval = store }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out of ${store.storeName}",
                                    tint = colors.sub,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (session.stores.isNotEmpty()) MerchantHairlineDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(role = Role.Button) {
                                onDismiss()
                                onConnectFrappeStore()
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = colors.hot)
                        Text(
                            text = "Connect Commera store",
                            color = colors.hot,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }

                    if (session.stores.none { it.isDemo }) {
                        MerchantHairlineDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(role = Role.Button) {
                                    scope.launch {
                                        session.signInDemoStore()
                                        onDismiss()
                                    }
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = colors.hot)
                            Text(
                                text = "Try demo store",
                                color = colors.hot,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }
                }
            }

            session.activeStore?.let { active ->
                MerchantSection {
                    Column {
                        StoreMetadataRow("Location", active.locationName)
                        MerchantHairlineDivider()
                        StoreMetadataRow("Currency", active.currencyCode)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    pendingRemoval?.let { target ->
        SignOutDialog(target, onDismiss = { pendingRemoval = null })
    }
}

@Composable
fun SignOutDialog(store: StoreAccount, onDismiss: () -> Unit) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sign out?") },
        text = { Text("You'll need to sign in again to manage this store.") },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                session.removeStore(store)
            }) {
                Text("Sign out", color = colors.bad, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.ink)
            }
        },
    )
}

@Composable
private fun StoreMetadataRow(label: String, value: String) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = colors.ink, style = MaterialTheme.typography.bodyLarge)
        Text(text = value, color = colors.sub, style = MaterialTheme.typography.bodyLarge)
    }
}
