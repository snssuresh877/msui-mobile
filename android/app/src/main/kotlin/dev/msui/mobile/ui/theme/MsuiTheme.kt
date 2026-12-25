package dev.msui.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.LauncherConfig
import dev.msui.mobile.core.ThemeConfig
import dev.msui.mobile.core.ThemeMode

@Immutable
data class MsuiVisualTokens(
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val divider: Color,
    val fontFamily: FontFamily,
    val baseTextSize: TextUnit,
    val favouriteTextSize: TextUnit,
    val lineHeightMultiplier: Float,
    val appSpacing: Dp,
    val isLight: Boolean,
    val reducedMotion: Boolean,
)

val LocalMsuiTokens = staticCompositionLocalOf {
    MsuiVisualTokens(
        background = Color(0xFF000000),
        surface = Color(0xFF111113),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF8E8E93),
        accent = Color(0xFFA78BFA),
        divider = Color(0xFF1F1F23),
        fontFamily = FontFamily.SansSerif,
        baseTextSize = 16.sp,
        favouriteTextSize = 24.sp,
        lineHeightMultiplier = 1.25f,
        appSpacing = 14.dp,
        isLight = false,
        reducedMotion = false,
    )
}

fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex.trim()))
    }.getOrDefault(fallback)
}

fun resolveFontFamily(name: String): FontFamily = when (name.lowercase()) {
    "mono" -> FontFamily.Monospace
    "serif" -> FontFamily.Serif
    "system" -> FontFamily.Default
    else -> FontFamily.SansSerif
}

fun presetThemeConfig(mode: ThemeMode, accent: String = "#A78BFA"): ThemeConfig = when (mode) {
    ThemeMode.AMOLED -> ThemeConfig(
        mode = mode,
        background = "#000000",
        text = "#FFFFFF",
        secondaryText = "#8E8E93",
        accent = accent,
    )
    ThemeMode.DARK_GREY -> ThemeConfig(
        mode = mode,
        background = "#121214",
        text = "#F2F2F7",
        secondaryText = "#98989D",
        accent = accent,
    )
    ThemeMode.MINIMAL_LIGHT -> ThemeConfig(
        mode = mode,
        background = "#F7F7F5",
        text = "#111111",
        secondaryText = "#5A5A5E",
        accent = accent,
    )
}

@Composable
fun MsuiTheme(
    config: LauncherConfig,
    content: @Composable () -> Unit,
) {
    val isLight = config.theme.mode == ThemeMode.MINIMAL_LIGHT
    val bg = parseHexColor(config.theme.background, if (isLight) Color(0xFFF7F7F5) else Color.Black)
    val fg = parseHexColor(config.theme.text, if (isLight) Color(0xFF111111) else Color.White)
    val secondaryFallback = if (isLight) Color(0xFF5A5A5E) else Color(0xFF8E8E93)
    val secondary = if (config.theme.highContrast) {
        fg.copy(alpha = 0.85f)
    } else {
        parseHexColor(config.theme.secondaryText, secondaryFallback)
    }
    val accent = parseHexColor(config.theme.accent, Color(0xFFA78BFA))
    val surface = if (isLight) Color(0xFFECECE8) else Color(0xFF101012)
    val divider = if (isLight) Color(0xFFDADAD4) else Color(0xFF1F1F24)
    val fontFamily = resolveFontFamily(config.typography.fontFamily)

    val tokens = MsuiVisualTokens(
        background = bg,
        surface = surface,
        textPrimary = fg,
        textSecondary = secondary,
        accent = accent,
        divider = divider,
        fontFamily = fontFamily,
        baseTextSize = config.typography.baseTextSp.sp,
        favouriteTextSize = config.typography.favouriteTextSp.sp,
        lineHeightMultiplier = config.typography.lineSpacing,
        appSpacing = config.typography.appSpacingDp.dp,
        isLight = isLight,
        reducedMotion = config.reducedMotion,
    )

    val colorScheme = if (isLight) {
        lightColorScheme(
            primary = accent,
            background = bg,
            surface = surface,
            onPrimary = Color.White,
            onBackground = fg,
            onSurface = fg,
            onSurfaceVariant = secondary,
        )
    } else {
        darkColorScheme(
            primary = accent,
            background = bg,
            surface = surface,
            onPrimary = Color.Black,
            onBackground = fg,
            onSurface = fg,
            onSurfaceVariant = secondary,
        )
    }

    val baseTypography = Typography()
    val customTypography = baseTypography.copy(
        displayLarge = baseTypography.displayLarge.copy(fontFamily = fontFamily),
        headlineMedium = baseTypography.headlineMedium.copy(fontFamily = fontFamily),
        titleLarge = baseTypography.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = baseTypography.titleMedium.copy(fontFamily = fontFamily),
        bodyLarge = baseTypography.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = baseTypography.bodyMedium.copy(fontFamily = fontFamily),
        labelMedium = baseTypography.labelMedium.copy(fontFamily = fontFamily),
    )

    CompositionLocalProvider(LocalMsuiTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = customTypography,
            content = content,
        )
    }
}
