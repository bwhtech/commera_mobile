package com.commera.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.commera.mobile.push.createOrdersChannel
import com.commera.mobile.ui.navigation.CommeraRootShell
import com.commera.mobile.ui.state.AppSessionController
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraTheme

class MainActivity : ComponentActivity() {
    private lateinit var sessionController: AppSessionController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createOrdersChannel()
        sessionController = AppSessionController(applicationContext)
        handleOAuthIntent(intent)

        setContent {
            CompositionLocalProvider(LocalAppSession provides sessionController) {
                CommeraTheme(appearance = sessionController.appearance) {
                    CommeraRootShell()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "commera.mobile" && uri.host == "oauth") {
            sessionController.handleOAuthRedirect(uri)
        }
    }
}
