package com.commera.mobile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.push.createOrdersChannel
import com.commera.mobile.ui.navigation.AppTab
import com.commera.mobile.ui.navigation.CommeraRootShell
import com.commera.mobile.ui.navigation.NavOverlayRoute
import com.commera.mobile.ui.state.AppSessionController
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraTheme
import com.commera.mobile.ui.theme.CommeraThemeTokens

class MainActivity : ComponentActivity() {
    private lateinit var sessionController: AppSessionController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createOrdersChannel()
        sessionController = AppSessionController(applicationContext)
        handleOAuthIntent(intent)
        if (savedInstanceState == null) handlePushIntent(intent)
        sessionController.registerPhone()
        val shortcut = intent.getStringExtra("shortcut")

        setContent {
            CompositionLocalProvider(LocalAppSession provides sessionController) {
                CommeraTheme(appearance = sessionController.appearance) {
                    val isDark = CommeraThemeTokens.colors.isDark
                    LaunchedEffect(isDark) {
                        val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
                        enableEdgeToEdge(barStyle, barStyle)
                    }
                    val target = sessionController.pushTarget
                    key(target) {
                        when {
                            target?.orderId != null -> CommeraRootShell(
                                initialTab = AppTab.ORDERS,
                                initialOverlay = NavOverlayRoute.OrderDetail(target.orderId),
                            )
                            target != null || shortcut == "low_stock" -> CommeraRootShell(
                                initialTab = AppTab.PRODUCTS,
                                initialProductsFilter = ProductTabFilter.LOW_STOCK,
                            )
                            shortcut == "to_ship" -> CommeraRootShell(
                                initialTab = AppTab.ORDERS,
                                initialOrdersFilter = OrderTabFilter.TO_SHIP,
                            )
                            else -> CommeraRootShell(
                                initialOverlay = NavOverlayRoute.Scanner().takeIf { shortcut == "scan" && savedInstanceState == null },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        sessionController.allowSignInRetry()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntent(intent)
        handlePushIntent(intent)
    }

    private fun handlePushIntent(intent: Intent?) {
        val siteName = intent?.getStringExtra("site") ?: return
        sessionController.openPush(siteName, intent.getStringExtra("sales_order"))
    }

    private fun handleOAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "commera.mobile" && uri.host == "oauth") {
            sessionController.handleOAuthRedirect(uri)
        }
    }
}
