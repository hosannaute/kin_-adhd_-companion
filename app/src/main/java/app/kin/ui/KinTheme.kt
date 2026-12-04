package app.kin.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val Ink = Color(0xFF1C231E)
val Violet = Color(0xFF4A6B5C)
val Mint = Color(0xFF8CD0AD)
val Cream = Color(0xFFF6F5F0)

@Immutable
data class KinExtendedColors(
    val xpGold: Color,
    val xpGoldContainer: Color,
    val xpGoldOnContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val warningOnContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val celebrationStart: Color,
    val celebrationEnd: Color,
    val cardBorder: Color,
    val priorityHigh: Color,
    val priorityNormal: Color,
    val priorityGentle: Color,
    val forestStart: Color,
    val forestEnd: Color,
    val sandContainer: Color,
    val sandOnContainer: Color,
    val sandIcon: Color,
    val stonePill: Color,
    val sageQuoteStart: Color,
    val sageQuoteEnd: Color,
    val xpDarkPill: Color
)

private val LightExtendedColors = KinExtendedColors(
    xpGold = Color(0xFFE5C169),
    xpGoldContainer = Color(0xFFF9EED5),
    xpGoldOnContainer = Color(0xFF6B4D10),
    warning = Color(0xFF9C5718),
    warningContainer = Color(0xFFF7EBD6),
    warningOnContainer = Color(0xFF5D330B),
    heroStart = Color(0xFF214231),
    heroEnd = Color(0xFF12261C),
    celebrationStart = Color(0xFFE3ECE4),
    celebrationEnd = Color(0xFFF6EFE0),
    cardBorder = Color(0xFFE5E3DA),
    priorityHigh = Color(0xFFB54B4D),
    priorityNormal = Color(0xFF173E2C),
    priorityGentle = Color(0xFF6B746C),
    forestStart = Color(0xFF1F4A36),
    forestEnd = Color(0xFF102B1E),
    sandContainer = Color(0xFFEFE8DA),
    sandOnContainer = Color(0xFF202722),
    sandIcon = Color(0xFF8A673E),
    stonePill = Color(0xFFE3E5DF),
    sageQuoteStart = Color(0xFFECEEE8),
    sageQuoteEnd = Color(0xFFDCE2DA),
    xpDarkPill = Color(0xFF1B3A2B)
)

private val DarkExtendedColors = KinExtendedColors(
    xpGold = Color(0xFFE5C169),
    xpGoldContainer = Color(0xFF332814),
    xpGoldOnContainer = Color(0xFFF7DEA1),
    warning = Color(0xFFE8B45E),
    warningContainer = Color(0xFF3A2A14),
    warningOnContainer = Color(0xFFF8DDA9),
    heroStart = Color(0xFF193527),
    heroEnd = Color(0xFF0E1E16),
    celebrationStart = Color(0xFF1B3428),
    celebrationEnd = Color(0xFF2E271A),
    cardBorder = Color(0xFF293830),
    priorityHigh = Color(0xFFE88A8C),
    priorityNormal = Color(0xFF8CD0AD),
    priorityGentle = Color(0xFF93A399),
    forestStart = Color(0xFF265C43),
    forestEnd = Color(0xFF153627),
    sandContainer = Color(0xFF2B2820),
    sandOnContainer = Color(0xFFEDE7DA),
    sandIcon = Color(0xFFD3AF7C),
    stonePill = Color(0xFF242D27),
    sageQuoteStart = Color(0xFF1E2922),
    sageQuoteEnd = Color(0xFF17201A),
    xpDarkPill = Color(0xFF1B3A2B)
)

val LocalKinColors = staticCompositionLocalOf { LightExtendedColors }

object KinPalette {
    val current: KinExtendedColors
        @Composable get() = LocalKinColors.current
}

private val KinTypography = Typography(
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 50.sp, letterSpacing = (-1.0).sp, fontFeatureSettings = "tnum"),
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum"),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 29.sp, lineHeight = 35.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 31.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.5.sp, lineHeight = 25.sp, letterSpacing = (-0.15).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.5.sp)
)

@Suppress("DEPRECATION")
@Composable
fun KinTheme(dark: Boolean, content: @Composable () -> Unit) {
    val extended = if (dark) DarkExtendedColors else LightExtendedColors
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF8CD0AD), onPrimary = Color(0xFF0B2519), secondary = Color(0xFFD3AF7C),
        background = Color(0xFF0F1713), onBackground = Color(0xFFECEFE9),
        surface = Color(0xFF17221C), onSurface = Color(0xFFECEFE9),
        onSurfaceVariant = Color(0xFFA2B0A6), surfaceVariant = Color(0xFF212E27),
        primaryContainer = Color(0xFF1D3E2E), onPrimaryContainer = Color(0xFFCDE9DA),
        secondaryContainer = Color(0xFF2B2820), onSecondaryContainer = Color(0xFFEDE7DA),
        error = Color(0xFFE88A8C), onError = Color(0xFF531215),
        errorContainer = Color(0xFF421C1E), onErrorContainer = Color(0xFFFCD9DA),
        outline = Color(0xFF728278), outlineVariant = Color(0xFF293830),
        surfaceTint = Color(0xFF8CD0AD), surfaceDim = Color(0xFF0F1713), surfaceBright = Color(0xFF223028),
        surfaceContainerLowest = Color(0xFF131D17), surfaceContainerLow = Color(0xFF19251F),
        surfaceContainer = Color(0xFF1F2B24), surfaceContainerHigh = Color(0xFF26342C), surfaceContainerHighest = Color(0xFF2E3D34)
    ) else lightColorScheme(
        primary = Color(0xFF173E2C), onPrimary = Color.White, secondary = Color(0xFF8A673E),
        background = Cream, onBackground = Ink, surface = Color.White, onSurface = Ink,
        surfaceVariant = Color(0xFFECEAE2), onSurfaceVariant = Color(0xFF5B645D),
        primaryContainer = Color(0xFFDCE5DE), onPrimaryContainer = Color(0xFF173E2C),
        secondaryContainer = Color(0xFFEFE8DA), onSecondaryContainer = Color(0xFF202722),
        error = Color(0xFFB54B4D), onError = Color.White,
        errorContainer = Color(0xFFF9E4E4), onErrorContainer = Color(0xFF6B1E20),
        outline = Color(0xFF7C847C), outlineVariant = Color(0xFFE2E0D6),
        surfaceTint = Color(0xFF173E2C), surfaceDim = Color(0xFFDFDDD4), surfaceBright = Color(0xFFFCFBF8),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F1EA),
        surfaceContainer = Color(0xFFECEAE1), surfaceContainerHigh = Color(0xFFE5E3DA), surfaceContainerHighest = Color(0xFFDDDAD0)
    )
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalKinColors provides extended) {
        MaterialTheme(
            colorScheme = colors,
            typography = KinTypography,
            shapes = Shapes(
                small = RoundedCornerShape(14.dp),
                medium = RoundedCornerShape(22.dp),
                large = RoundedCornerShape(26.dp),
                extraLarge = RoundedCornerShape(32.dp)
            ),
            content = content
        )
    }
}
