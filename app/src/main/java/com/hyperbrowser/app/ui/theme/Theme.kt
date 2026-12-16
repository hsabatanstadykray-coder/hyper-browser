package com.hyperbrowser.app.ui.theme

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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hyperbrowser.app.R
import com.hyperbrowser.app.data.AccentStyle
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.ThemeMode

@Immutable
data class HyperColors(
    val bg: Color,
    val secondaryBg: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val primary: Color,
    val neon: Color,
    val blue: Color,
    val success: Color,
    val error: Color,
    val isDark: Boolean
)

data class AccentColors(val primary: Color, val neon: Color, val blue: Color)

fun accentColors(style: AccentStyle): AccentColors = when (style) {
    AccentStyle.PURPLE -> AccentColors(Color(0xFF8B20FF), Color(0xFFB000FF), Color(0xFF176BFF))
    AccentStyle.BLUE -> AccentColors(Color(0xFF176BFF), Color(0xFF2E8BFF), Color(0xFF00C2FF))
    AccentStyle.CYAN -> AccentColors(Color(0xFF00B8D4), Color(0xFF00E5FF), Color(0xFF176BFF))
    AccentStyle.PINK -> AccentColors(Color(0xFFE91E8C), Color(0xFFFF2D95), Color(0xFF8B20FF))
    AccentStyle.GREEN -> AccentColors(Color(0xFF00B894), Color(0xFF00E5A8), Color(0xFF00B8D4))
}

fun hyperColors(settings: BrowserSettings, systemDark: Boolean): HyperColors {
    val accent = accentColors(settings.accent)
    val dark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    return if (dark) {
        HyperColors(
            bg = Color(0xFF050510),
            secondaryBg = Color(0xFF101027),
            card = Color(0xFF191936),
            cardElevated = Color(0xFF20204A),
            border = Color(0x1FFFFFFF),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFA9A9C4),
            primary = accent.primary,
            neon = accent.neon,
            blue = accent.blue,
            success = Color(0xFF00E5A8),
            error = Color(0xFFFF426A),
            isDark = true
        )
    } else {
        HyperColors(
            bg = Color(0xFFF3F2FF),
            secondaryBg = Color(0xFFE9E7FB),
            card = Color(0xFFFFFFFF),
            cardElevated = Color(0xFFF6F4FF),
            border = Color(0x1A1A1640),
            textPrimary = Color(0xFF0B0B1E),
            textSecondary = Color(0xFF5D5D7A),
            primary = accent.primary,
            neon = accent.neon,
            blue = accent.blue,
            success = Color(0xFF009E74),
            error = Color(0xFFD9214A),
            isDark = false
        )
    }
}

val Poppins: FontFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

private val HyperTypography = Typography(
    displayLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 40.sp),
    headlineLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 28.sp),
    headlineMedium = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    headlineSmall = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
    titleLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
    titleMedium = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    titleSmall = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodyLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    bodySmall = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 10.sp)
)

val LocalHyperColors = staticCompositionLocalOf {
    hyperColors(BrowserSettings(), systemDark = true)
}

object HyperTheme {
    val colors: HyperColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHyperColors.current
}

@Composable
fun HyperTheme(settings: BrowserSettings, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val colors = hyperColors(settings, systemDark)
    val scheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = Color.White,
            secondary = colors.neon,
            onSecondary = Color.White,
            tertiary = colors.blue,
            background = colors.bg,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.secondaryBg,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = Color.White,
            secondary = colors.neon,
            onSecondary = Color.White,
            tertiary = colors.blue,
            background = colors.bg,
            onBackground = colors.textPrimary,
            surface = colors.card,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.secondaryBg,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.error,
            onError = Color.White
        )
    }
    CompositionLocalProvider(LocalHyperColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = HyperTypography, content = content)
    }
}
