package com.commera.mobile.ui.features.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.commera.mobile.ui.components.CommeraMark
import com.commera.mobile.ui.components.MerchantCard
import com.commera.mobile.ui.components.MerchantSheetHeader
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraRadii
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.launch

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

    val busy = session.isDiscoveringSite || session.isSigningIn

    fun probeSite() {
        scope.launch {
            val result = session.discoverStore(siteUrlText) ?: return@launch
            session.startOAuthSignIn(discovery = result, launcherContext = context, onSignedIn = onSignedIn)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
                text = "Enter your store's web address to sign in.",
                color = colors.sub,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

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
                    placeholder = { Text("https://yourstore.com") },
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

                session.errorMessage?.let { err ->
                    SignInErrorRow(err)
                }

                Button(
                    onClick = { probeSite() },
                    enabled = !busy && siteUrlText.isNotBlank(),
                    shape = RoundedCornerShape(CommeraRadii.control),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.brand, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("continueStoreUrlButton"),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(
                        text = when {
                            session.isDiscoveringSite -> "Checking site..."
                            session.isSigningIn -> "Signing in..."
                            else -> "Continue"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }

                Text(
                    text = buildAnnotatedString {
                        append("By continuing, you agree to the ")
                        withLink(LinkAnnotation.Url("https://commera.app/terms/#mobile-app", TextLinkStyles(SpanStyle(color = colors.brand)))) {
                            append("terms of use")
                        }
                    },
                    color = colors.sub,
                    style = MaterialTheme.typography.bodySmall,
                )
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
                text = "Try demo store",
                color = colors.ink,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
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
