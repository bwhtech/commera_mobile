package com.commera.mobile.ui

import android.net.Uri
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.commera.mobile.core.auth.FrappeSiteDiscoveryClient
import com.commera.mobile.core.catalog.DemoCatalogRepository
import com.commera.mobile.core.orders.DemoOrdersRepository
import com.commera.mobile.core.orders.OrderListPage
import com.commera.mobile.ui.features.auth.StoreSignInScreen
import com.commera.mobile.ui.features.orders.OrdersScreen
import com.commera.mobile.ui.features.orders.OrdersState
import com.commera.mobile.ui.features.scanner.ScanInventoryScreen
import com.commera.mobile.ui.navigation.AppTab
import com.commera.mobile.ui.navigation.CommeraRootShell
import com.commera.mobile.ui.navigation.NavOverlayRoute
import com.commera.mobile.ui.state.AppSessionController
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.AppAppearance
import com.commera.mobile.ui.theme.CommeraTheme
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class MerchantWorkflowsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun storeSignIn_opensStoreLoginAndEntersDemoStore() {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"message":{"client_id":"cid-bench","store_name":"Commera Bench"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val session = AppSessionController(
            context = null,
            discoveryClient = FrappeSiteDiscoveryClient(client = fakeClient),
        )

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell()
                }
            }
        }

        composeRule.onNodeWithTag("storeUrlField").performTextInput("https://bench.example.com")
        composeRule.onNodeWithTag("continueStoreUrlButton").performClick()

        composeRule.waitUntil(5_000) { session.isSigningIn }
        composeRule.onNodeWithText("Signing in...").assertIsDisplayed()

        composeRule.runOnIdle { session.allowSignInRetry() }
        composeRule.onNodeWithText("Continue").assertIsEnabled()
        composeRule.runOnIdle { session.handleOAuthRedirect(Uri.parse("commera.mobile://oauth?code=c&state=other")) }
        composeRule.waitUntil(5_000) { session.errorMessage == "Sign-in response did not match this request." }

        composeRule.onNodeWithTag("tryDemoStoreButton").performClick()

        composeRule.waitUntil(5_000) {
            session.activeStore?.isDemo == true &&
                composeRule.onAllNodesWithText("Forma Home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Needs attention").assertIsDisplayed()
    }

    @Test
    fun storeSignIn_storeWithoutAppClientShowsUpdateMessage() {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"message":{"store_name":"Old Store"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val session = AppSessionController(
            context = null,
            discoveryClient = FrappeSiteDiscoveryClient(client = fakeClient),
        )

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    StoreSignInScreen()
                }
            }
        }

        composeRule.onNodeWithTag("storeUrlField").performTextInput("https://old.example.com")
        composeRule.onNodeWithTag("continueStoreUrlButton").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("ask your store admin", substring = true, ignoreCase = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("storeUrlField").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(false, session.isSigningIn) }
    }

    @Test
    fun home_failedRefreshSaysSoAndKeepsNumbers() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) { CommeraRootShell() }
            }
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.runOnUiThread {
            session.metricsErrorMessage = "Could not reach the store"
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText("Could not reach the store").assertIsDisplayed()
        composeRule.onNodeWithText("$48,260.00").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(3_000)
        composeRule.onNodeWithText("Could not reach the store").assertDoesNotExist()
    }

    @Test
    fun backFromOrdersToShip_returnsHome() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }
        lateinit var backDispatcher: OnBackPressedDispatcher
        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) { CommeraRootShell() }
            }
        }

        composeRule.onNodeWithText("6 orders to ship").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Search orders").assertIsDisplayed()
        composeRule.runOnIdle { backDispatcher.onBackPressed() }
        composeRule.onNodeWithContentDescription("Search store").assertIsDisplayed()
    }

    @Test
    fun home_switchesMetricsAndKeepsRevenueReadable() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }
        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) { CommeraRootShell() }
            }
        }

        composeRule.onNodeWithText("5 items low on stock").assertExists()
        composeRule.onNodeWithText("+18.4%").assertIsDisplayed()
        composeRule.onNodeWithText("312").performClick()
        composeRule.onNodeWithContentDescription("Orders trend chart").assertIsDisplayed()
        composeRule.onNodeWithText("$48,260").performClick()
        composeRule.onNodeWithContentDescription("Revenue trend chart").assertIsDisplayed()
        composeRule.onNodeWithText("$48,260.00").assertIsDisplayed()

        composeRule.onNodeWithText("Round Vase").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Products, colors, sizes").assertTextContains("Round Vase")
        composeRule.onAllNodesWithText("Studio Chair").assertCountEquals(0)
    }

    @Test
    fun bottomTabs_andMenuAppearanceAndStoreSwitcherWork() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }

        composeRule.setContent {
            CommeraTheme(appearance = session.appearance) {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell()
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Needs attention").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText("Orders")).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Olivia Bennett", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText("Products")).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Studio Chair").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText("Menu")).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Appearance").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithTag("appearance_dark").performClick()
        composeRule.runOnIdle {
            assertEquals(AppAppearance.DARK, session.appearance)
        }
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.onNodeWithTag("appearance_light").performClick()
        composeRule.runOnIdle {
            assertEquals(AppAppearance.LIGHT, session.appearance)
        }

        composeRule.onNodeWithText("Forma Home").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Connect Commera store").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun systemBack_returnsFromShipOrderToOrderToHome() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }
        lateinit var backDispatcher: OnBackPressedDispatcher

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialOverlay = NavOverlayRoute.OrderDetail("1048"))
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Ship order").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Ship order").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Mark as shipped").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.runOnIdle { backDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Items (4)").assertIsDisplayed()

        composeRule.runOnIdle { backDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Needs attention").assertIsDisplayed()
        composeRule.runOnIdle { assertFalse(backDispatcher.hasEnabledCallbacks()) }
    }

    @Test
    fun menuAndNotifications_showNoPayoutOrTestPage() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.MENU)
                }
            }
        }

        composeRule.onNodeWithText("Privacy policy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Next payout").assertDoesNotExist()
        composeRule.onNodeWithText("WebView Bridge Playground").assertDoesNotExist()
        composeRule.onNodeWithText("Flow").assertDoesNotExist()
        composeRule.onNodeWithText("Report content or user").performScrollTo().assertIsDisplayed()
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        composeRule.onNode(tab and hasText("Home")).performClick()
        composeRule.onNode(tab and hasText("Menu")).performClick().assertIsSelected()
        composeRule.onNodeWithText("Report content or user").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Menu").assertDoesNotExist()

        composeRule.onNode(tab and hasText("Home")).performClick()
        composeRule.onNodeWithContentDescription("Notifications").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("New order", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Payout scheduled").assertDoesNotExist()
    }

    private fun showShell(tab: AppTab) {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }
        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) { CommeraRootShell(initialTab = tab) }
            }
        }
    }

    private fun holdAndChoose(row: String, action: String) {
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText(row).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onAllNodesWithText(row).onFirst().performTouchInput { longClick() }
        composeRule.onNodeWithText(action).performClick()
    }

    @Test
    fun holdingAnOrder_opensShipping() {
        showShell(AppTab.ORDERS)
        holdAndChoose("Olivia Bennett", "Ship order")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Mark as shipped").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun holdingAnUnpaidOrder_asksForThePayment() {
        showShell(AppTab.ORDERS)
        holdAndChoose("James Wilson", "Mark as paid")
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Mark as paid?").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun holdingAProduct_restocksTheChosenSize() {
        showShell(AppTab.PRODUCTS)
        holdAndChoose("Round Vase", "Add stock · Large")
        composeRule.onNodeWithText("Restock").assertIsDisplayed()
        composeRule.onNodeWithText("Ivory · Large").assertIsDisplayed()
    }

    @Test
    fun demoStore_dashboardPagesAskToConnectAStore() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.FLOW)
                }
            }
        }

        composeRule.onNodeWithText("Not in the demo store").assertIsDisplayed()
    }

    @Test
    fun orders_onlyOffersToClearActiveFilters() {
        val session = AppSessionController(context = null)
        val state = OrdersState().apply { setPreviewPageForTesting(OrderListPage()) }
        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    OrdersScreen(state, onOpen = {})
                }
            }
        }

        composeRule.onNodeWithText("No orders yet").assertIsDisplayed()
        composeRule.onNodeWithText("Clear filters").assertDoesNotExist()
        composeRule.onNodeWithText("To ship").performClick().assertIsSelected()
        composeRule.onNodeWithText("No matching orders").assertIsDisplayed()
        composeRule.onNodeWithText("Clear filters").performClick()
        composeRule.onNodeWithText("All").assertIsSelected()
        composeRule.onNodeWithText("No orders yet").assertIsDisplayed()
    }

    @Test
    fun orders_filtersAndPartialMultiPackageShipment() {
        val ordersRepo = DemoOrdersRepository()
        val session = AppSessionController(
            context = null,
            ordersRepositoryFactory = { ordersRepo },
        )
        runBlocking { session.signInDemoStore() }

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.ORDERS)
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Olivia Bennett", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onAllNodesWithText("To ship").onFirst().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Amelia Chen", substring = true).fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Olivia Bennett", substring = true).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("#1048").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("orderDetailPrimaryButton").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Ship #1048").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(isToggleable() and hasText("Studio Chair")).assertIsOn().performClick().assertIsOff()
        composeRule.onNodeWithText("Package 1 (3)").assertExists()
        composeRule.onNode(isToggleable() and hasText("Studio Chair")).performClick().assertIsOn()
        // Decrement Everyday Mug (qty 2 -> 1) so 1 unit remains unfulfilled for a later shipment.
        composeRule.onNodeWithTag("decShipQty_8901003130").performClick()
        composeRule.onNodeWithText("1 item will ship later.").assertIsDisplayed()
        composeRule.onNodeWithTag("trackingNumberField").performScrollTo().performTextInput("1Z999AA101")
        composeRule.onNodeWithTag("markAsShippedButton").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Package 1", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("To ship (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Package 1", substring = true).assertIsDisplayed()
    }

    @Test
    fun search_keepsTheFilterAndRestocksLowStock() {
        val session = AppSessionController(context = null)
        runBlocking { session.signInDemoStore() }
        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.ORDERS)
                }
            }
        }

        composeRule.onNode(hasText("Shipped") and isSelectable()).performClick()
        composeRule.onNodeWithContentDescription("Search orders").performClick()
        composeRule.onNode(hasText("Shipped") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasSetTextAction()).performTextInput("Olivia")
        composeRule.waitUntil(5_000) { composeRule.onNodeWithText("No results for \"Olivia\" in Shipped").isDisplayed() }
        composeRule.onNodeWithText("Search all orders").performClick()
        composeRule.waitUntil(5_000) { composeRule.onNodeWithText("Olivia Bennett").isDisplayed() }
        composeRule.onNodeWithTag("navBackButton").performClick()

        composeRule.onNode(hasText("Products") and isSelectable()).performClick()
        composeRule.onNodeWithText("Low stock").performClick()
        composeRule.onNodeWithContentDescription("Search products").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("Round Vase")
        composeRule.onNodeWithText("Dome Pendant").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Restock").performClick()
        composeRule.onNodeWithText("Add stock").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("5 left").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun products_switchesLayoutAndUpdatesPriceInEditor() {
        val catalogRepo = DemoCatalogRepository()
        val session = AppSessionController(
            context = null,
            catalogRepositoryFactory = { catalogRepo },
        )
        runBlocking { session.signInDemoStore() }

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    CommeraRootShell(initialTab = AppTab.PRODUCTS)
                }
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Dome Pendant").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithContentDescription("Search products").performClick()
        val search = composeRule.onNode(hasSetTextAction())
        search.assertIsFocused()
        search.performTextInput("no-such-product")
        search.assertIsFocused()
        composeRule.onNodeWithText("No results for \"no-such-product\"").assertIsDisplayed()
        search.performTextReplacement("Dome")
        search.assertIsFocused()
        search.performImeAction()
        composeRule.onNodeWithText("Studio Chair").assertDoesNotExist()
        composeRule.onAllNodesWithText("Dome Pendant").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Dome Pendant").onFirst().performClick()
        composeRule.onNodeWithTag("navBackButton").performClick()
        search.assertTextContains("Dome")
        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.onNodeWithText("Studio Chair").assertIsDisplayed()
        composeRule.onNodeWithTag("navBackButton").performClick()

        composeRule.onNodeWithTag("toggleProductLayoutButton").performClick()
        composeRule.onNodeWithText("Low stock").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Tap + to restock").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("All").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Dome Pendant").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("Dome Pendant").onFirst().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Edit product").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(isToggleable() and hasText("Published")).performScrollTo().assertIsOn().performClick().assertIsOff().performClick().assertIsOn()
        composeRule.onNodeWithTag("editPriceField").performTextReplacement("142")
        composeRule.onNodeWithText("White").performClick()
        composeRule.onNodeWithText("Discard changes?").assertIsDisplayed()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithTag("editPriceField").assertTextContains("142")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("9").performTextReplacement("4")
        composeRule.onNodeWithTag("saveProductChangesButton").performClick()
        composeRule.onNodeWithText("Use Stock count", substring = true).assertExists()
        assertEquals(145.0, runBlocking { catalogRepo.fetchListings().first { it.title == "Dome Pendant" } }.price, 0.01)
        composeRule.onNodeWithText("4").performTextReplacement("9")
        composeRule.onNodeWithTag("addToAllButton").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Add stock to all").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Add stock").performClick()

        composeRule.waitUntil(5_000) {
            val saved = runBlocking { catalogRepo.fetchListings().first { it.title == "Dome Pendant" } }
            saved.sizes.first().stock == 14
        }
        composeRule.onNodeWithTag("saveProductChangesButton").assertIsEnabled().performClick()

        composeRule.waitUntil(5_000) {
            val saved = runBlocking { catalogRepo.fetchListings().first { it.title == "Dome Pendant" } }
            kotlin.math.abs(saved.price - 142.0) < 0.01
        }
    }

    @Test
    fun scanner_manualEntrySupportsSetExactAndAddModes() {
        val catalogRepo = DemoCatalogRepository()
        val session = AppSessionController(
            context = null,
            catalogRepositoryFactory = { catalogRepo },
        )
        runBlocking { session.signInDemoStore() }

        composeRule.setContent {
            CommeraTheme {
                CompositionLocalProvider(LocalAppSession provides session) {
                    ScanInventoryScreen(
                        initialBarcode = null,
                        onBack = {},
                        onEditProduct = { _, _ -> },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("manualBarcodeField").performScrollTo().performTextInput("8901003110")
        composeRule.onNodeWithTag("findVariantButton").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Studio Chair").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Black · 12 in stock").assertIsDisplayed()

        composeRule.onNodeWithText("12 now, 13 after adding").assertIsDisplayed()
        composeRule.onNodeWithText("Set exact").performClick()
        composeRule.onNodeWithContentDescription("Increase Stock on hand").performClick()
        composeRule.onNodeWithContentDescription("Increase Stock on hand").performClick()
        composeRule.onNodeWithText("12 now, 14 after update").assertIsDisplayed()
        composeRule.onNodeWithTag("scannerSubmitButton").assertIsEnabled().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Black · 14 in stock").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("14 now, 15 after adding").assertIsDisplayed()
        composeRule.onNodeWithTag("scannerSubmitButton").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Black · 15 in stock").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
