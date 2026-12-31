package com.commera.mobile.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Original direction design tokens matching `packages/contracts/tokens/design-tokens.json`
 * and iOS `CommeraTheme.swift`.
 */
@Immutable
data class CommeraColors(
    val paper: Color,
    val surface: Color,
    val light: Color,
    val ink: Color,
    val sub: Color,
    val line: Color,
    val brand: Color,
    val hot: Color,
    val tint: Color,
    val good: Color,
    val mint: Color,
    val warn: Color,
    val yellow: Color,
    val bad: Color,
    val rose: Color,
    val cool: Color,
    val ice: Color,
    val isDark: Boolean,
)

val OriginalLightColors = CommeraColors(
    paper = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F4F6),
    light = Color(0xFFF3F3F5),
    ink = Color(0xFF191A1C),
    sub = Color(0xFF696A70),
    line = Color(0xFFE9E9EB),
    brand = Color(0xFFEF6C13),
    hot = Color(0xFFB94C07),
    tint = Color(0xFFFFF0E4),
    good = Color(0xFF11744A),
    mint = Color(0xFFE1F6EB),
    warn = Color(0xFF946009),
    yellow = Color(0xFFFFF1CF),
    bad = Color(0xFFB8382C),
    rose = Color(0xFFFDEBE9),
    cool = Color(0xFF315DA9),
    ice = Color(0xFFE7F0FF),
    isDark = false,
)

val OriginalDarkColors = CommeraColors(
    paper = Color(0xFF1D1D1F),
    surface = Color(0xFF101012),
    light = Color(0xFF2C2C30),
    ink = Color(0xFFFAFAFA),
    sub = Color(0xFFB1B1B8),
    line = Color(0xFF343437),
    brand = Color(0xFFFF8734),
    hot = Color(0xFFFF9B52),
    tint = Color(0xFF442C21),
    good = Color(0xFF75E4AB),
    mint = Color(0xFF193D32),
    warn = Color(0xFFFFCD75),
    yellow = Color(0xFF463419),
    bad = Color(0xFFFF948B),
    rose = Color(0xFF472221),
    cool = Color(0xFF94BAFF),
    ice = Color(0xFF22334A),
    isDark = true,
)

object CommeraSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
}

object CommeraRadii {
    val chip = 8.dp
    val control = 12.dp
    val card = 18.dp
    val sheet = 28.dp
    val pill = 999.dp
}

enum class AppAppearance(val wireValue: String, val title: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        const val STORAGE_KEY = "commera.appAppearance.v1"

        fun fromRaw(raw: String?): AppAppearance =
            entries.firstOrNull { it.wireValue == raw } ?: SYSTEM
    }
}

class AppearancePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("commera_ui_prefs", Context.MODE_PRIVATE)

    fun load(): AppAppearance = AppAppearance.fromRaw(prefs.getString(AppAppearance.STORAGE_KEY, null))

    fun save(appearance: AppAppearance) {
        prefs.edit().putString(AppAppearance.STORAGE_KEY, appearance.wireValue).apply()
    }
}

val LocalCommeraColors = staticCompositionLocalOf { OriginalLightColors }

object CommeraThemeTokens {
    val colors: CommeraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCommeraColors.current
}

private val CommeraTypography = Typography(
    displaySmall = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun CommeraTheme(
    appearance: AppAppearance = AppAppearance.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark = when (appearance) {
        AppAppearance.SYSTEM -> isSystemInDarkTheme()
        AppAppearance.LIGHT -> false
        AppAppearance.DARK -> true
    }
    val tokens = if (useDark) OriginalDarkColors else OriginalLightColors
    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = tokens.brand,
            onPrimary = Color.White,
            primaryContainer = tokens.tint,
            onPrimaryContainer = tokens.hot,
            secondary = tokens.ink,
            onSecondary = tokens.paper,
            background = tokens.surface,
            onBackground = tokens.ink,
            surface = tokens.paper,
            surfaceContainer = tokens.paper,
            surfaceContainerHigh = tokens.paper,
            onSurface = tokens.ink,
            surfaceVariant = tokens.light,
            onSurfaceVariant = tokens.sub,
            outline = tokens.line,
            error = tokens.bad,
            errorContainer = tokens.rose,
        )
    } else {
        lightColorScheme(
            primary = tokens.brand,
            onPrimary = Color.White,
            primaryContainer = tokens.tint,
            onPrimaryContainer = tokens.hot,
            secondary = tokens.ink,
            onSecondary = tokens.paper,
            background = tokens.surface,
            onBackground = tokens.ink,
            surface = tokens.paper,
            surfaceContainer = tokens.paper,
            surfaceContainerHigh = tokens.paper,
            onSurface = tokens.ink,
            surfaceVariant = tokens.light,
            onSurfaceVariant = tokens.sub,
            outline = tokens.line,
            error = tokens.bad,
            errorContainer = tokens.rose,
        )
    }

    CompositionLocalProvider(LocalCommeraColors provides tokens) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = CommeraTypography,
            content = content,
        )
    }
}

fun parseHexColor(rawHex: String?): Color? {
    val cleaned = rawHex?.trim()?.removePrefix("#") ?: return null
    val argb = when (cleaned.length) {
        6 -> "FF$cleaned"
        8 -> cleaned
        else -> return null
    }
    val parsed = argb.toLongOrNull(16) ?: return null
    return Color(parsed)
}
