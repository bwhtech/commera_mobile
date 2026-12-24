package com.commera.mobile.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.ui.features.auth.StoreSignInScreen
import com.commera.mobile.ui.features.home.HomeScreen
import com.commera.mobile.ui.features.menu.MenuScreen
import com.commera.mobile.ui.features.menu.PushSettingsScreen
import com.commera.mobile.ui.features.notifications.NotificationsSheet
import com.commera.mobile.ui.features.orders.OrderDetailScreen
import com.commera.mobile.ui.features.orders.OrdersScreen
import com.commera.mobile.ui.features.orders.OrdersState
import com.commera.mobile.ui.features.orders.ShipOrderScreen
import com.commera.mobile.ui.features.products.EditProductScreen
import com.commera.mobile.ui.features.products.ProductsScreen
import com.commera.mobile.ui.features.products.ProductsState
import com.commera.mobile.ui.features.scanner.ScanInventoryScreen
import com.commera.mobile.ui.features.search.SearchStoreSheet
import com.commera.mobile.ui.features.stores.StoreSwitcherSheet
import com.commera.mobile.ui.features.webbridge.DashboardWebScreen
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.launch

@Composable
fun CommeraRootShell(
    initialTab: AppTab = AppTab.HOME,
    initialOverlay: NavOverlayRoute? = null,
    initialProductsFilter: ProductTabFilter = ProductTabFilter.ALL,
) {
    val session = LocalAppSession.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(initialTab) }
    val overlayStack = remember {
        mutableStateListOf<NavOverlayRoute>().apply {
            initialOverlay?.let { add(it) }
        }
    }
    val ordersState = remember { OrdersState() }
    val productsState = remember { ProductsState(initialProductsFilter) }

    var hasUnreadNotifications by remember { mutableStateOf(true) }
    var isShowingStoreSwitcher by remember { mutableStateOf(false) }
    var isShowingSignInSheet by remember { mutableStateOf(false) }
    var isShowingNotificationsSheet by remember { mutableStateOf(false) }
    var isShowingSearchSheet by remember { mutableStateOf(false) }
    var orderDetailRefreshToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(session.activeStore?.siteOrigin) {
        if (session.activeStore != null) {
            session.loadMetrics()
        }
    }

    if (session.activeStore == null) {
        StoreSignInScreen(isModal = false)
        return
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(session.activeStore?.isDemo) {
        if (Build.VERSION.SDK_INT >= 33 && session.activeStore?.isDemo == false) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val currentOverlay = overlayStack.lastOrNull()

    BackHandler(enabled = currentOverlay != null) {
        overlayStack.removeLastOrNull()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentOverlay != null) {
            when (currentOverlay) {
                is NavOverlayRoute.OrderDetail -> {
                    OrderDetailScreen(
                        orderId = currentOverlay.orderId,
                        refreshTrigger = orderDetailRefreshToken,
                        onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                        onShipOrder = { detail ->
                            overlayStack.add(NavOverlayRoute.ShipOrder(detail.name))
                        },
                        onOrderUpdated = {
                            ordersState.bumpReload()
                            scope.launch { session.loadMetrics() }
                        },
                    )
                }
                is NavOverlayRoute.ShipOrder -> {
                    ShipOrderScreen(
                        orderId = currentOverlay.orderId,
                        onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                        onShipped = { shipped ->
                            orderDetailRefreshToken += 1
                            ordersState.bumpReload()
                            scope.launch { session.loadMetrics() }
                            if (shipped.canShip) {
                                // Partial shipment: return to OrderDetailScreen to show To ship + Package N
                                overlayStack.removeAt(overlayStack.lastIndex)
                            } else {
                                ordersState.toastMessage = "Order ${shipped.displayNumber} shipped"
                                selectedTab = AppTab.ORDERS
                                overlayStack.clear()
                            }
                        },
                    )
                }
                is NavOverlayRoute.EditProduct -> {
                    EditProductScreen(
                        listingId = currentOverlay.listingId,
                        focusSku = currentOverlay.focusSku,
                        onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                        onCatalogMutated = {
                            scope.launch { productsState.refresh() }
                        },
                    )
                }
                is NavOverlayRoute.Scanner -> {
                    ScanInventoryScreen(
                        initialBarcode = currentOverlay.initialBarcode,
                        onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                        onEditProduct = { listingId, focusSku ->
                            overlayStack.add(NavOverlayRoute.EditProduct(listingId, focusSku))
                        },
                        onCatalogMutated = {
                            scope.launch { productsState.refresh() }
                        },
                    )
                }
                NavOverlayRoute.PushSettings -> {
                    PushSettingsScreen(onBack = { overlayStack.removeAt(overlayStack.lastIndex) })
                }
                is NavOverlayRoute.WebDashboard -> {
                    DashboardWebScreen(
                        destination = currentOverlay.destination,
                        showTopBar = true,
                        onBack = { overlayStack.removeAt(overlayStack.lastIndex) },
                        onOpenScanner = {
                            overlayStack.add(NavOverlayRoute.Scanner(null))
                        },
                    )
                }
            }
        } else {
            when (selectedTab) {
                AppTab.HOME -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HomeScreen(
                            onOpenStoreSwitcher = { isShowingStoreSwitcher = true },
                            onOpenNotifications = {
                                hasUnreadNotifications = false
                                isShowingNotificationsSheet = true
                            },
                            hasUnreadNotifications = hasUnreadNotifications,
                            onSelectOrdersFilter = { filter ->
                                ordersState.selectedTab = filter
                                selectedTab = AppTab.ORDERS
                            },
                            onSelectLowStock = {
                                productsState.selectedTab = ProductTabFilter.LOW_STOCK
                                selectedTab = AppTab.PRODUCTS
                            },
                            onSelectProductsTab = { selectedTab = AppTab.PRODUCTS },
                        )
                        FloatingBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onOpenSearch = { isShowingSearchSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                AppTab.ORDERS -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        OrdersScreen(
                            state = ordersState,
                            onSelectOrder = { orderId ->
                                overlayStack.add(NavOverlayRoute.OrderDetail(orderId))
                            },
                        )
                        FloatingBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onOpenSearch = { isShowingSearchSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                AppTab.PRODUCTS -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ProductsScreen(
                            state = productsState,
                            onOpenProduct = { listingId, focusSku ->
                                overlayStack.add(NavOverlayRoute.EditProduct(listingId, focusSku))
                            },
                            onOpenScanner = {
                                overlayStack.add(NavOverlayRoute.Scanner(null))
                            },
                        )
                        FloatingBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onOpenSearch = { isShowingSearchSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                AppTab.FLOW -> {
                    // Keep Flow below status bar and above the floating tab bar; hide tab bar while IME is open.
                    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CommeraThemeTokens.colors.surface)
                            .statusBarsPadding()
                            .imePadding(),
                    ) {
                        DashboardWebScreen(
                            destination = DashboardDestination.flow,
                            showTopBar = false,
                            onOpenScanner = { overlayStack.add(NavOverlayRoute.Scanner(null)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                        if (!isImeVisible) {
                            FloatingBottomBar(
                                selectedTab = selectedTab,
                                onSelectTab = { selectedTab = it },
                                onOpenSearch = { isShowingSearchSheet = true },
                                withGradientBackdrop = false,
                            )
                        }
                    }
                }
                AppTab.MENU -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MenuScreen(
                            onOpenStoreSwitcher = { isShowingStoreSwitcher = true },
                            onOpenSignIn = { isShowingSignInSheet = true },
                            onOpenNotifications = {
                                hasUnreadNotifications = false
                                isShowingNotificationsSheet = true
                            },
                            onOpenPushSettings = { overlayStack.add(NavOverlayRoute.PushSettings) },
                            onOpenScanner = {
                                selectedTab = AppTab.PRODUCTS
                                overlayStack.add(NavOverlayRoute.Scanner(null))
                            },
                            onOpenLowStock = {
                                productsState.selectedTab = ProductTabFilter.LOW_STOCK
                                selectedTab = AppTab.PRODUCTS
                            },
                            onOpenDestination = { dest ->
                                if (dest == DashboardDestination.flow) {
                                    selectedTab = AppTab.FLOW
                                } else {
                                    overlayStack.add(NavOverlayRoute.WebDashboard(dest))
                                }
                            },
                        )
                        FloatingBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onOpenSearch = { isShowingSearchSheet = true },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }

    if (isShowingStoreSwitcher) {
        StoreSwitcherSheet(
            onDismiss = { isShowingStoreSwitcher = false },
            onConnectFrappeStore = { isShowingSignInSheet = true },
        )
    }

    if (isShowingSignInSheet) {
        StoreSignInSheet(
            onDismiss = { isShowingSignInSheet = false },
        )
    }

    if (isShowingNotificationsSheet) {
        NotificationsSheet(
            onDismiss = { isShowingNotificationsSheet = false },
            onSelectOrder = { orderId ->
                selectedTab = AppTab.ORDERS
                overlayStack.add(NavOverlayRoute.OrderDetail(orderId))
            },
            onSelectLowStock = {
                productsState.selectedTab = ProductTabFilter.LOW_STOCK
                selectedTab = AppTab.PRODUCTS
            },
            onOpenPushSettings = {
                overlayStack.add(NavOverlayRoute.PushSettings)
            },
        )
    }

    if (isShowingSearchSheet) {
        SearchStoreSheet(
            onDismiss = { isShowingSearchSheet = false },
            onSelectOrder = { orderId ->
                selectedTab = AppTab.ORDERS
                overlayStack.add(NavOverlayRoute.OrderDetail(orderId))
            },
            onSelectProduct = { listingId ->
                selectedTab = AppTab.PRODUCTS
                overlayStack.add(NavOverlayRoute.EditProduct(listingId, null))
            },
            onOpenDestination = { dest ->
                if (dest == DashboardDestination.flow) {
                    selectedTab = AppTab.FLOW
                } else {
                    overlayStack.add(NavOverlayRoute.WebDashboard(dest))
                }
            },
        )
    }
}

@Composable
private fun StoreSignInSheet(onDismiss: () -> Unit) {
    val session = LocalAppSession.current
    StoreSignInScreen(
        isModal = true,
        onDismiss = {
            session.errorMessage = null
            onDismiss()
        },
        onSignedIn = onDismiss,
    )
}
