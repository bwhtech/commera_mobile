package com.commera.mobile.ui.components

import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A refresh that ends within one frame leaves the indicator stuck on screen. */
private const val SHORTEST_REFRESH_MS = 400L

val LocalHidingBars = staticCompositionLocalOf { HidingBars() }
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/** The header's [lift] follows the page; the bottom bar leaves once the header is halfway gone. */
@Stable
class HidingBars {
    var lift by mutableFloatStateOf(0f)
    var headerHeight by mutableFloatStateOf(1f)
    val areHidden by derivedStateOf { lift > headerHeight / 2 }

    suspend fun moveTo(target: Float) = animate(lift, target, animationSpec = tween(200, easing = StrongEaseOut)) { value, _ -> lift = value }

    @Composable
    fun hiddenFraction(): State<Float> = animateFloatAsState(if (areHidden) 1f else 0f, tween(200, easing = StrongEaseOut), label = "bars")
}

/** Pins [header] to the top as glass and lets [content] scroll behind it. */
@Composable
fun GlassPage(
    page: ScrollableState,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    onRefresh: (suspend () -> Unit)? = null,
    hidesOnScroll: Boolean = false,
    content: @Composable BoxScope.(headerPadding: Dp) -> Unit,
) {
    val bars = if (hidesOnScroll) LocalHidingBars.current else remember { HidingBars() }
    val paper = CommeraThemeTokens.colors.paper
    val behind = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    val glass = animateFloatAsState(if (page.canScrollBackward) 1f else 0f, tween(150), label = "glass")

    Scaffold(
        modifier = modifier,
        containerColor = paper,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Box(Modifier.drawBehind { drawGlass(behind, blurred, paper, size.height - bars.lift, glass.value * (1 - bars.lift / bars.headerHeight)) }) {
                Box(
                    Modifier
                        .statusBarsPadding()
                        .onSizeChanged { bars.headerHeight = it.height.coerceAtLeast(1).toFloat() }
                        .graphicsLayer {
                            translationY = -bars.lift
                            alpha = (1 - 1.5f * bars.lift / bars.headerHeight).coerceAtLeast(0f)
                        }
                        .pointerInput(Unit) {},
                ) { header() }
            }
        },
    ) { padding ->
        val top = padding.calculateTopPadding()
        val recorded = Modifier
            .fillMaxSize()
            .then(if (hidesOnScroll) Modifier.hidesBars(bars, page) else Modifier)
            .drawWithContent {
                behind.record { this@drawWithContent.drawContent() }
                drawLayer(behind)
            }
        if (onRefresh == null) {
            Box(recorded) { content(top) }
        } else {
            RefreshBox(isRefreshing, onRefresh, top) { Box(recorded) { content(top) } }
        }
    }
}

/** Pull to refresh that always shows long enough to be seen, and to go away again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshBox(isRefreshing: Boolean, onRefresh: suspend () -> Unit, top: Dp = 0.dp, content: @Composable BoxScope.() -> Unit) {
    val pull = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()
    var isPulled by remember { mutableStateOf(false) }
    val isSpinning = isRefreshing || isPulled
    PullToRefreshBox(
        isRefreshing = isSpinning,
        onRefresh = {
            scope.launch {
                isPulled = true
                try {
                    coroutineScope {
                        launch { delay(SHORTEST_REFRESH_MS) }
                        onRefresh()
                    }
                } finally {
                    isPulled = false
                }
            }
        },
        state = pull,
        indicator = { PullToRefreshDefaults.Indicator(pull, isSpinning, Modifier.align(Alignment.TopCenter).padding(top = top)) },
        content = content,
    )
}

private fun DrawScope.drawGlass(
    behind: GraphicsLayer,
    blurred: GraphicsLayer,
    paper: Color,
    height: Float,
    strength: Float,
) {
    if (strength <= 0f || height < 1f) return
    val area = size.copy(height = height)
    val canBlur = Build.VERSION.SDK_INT >= 31
    if (canBlur) {
        val radius = 20.dp.toPx()
        blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        blurred.clip = true
        blurred.alpha = strength
        blurred.record(size = area.toIntSize()) {
            drawRect(paper)
            drawLayer(behind)
        }
        drawLayer(blurred)
    }
    drawRect(paper.copy(alpha = strength * if (canBlur) 0.65f else 0.96f), size = area)
}

@Composable
private fun Modifier.hidesBars(bars: HidingBars, page: ScrollableState): Modifier {
    val isPhone = LocalConfiguration.current.screenWidthDp < 600
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    val scope = rememberCoroutineScope()
    val follower = remember(page, isPhone) {
        ScrollFollower(bars, page, scope) { isPhone && accessibility?.isTouchExplorationEnabled != true }
    }
    LaunchedEffect(page, page.canScrollBackward) { if (!page.canScrollBackward) follower.returnToTop() }
    DisposableEffect(bars) { onDispose { bars.lift = 0f } }
    return nestedScroll(follower)
}

private class ScrollFollower(
    private val bars: HidingBars,
    private val page: ScrollableState,
    private val scope: CoroutineScope,
    private val canHide: () -> Boolean,
) : NestedScrollConnection {
    private var scrolled: Float? = null
    private var settling: Job? = null

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (scrolled == null) scrolled = if (page.canScrollBackward) Float.MAX_VALUE else 0f
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        settling?.cancel()
        scrolled = if (page.canScrollBackward) (scrolled ?: 0f) - consumed.y else 0f
        bars.lift = if (canHide() && page.canScrollBackward) (bars.lift - consumed.y).coerceIn(0f, bars.headerHeight) else 0f
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val hides = bars.areHidden && (scrolled ?: 0f) >= bars.headerHeight
        settle(if (hides) bars.headerHeight else 0f)
        return Velocity.Zero
    }

    fun returnToTop() {
        scrolled = 0f
        if (bars.lift > 0f) settle(0f)
    }

    private fun settle(target: Float) {
        settling?.cancel()
        settling = scope.launch { bars.moveTo(target) }
    }
}
