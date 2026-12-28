package com.commera.mobile.ui.navigation

import android.Manifest
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

private val StrongEaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

@Composable
fun CommeraRootShell(
    initialTab: AppTab = AppTab.HOME,
    initialOverlay: NavOverlayRoute? = null,
    initialProductsFilter: ProductTabFilter = ProductTabFilter.ALL,
) {
    val session = LocalAppSession.current
    val scope = rememberCoroutineScope()

    val tabState = rememberSaveableStateHolder()
    val scrollToTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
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

    fun push(route: NavOverlayRoute) {
        if (overlayStack.lastOrNull() != route) overlayStack.add(route)
    }

    fun openProducts(filter: ProductTabFilter, query: String = "") {
        productsState.searchText = query
        productsState.selectedTab = filter
        selectedTab = AppTab.PRODUCTS
    }

    val currentOverlay = overlayStack.lastOrNull()
    var lastDepth by remember { mutableIntStateOf(overlayStack.size) }
    LaunchedEffect(overlayStack.size) { lastDepth = overlayStack.size }

    BackHandler(enabled = currentOverlay != null) {
        overlayStack.removeLastOrNull()
    }

    Box(modifier = Modifier.fillMaxSize().background(CommeraThemeTokens.colors.surface)) {
        AnimatedContent(
            targetState = currentOverlay,
            transitionSpec = {
                val direction = if (overlayStack.size >= lastDepth) 1 else -1
                (slideInHorizontally(tween(250, easing = StrongEaseOut)) { direction * it / 4 } + fadeIn(tween(150)))
                    .togetherWith(slideOutHorizontally(tween(250, easing = StrongEaseOut)) { -direction * it / 4 } + fadeOut(tween(150)))
            },
            label = "overlay",
        ) { overlay ->
            if (overlay != null) {
                when (overlay) {
                    is NavOverlayRoute.OrderDetail -> {
                        OrderDetailScreen(
                            orderId = overlay.orderId,
                            refreshTrigger = orderDetailRefreshToken,
                            onBack = { overlayStack.remove(overlay) },
                            onShipOrder = { detail ->
                                push(NavOverlayRoute.ShipOrder(detail.name))
                            },
                            onOrderUpdated = {
                                ordersState.bumpReload()
                                scope.launch { session.loadMetrics() }
                            },
                        )
                    }
                    is NavOverlayRoute.ShipOrder -> {
                        ShipOrderScreen(
                            orderId = overlay.orderId,
                            onBack = { overlayStack.remove(overlay) },
                            onShipped = { shipped ->
                                orderDetailRefreshToken += 1
                                ordersState.bumpReload()
                                scope.launch { session.loadMetrics() }
                                if (shipped.canShip) {
                                    // Partial shipment: return to OrderDetailScreen to show To ship + Package N
                                    overlayStack.remove(overlay)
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
                            listingId = overlay.listingId,
                            focusSku = overlay.focusSku,
                            onBack = { overlayStack.remove(overlay) },
                            onCatalogMutated = {
                                scope.launch { productsState.refresh() }
                            },
                        )
                    }
                    is NavOverlayRoute.Scanner -> {
                        ScanInventoryScreen(
                            initialBarcode = overlay.initialBarcode,
                            onBack = { overlayStack.remove(overlay) },
                            onEditProduct = { listingId, focusSku ->
                                push(NavOverlayRoute.EditProduct(listingId, focusSku))
                            },
                            onCatalogMutated = {
                                scope.launch { productsState.refresh() }
                            },
                        )
                    }
                    NavOverlayRoute.PushSettings -> {
                        PushSettingsScreen(onBack = { overlayStack.remove(overlay) })
                    }
                    is NavOverlayRoute.WebDashboard -> {
                        DashboardWebScreen(
                            destination = overlay.destination,
                            showTopBar = true,
                            onBack = { overlayStack.remove(overlay) },
                            onOpenScanner = {
                                push(NavOverlayRoute.Scanner(null))
                            },
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().background(CommeraThemeTokens.colors.surface)) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        tabState.SaveableStateProvider("${session.activeStore?.siteOrigin}:$selectedTab") {
                            when (selectedTab) {
                                AppTab.HOME -> {
                                    HomeScreen(
                                        scrollToTop = scrollToTop,
                                        onOpenStoreSwitcher = { isShowingStoreSwitcher = true },
                                        onOpenNotifications = {
                                            hasUnreadNotifications = false
                                            isShowingNotificationsSheet = true
                                        },
                                        hasUnreadNotifications = hasUnreadNotifications,
                                        onSelectOrdersFilter = { filter ->
                                            ordersState.clearSearchAndFilters()
                                            ordersState.selectedTab = filter
                                            selectedTab = AppTab.ORDERS
                                        },
                                        onSelectLowStock = { openProducts(ProductTabFilter.LOW_STOCK) },
                                        onSelectProductsTab = { openProducts(ProductTabFilter.ALL) },
                                        onSelectTopProduct = { title -> openProducts(ProductTabFilter.ALL, title) },
                                    )
                                }
                                AppTab.ORDERS -> {
                                    OrdersScreen(
                                        scrollToTop = scrollToTop,
                                        state = ordersState,
                                        onSelectOrder = { orderId ->
                                            push(NavOverlayRoute.OrderDetail(orderId))
                                        },
                                    )
                                }
                                AppTab.PRODUCTS -> {
                                    ProductsScreen(
                                        scrollToTop = scrollToTop,
                                        state = productsState,
                                        onOpenProduct = { listingId, focusSku ->
                                            push(NavOverlayRoute.EditProduct(listingId, focusSku))
                                        },
                                        onOpenScanner = {
                                            push(NavOverlayRoute.Scanner(null))
                                        },
                                    )
                                }
                                AppTab.FLOW -> {
                                    DashboardWebScreen(
                                        destination = DashboardDestination.flow,
                                        showTopBar = false,
                                        onOpenScanner = { push(NavOverlayRoute.Scanner(null)) },
                                        modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding(),
                                    )
                                }
                                AppTab.MENU -> {
                                    MenuScreen(
                                        scrollToTop = scrollToTop,
                                        onOpenStoreSwitcher = { isShowingStoreSwitcher = true },
                                        onOpenSignIn = { isShowingSignInSheet = true },
                                        onOpenNotifications = {
                                            hasUnreadNotifications = false
                                            isShowingNotificationsSheet = true
                                        },
                                        onOpenPushSettings = { push(NavOverlayRoute.PushSettings) },
                                        onOpenScanner = {
                                            selectedTab = AppTab.PRODUCTS
                                            push(NavOverlayRoute.Scanner(null))
                                        },
                                        onOpenDestination = { dest ->
                                            if (dest == DashboardDestination.flow) {
                                                selectedTab = AppTab.FLOW
                                            } else {
                                                push(NavOverlayRoute.WebDashboard(dest))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
                        FloatingBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { if (it == selectedTab) scrollToTop.tryEmit(Unit) else selectedTab = it },
                            onOpenSearch = { isShowingSearchSheet = true },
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
                push(NavOverlayRoute.OrderDetail(orderId))
            },
            onSelectLowStock = { openProducts(ProductTabFilter.LOW_STOCK) },
            onOpenPushSettings = {
                push(NavOverlayRoute.PushSettings)
            },
        )
    }

    if (isShowingSearchSheet) {
        SearchStoreSheet(
            onDismiss = { isShowingSearchSheet = false },
            onSelectOrder = { orderId ->
                selectedTab = AppTab.ORDERS
                push(NavOverlayRoute.OrderDetail(orderId))
            },
            onSelectProduct = { listingId ->
                selectedTab = AppTab.PRODUCTS
                push(NavOverlayRoute.EditProduct(listingId, null))
            },
            onOpenDestination = { dest ->
                if (dest == DashboardDestination.flow) {
                    selectedTab = AppTab.FLOW
                } else {
                    push(NavOverlayRoute.WebDashboard(dest))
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
