package com.commera.mobile.ui.navigation

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.commera.mobile.core.catalog.ProductTabFilter
import com.commera.mobile.core.orders.OrderTabFilter
import com.commera.mobile.ui.components.BottomFade
import com.commera.mobile.ui.components.HidingBars
import com.commera.mobile.ui.components.LocalBottomBarPadding
import com.commera.mobile.ui.components.LocalHidingBars
import com.commera.mobile.ui.components.OnReconnect
import com.commera.mobile.ui.components.SavedDataBanner
import com.commera.mobile.ui.components.StrongEaseOut
import com.commera.mobile.ui.components.ToastMessage
import com.commera.mobile.ui.features.auth.StoreSignInScreen
import com.commera.mobile.ui.features.home.HomeScreen
import com.commera.mobile.ui.features.menu.MenuScreen
import com.commera.mobile.ui.features.notifications.NotificationsSheet
import com.commera.mobile.ui.features.orders.OrderDetailScreen
import com.commera.mobile.ui.features.orders.OrdersScreen
import com.commera.mobile.ui.features.orders.OrdersState
import com.commera.mobile.ui.features.orders.ShipOrderScreen
import com.commera.mobile.ui.features.products.EditProductScreen
import com.commera.mobile.ui.features.products.ProductsScreen
import com.commera.mobile.ui.features.products.ProductsState
import com.commera.mobile.ui.features.scanner.ScanInventoryScreen
import com.commera.mobile.ui.features.search.SearchScope
import com.commera.mobile.ui.features.search.SearchScreen
import com.commera.mobile.ui.features.search.SearchState
import com.commera.mobile.ui.features.stores.StoreSwitcherSheet
import com.commera.mobile.ui.features.webbridge.DashboardWebScreen
import com.commera.mobile.ui.state.LocalAppSession
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

private val PageSlideEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private const val BACK_SWIPE_REACH = 0.2f

private data class OverlayPage(val route: NavOverlayRoute?, val depth: Int)

@Composable
fun CommeraRootShell(
    initialTab: AppTab = AppTab.HOME,
    initialOverlay: NavOverlayRoute? = null,
    initialProductsFilter: ProductTabFilter = ProductTabFilter.ALL,
    initialOrdersFilter: OrderTabFilter = OrderTabFilter.ALL,
) {
    val session = LocalAppSession.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val tabState = rememberSaveableStateHolder()
    val bars = remember { HidingBars() }
    val scrollToTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    val overlayStack = remember {
        mutableStateListOf<NavOverlayRoute>().apply {
            initialOverlay?.let { add(it) }
        }
    }
    val ordersState = remember { OrdersState().also { it.selectedTab = initialOrdersFilter } }
    val productsState = remember { ProductsState(context.getSharedPreferences("commera_ui_prefs", Context.MODE_PRIVATE), initialProductsFilter) }

    val isStoreUnreachable by session.isStoreUnreachable.collectAsState()
    var isShowingStoreSwitcher by remember { mutableStateOf(false) }
    var isShowingSignInSheet by remember { mutableStateOf(false) }
    var isShowingNotificationsSheet by remember { mutableStateOf(false) }
    var orderDetailRefreshToken by remember { mutableIntStateOf(0) }

    OnReconnect(session::didReconnect)
    LaunchedEffect(session.activeStore?.siteOrigin, session.reconnects) {
        if (session.activeStore != null) {
            launch {
                session.loadMetrics()
                val origin = session.activeStore?.siteOrigin
                if (origin != null && ordersState.page == null) {
                    ordersState.load(session.makeOrdersRepository(), origin, session.savedOrdersRepository())
                }
            }
            session.hasUnreadNotifications = false
            runCatching { session.fetchNotifications() }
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

    fun openSearch(state: SearchState) {
        if (overlayStack.isEmpty()) push(NavOverlayRoute.Search(state))
    }

    fun openProducts(filter: ProductTabFilter) {
        productsState.selectedTab = filter
        selectedTab = AppTab.PRODUCTS
    }

    val currentOverlay = overlayStack.lastOrNull()
    val currentPage = OverlayPage(currentOverlay, overlayStack.size)
    val pageState = remember { SeekableTransitionState(currentPage) }
    LaunchedEffect(currentPage) { pageState.animateTo(currentPage) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(currentOverlay) { focusManager.clearFocus() }

    BackHandler(enabled = currentOverlay == null && selectedTab != AppTab.HOME) { selectedTab = AppTab.HOME }

    PredictiveBackHandler(enabled = currentOverlay != null) { progress ->
        val previousPage = OverlayPage(overlayStack.getOrNull(overlayStack.size - 2), overlayStack.size - 1)
        try {
            progress.collect { pageState.seekTo(it.progress * BACK_SWIPE_REACH, previousPage) }
            overlayStack.removeLastOrNull()
        } catch (error: CancellationException) {
            scope.launch { pageState.animateTo(currentPage) }
            throw error
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(CommeraThemeTokens.colors.paper)) {
        rememberTransition(pageState, label = "overlay").AnimatedContent(
            transitionSpec = {
                val isOpening = targetState.depth >= initialState.depth
                val slide = tween<IntOffset>(300, easing = PageSlideEasing)
                ContentTransform(
                    targetContentEnter = if (isOpening) slideInHorizontally(slide) { it } else EnterTransition.None,
                    initialContentExit = if (isOpening) ExitTransition.KeepUntilTransitionsFinished else slideOutHorizontally(slide) { it },
                    targetContentZIndex = targetState.depth.toFloat(),
                    sizeTransform = null,
                )
            },
        ) { (overlay) ->
            if (overlay != null) {
                when (overlay) {
                    is NavOverlayRoute.OrderDetail -> {
                        OrderDetailScreen(
                            orderId = overlay.orderId,
                            isRecordingPayment = overlay.isRecordingPayment,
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
                                    ordersState.toast = ToastMessage("Order ${shipped.displayNumber} ${shipped.wording.shipped.lowercase()}", isSuccess = true)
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
                    is NavOverlayRoute.Search -> {
                        SearchScreen(
                            state = overlay.state,
                            productsState = productsState,
                            isSettled = transition.currentState == EnterExitState.Visible,
                            onBack = { overlayStack.remove(overlay) },
                            onOpen = ::push,
                            onSelectProduct = { listingId, focusSku -> push(NavOverlayRoute.EditProduct(listingId, focusSku)) },
                            onOpenDestination = { push(NavOverlayRoute.WebDashboard(it)) },
                        )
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
                CompositionLocalProvider(LocalHidingBars provides bars) {
                    val hiddenBars = bars.hiddenFraction()
                    Scaffold(
                        containerColor = CommeraThemeTokens.colors.paper,
                        contentWindowInsets = WindowInsets(0),
                        bottomBar = {
                            Column(
                                Modifier
                                    .graphicsLayer { translationY = hiddenBars.value * size.height }
                                    .background(CommeraThemeTokens.colors.paper)
                                    .pointerInput(Unit) {},
                            ) {
                                SavedDataBanner(
                                    isVisible = isStoreUnreachable && when (selectedTab) {
                                        AppTab.HOME -> session.homeMetrics != null
                                        AppTab.ORDERS -> ordersState.page != null
                                        AppTab.PRODUCTS -> productsState.hasLoaded
                                        AppTab.FLOW, AppTab.MENU -> false
                                    },
                                )
                                if (selectedTab != AppTab.FLOW || WindowInsets.ime.getBottom(LocalDensity.current) == 0) {
                                    FloatingBottomBar(
                                        selectedTab = selectedTab,
                                        onSelectTab = { if (it == selectedTab) scrollToTop.tryEmit(Unit) else selectedTab = it },
                                    )
                                }
                            }
                        },
                    ) { padding ->
                        val barPadding = padding.calculateBottomPadding()
                        val scrollsBehindBar = selectedTab != AppTab.FLOW && selectedTab != AppTab.MENU
                        Box {
                            CompositionLocalProvider(LocalBottomBarPadding provides if (scrollsBehindBar) barPadding else 0.dp) {
                                Box(Modifier.fillMaxSize().padding(bottom = if (scrollsBehindBar) 0.dp else barPadding)) {
                                    tabState.SaveableStateProvider("${session.activeStore?.siteOrigin}:$selectedTab") {
                                        when (selectedTab) {
                                            AppTab.HOME -> {
                                                HomeScreen(
                                                    scrollToTop = scrollToTop,
                                                    onOpenSearch = { openSearch(SearchState(SearchScope.STORE)) },
                                                    onOpenStoreSwitcher = { isShowingStoreSwitcher = true },
                                                    onOpenNotifications = {
                                                        isShowingNotificationsSheet = true
                                                    },
                                                    hasUnreadNotifications = session.hasUnreadNotifications,
                                                    onSelectOrdersFilter = { filter ->
                                                        ordersState.clearFilters()
                                                        ordersState.selectedTab = filter
                                                        selectedTab = AppTab.ORDERS
                                                    },
                                                    onSelectLowStock = { openProducts(ProductTabFilter.LOW_STOCK) },
                                                    onSelectProductsTab = { openProducts(ProductTabFilter.ALL) },
                                                    onSelectTopProduct = { title -> openSearch(SearchState(SearchScope.PRODUCTS, title)) },
                                                )
                                            }
                                            AppTab.ORDERS -> {
                                                OrdersScreen(
                                                    scrollToTop = scrollToTop,
                                                    state = ordersState,
                                                    onOpenSearch = { openSearch(SearchState(SearchScope.ORDERS, orderFilters = ordersState.query)) },
                                                    onOpen = ::push,
                                                )
                                            }
                                            AppTab.PRODUCTS -> {
                                                ProductsScreen(
                                                    scrollToTop = scrollToTop,
                                                    state = productsState,
                                                    onOpenSearch = { openSearch(SearchState(SearchScope.PRODUCTS, productTab = productsState.selectedTab)) },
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
                                                    onOpenScanner = {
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
                            }
                            BottomFade(
                                color = CommeraThemeTokens.colors.paper,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = barPadding)
                                    .graphicsLayer { alpha = 1 - hiddenBars.value },
                            )
                        }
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

    AnimatedVisibility(
        visible = isShowingSignInSheet,
        enter = slideInVertically(tween(250, easing = StrongEaseOut)) { it / 4 } + fadeIn(tween(150)),
        exit = slideOutVertically(tween(200, easing = StrongEaseOut)) { it / 4 } + fadeOut(tween(150)),
    ) {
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
        )
    }
}

@Composable
private fun StoreSignInSheet(onDismiss: () -> Unit) {
    val session = LocalAppSession.current
    val close = {
        session.errorMessage = null
        onDismiss()
    }
    BackHandler(onBack = close)
    StoreSignInScreen(
        isModal = true,
        onDismiss = close,
        onSignedIn = onDismiss,
    )
}
