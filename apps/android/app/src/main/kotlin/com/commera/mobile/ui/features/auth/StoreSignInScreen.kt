package com.commera.mobile.ui.features.auth

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.commera.mobile.core.auth.FrappeOAuthConfiguration
import com.commera.mobile.core.auth.SiteDiscoveryResult
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class LoginMethod(val title: String) {
    OAUTH_PKCE("Frappe OAuth"),
    API_TOKEN("API Key"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreSignInScreen(
    isModal: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    onSignedIn: (() -> Unit)? = null,
) {
    val session = LocalAppSession.current
    val colors = CommeraThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var siteUrlText by remember { mutableStateOf("") }
    var discovery by remember { mutableStateOf<SiteDiscoveryResult?>(null) }
    var loginMethod by remember { mutableStateOf(LoginMethod.OAUTH_PKCE) }
    var clientIdText by remember { mutableStateOf("") }
    var apiKeyText by remember { mutableStateOf("") }
    var apiSecretText by remember { mutableStateOf("") }
    var copiedRedirectUri by remember { mutableStateOf(false) }

    val redirectUri = "${FrappeOAuthConfiguration.DEFAULT_REDIRECT_SCHEME}://oauth"

    fun probeSite() {
        scope.launch {
            val result = session.discoverStore(siteUrlText)
            if (result != null) {
                discovery = result
                result.discoveredClientId?.let { id ->
                    clientIdText = id
                    loginMethod = LoginMethod.OAUTH_PKCE
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(CommeraSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xl),
    ) {
        if (isModal && onDismiss != null) {
            MerchantSheetHeader(title = "Sign in", onDismiss = onDismiss)
        }

        Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm)) {
            CommeraMark(size = 44.dp)
            Text(
                text = "Connect a Commera store",
                color = colors.ink,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Works with production stores, Tailscale benches, or local Frappe development servers.",
                color = colors.sub,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        val currentDiscovery = discovery
        if (currentDiscovery == null) {
            MerchantCard(cornerRadius = CommeraRadii.card) {
                Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                    Text(
                        text = "Store URL",
                        color = colors.sub,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    OutlinedTextField(
                        value = siteUrlText,
                        onValueChange = { siteUrlText = it },
                        placeholder = { Text("https://my-store.tailxxxx.ts.net or http://127.0.0.1:8100") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(onGo = { probeSite() }),
                        colors = fieldColors(),
                        shape = RoundedCornerShape(CommeraRadii.control),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("storeUrlField"),
                    )
                    Text(
                        text = "Accepts Tailscale HTTPS (*.ts.net), local bench HTTP (http://127.0.0.1:8100 / 10.0.2.2:8100), or any Frappe Commera domain.",
                        color = colors.sub,
                        style = MaterialTheme.typography.bodySmall,
                    )

                    session.errorMessage?.let { err ->
                        SignInErrorRow(err)
                    }

                    Button(
                        onClick = { probeSite() },
                        enabled = !session.isDiscoveringSite,
                        shape = RoundedCornerShape(CommeraRadii.control),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("continueStoreUrlButton"),
                    ) {
                        if (session.isDiscoveringSite) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(
                            text = if (session.isDiscoveringSite) "Checking site..." else "Continue",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        session.signInDemoStore()
                        onSignedIn?.invoke()
                    }
                },
                shape = RoundedCornerShape(CommeraRadii.control),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tryDemoStoreButton"),
            ) {
                Text(
                    text = "Try Demo Store",
                    color = colors.ink,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        } else {
            MerchantCard(cornerRadius = CommeraRadii.card) {
                Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.lg)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CommeraRadii.control))
                            .background(colors.mint.copy(alpha = 0.65f))
                            .padding(CommeraSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CommeraSpacing.md),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.good,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentDiscovery.discoveredStoreName ?: currentDiscovery.hostDisplay,
                                color = colors.ink,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = currentDiscovery.siteOrigin,
                                color = colors.sub,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(onClick = {
                            discovery = null
                            session.errorMessage = null
                        }) {
                            Text("Change", color = colors.hot, fontWeight = FontWeight.Bold)
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LoginMethod.entries.forEachIndexed { index, method ->
                            SegmentedButton(
                                selected = loginMethod == method,
                                onClick = { loginMethod = method },
                                shape = SegmentedButtonDefaults.itemShape(index, LoginMethod.entries.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = colors.ink,
                                    activeContentColor = colors.paper,
                                    activeBorderColor = colors.line,
                                    inactiveContainerColor = colors.paper,
                                    inactiveContentColor = colors.ink,
                                    inactiveBorderColor = colors.line,
                                ),
                                modifier = Modifier.testTag("loginMethod_${method.name}"),
                            ) {
                                Text(method.title)
                            }
                        }
                    }

                    if (loginMethod == LoginMethod.OAUTH_PKCE) {
                        if (currentDiscovery.discoveredClientId != null) {
                            Text(
                                text = "OAuth Client ID auto-discovered from site",
                                color = colors.good,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
                                Text(
                                    text = "OAuth Client ID",
                                    color = colors.sub,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                OutlinedTextField(
                                    value = clientIdText,
                                    onValueChange = { clientIdText = it },
                                    placeholder = { Text("Paste OAuth Client ID from Frappe Desk") },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    shape = RoundedCornerShape(CommeraRadii.control),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("oauthClientIdField"),
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(CommeraRadii.control))
                                    .background(colors.surface)
                                    .padding(CommeraSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Redirect URI: $redirectUri",
                                        color = colors.sub,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Redirect URI", redirectUri))
                                        copiedRedirectUri = true
                                        scope.launch {
                                            delay(2000)
                                            copiedRedirectUri = false
                                        }
                                    }) {
                                        Text(if (copiedRedirectUri) "Copied" else "Copy", color = colors.brand)
                                    }
                                }
                                Text(
                                    text = "In Frappe Desk -> OAuth Client: Grant Type = Authorization Code, Token Endpoint Auth Method = None.",
                                    color = colors.sub,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }

                        Button(
                            onClick = {
                                session.startOAuthSignIn(
                                    discovery = currentDiscovery,
                                    clientId = clientIdText,
                                    launcherContext = context,
                                    onSignedIn = onSignedIn,
                                )
                            },
                            enabled = !session.isSigningIn,
                            shape = RoundedCornerShape(CommeraRadii.control),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("signInWithOAuthButton"),
                        ) {
                            if (session.isSigningIn) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                            }
                            Text(
                                text = if (session.isSigningIn) "Signing in..." else "Sign in with Frappe OAuth",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.md)) {
                            Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
                                Text(
                                    text = "API Key",
                                    color = colors.sub,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                OutlinedTextField(
                                    value = apiKeyText,
                                    onValueChange = { apiKeyText = it },
                                    placeholder = { Text("From Frappe User -> API Access") },
                                    singleLine = true,
                                    colors = fieldColors(),
                                    shape = RoundedCornerShape(CommeraRadii.control),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("apiKeyField"),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(CommeraSpacing.xs)) {
                                Text(
                                    text = "API Secret",
                                    color = colors.sub,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                OutlinedTextField(
                                    value = apiSecretText,
                                    onValueChange = { apiSecretText = it },
                                    placeholder = { Text("Paste API Secret") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    colors = fieldColors(),
                                    shape = RoundedCornerShape(CommeraRadii.control),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("apiSecretField"),
                                )
                            }
                            Text(
                                text = "Stored in Android Keystore-encrypted storage per site origin.",
                                color = colors.sub,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        val ok = session.signInWithApiToken(
                                            discovery = currentDiscovery,
                                            apiKey = apiKeyText,
                                            apiSecret = apiSecretText,
                                        )
                                        if (ok) onSignedIn?.invoke()
                                    }
                                },
                                enabled = !session.isSigningIn,
                                shape = RoundedCornerShape(CommeraRadii.control),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("verifyApiTokenButton"),
                            ) {
                                if (session.isSigningIn) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    Spacer(Modifier.size(8.dp))
                                }
                                Text(
                                    text = if (session.isSigningIn) "Verifying store..." else "Verify & Sign in",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }

                    session.errorMessage?.let { err ->
                        SignInErrorRow(err)
                    }
                }
            }
        }
    }
}

@Composable
private fun SignInErrorRow(message: String) {
    val colors = CommeraThemeTokens.colors
    Row(
        modifier = Modifier.testTag("signInErrorLabel"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = colors.bad, modifier = Modifier.size(18.dp))
        Text(text = message, color = colors.bad, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CommeraThemeTokens.colors.brand,
    unfocusedBorderColor = CommeraThemeTokens.colors.line,
    focusedContainerColor = CommeraThemeTokens.colors.surface,
    unfocusedContainerColor = CommeraThemeTokens.colors.surface,
    focusedTextColor = CommeraThemeTokens.colors.ink,
    unfocusedTextColor = CommeraThemeTokens.colors.ink,
)
