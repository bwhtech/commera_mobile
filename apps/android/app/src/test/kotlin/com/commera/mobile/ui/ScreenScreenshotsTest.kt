package com.commera.mobile.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.commera.mobile.core.orders.DemoOrdersRepository
import com.commera.mobile.core.orders.OrderShipmentPick
import com.commera.mobile.ui.features.scanner.ScanInventoryScreen
import com.commera.mobile.ui.navigation.AppTab
import com.commera.mobile.ui.navigation.CommeraRootShell
import com.commera.mobile.ui.navigation.NavOverlayRoute
import com.commera.mobile.ui.state.AppSessionController
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.AppAppearance
import com.commera.mobile.ui.theme.CommeraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreenScreenshotsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun outputFile(name: String): String {
        val dir = File(System.getProperty("roborazzi.output.dir") ?: "build/outputs/roborazzi")
        dir.mkdirs()
        return File(dir, name).absolutePath
    }

    private fun demoSession(
        appearance: AppAppearance = AppAppearance.LIGHT,
        ordersRepository: DemoOrdersRepository = DemoOrdersRepository(),
    ): AppSessionController {
        val session = AppSessionController(
            context = null,
            ordersRepositoryFactory = { ordersRepository },
        )
        session.updateAppearance(appearance)
        runBlocking { session.signInDemoStore() }
        return session
    }

    @After
    fun everyControlIsDescribedToScreenReaders() {
        val undescribed = composeRule.onAllNodes(hasClickAction() and !hasSetTextAction()).fetchSemanticsNodes()
            .map { it.config }
            .filterNot { SemanticsProperties.LinkTestMarker in it }
            .filter { config ->
                val label = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    config.getOrNull(SemanticsProperties.Text).orEmpty()
                label.isEmpty() || (config.getOrNull(SemanticsProperties.Role) == null && label != listOf("Close sheet"))
            }
        assertEquals(emptyList<SemanticsConfiguration>(), undescribed)
        assertTrue(composeRule.onAllNodes(isHeading()).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun captureSignInLight() {
        val session = AppSessionController(context = null)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell()
                }
            }
        }
        composeRule.onNodeWithTag("tryDemoStoreButton").assertExists()
        composeRule.onRoot().captureRoboImage(filePath = outputFile("signin_light.png"))
    }

    @Test
    fun captureSignInDark() {
        val session = AppSessionController(context = null)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.DARK) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell()
                }
            }
        }
        composeRule.onNodeWithTag("tryDemoStoreButton").assertExists()
        composeRule.onRoot().captureRoboImage(filePath = outputFile("signin_dark.png"))
    }

    @Test
    fun captureHomeLight() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.HOME)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Needs attention").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("home_light.png"))
    }

    @Test
    fun captureHomeDark() {
        val session = demoSession(AppAppearance.DARK)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.DARK) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.HOME)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Needs attention").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("home_dark.png"))
    }

    @Test
    fun captureNotificationsSheet() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.HOME)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Needs attention").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("homeNotificationsButton").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Notifications").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("New order", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodes(isRoot()).onLast().captureRoboImage(filePath = outputFile("notifications_sheet.png"))
    }

    @Test
    fun captureOrdersList() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.ORDERS)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Olivia Bennett", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("orders_list.png"))
    }

    @Test
    fun captureOrderDetailGrouped() {
        val ordersRepo = DemoOrdersRepository()
        runBlocking<Unit> {
            ordersRepo.shipOrder(
                id = "1048",
                carrier = "UPS",
                trackingNumber = "1Z999AA10199",
                items = listOf(OrderShipmentPick("1048-8901003130", 1)),
            )
        }
        val session = demoSession(AppAppearance.LIGHT, ordersRepo)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(
                        initialTab = AppTab.ORDERS,
                        initialOverlay = NavOverlayRoute.OrderDetail("1048"),
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Package 1", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("order_detail_grouped.png"))
    }

    @Test
    fun captureShipOrderMulti() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(
                        initialTab = AppTab.ORDERS,
                        initialOverlay = NavOverlayRoute.ShipOrder("1048"),
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Mark as shipped").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("decShipQty_8901003130").performClick()
        composeRule.onRoot().captureRoboImage(filePath = outputFile("ship_order_multi.png"))
    }

    @Test
    fun captureProductsGridListAndLowStock() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.PRODUCTS)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Studio Chair").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("products_grid.png"))

        composeRule.onNodeWithTag("toggleProductLayoutButton").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = outputFile("products_list.png"))

        composeRule.onNodeWithText("Low stock").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Tap + to restock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("products_low_stock.png"))
    }

    @Test
    fun captureEditProduct() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(
                        initialTab = AppTab.PRODUCTS,
                        initialOverlay = NavOverlayRoute.EditProduct("SAV-DOME-PENDANT-BRASS", "8901003121"),
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Edit product").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Dome Pendant").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("edit_product.png"))
    }

    @Test
    fun captureScanInventoryEntryAndMatched() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    ScanInventoryScreen(
                        initialBarcode = null,
                        onBack = {},
                        onEditProduct = { _, _ -> },
                    )
                }
            }
        }
        composeRule.onNodeWithTag("manualBarcodeField").assertExists()
        composeRule.onRoot().captureRoboImage(filePath = outputFile("scan_inventory_entry.png"))
    }

    @Test
    fun captureScanInventoryMatched() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    ScanInventoryScreen(
                        initialBarcode = "8901003110",
                        onBack = {},
                        onEditProduct = { _, _ -> },
                    )
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Studio Chair").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("scan_inventory_matched.png"))
    }

    @Test
    fun captureMenuLight() {
        val session = demoSession(AppAppearance.LIGHT)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.LIGHT) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.MENU)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Appearance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("menu_light.png"))
    }

    @Test
    fun captureMenuDark() {
        val session = demoSession(AppAppearance.DARK)
        composeRule.setContent {
            CommeraTheme(appearance = AppAppearance.DARK) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.MENU)
                }
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Appearance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onRoot().captureRoboImage(filePath = outputFile("menu_dark.png"))
    }
}
