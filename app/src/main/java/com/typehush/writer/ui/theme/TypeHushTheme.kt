package com.typehush.writer.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.typehush.writer.R
import com.typehush.writer.data.model.AppLanguage
import com.typehush.writer.data.model.EditorFontFamily
import com.typehush.writer.data.model.ReaderTheme
import com.typehush.writer.ui.i18n.AppStrings
import com.typehush.writer.ui.i18n.LocalAppStrings

@Immutable
data class TypeHushPalette(
    val isDark: Boolean,
    val canvasBackground: Color,
    val surfaceElevated: Color,
    val toolbarBackground: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val divider: Color,
    val quoteBar: Color,
    val codeBackground: Color,
    val cursorColor: Color,
    val selectionBackground: Color
)

val LocalTypeHushPalette = staticCompositionLocalOf { warmPaperPalette }

val warmPaperPalette = TypeHushPalette(
    isDark = false,
    canvasBackground = Color(0xFFF6F1E7),
    surfaceElevated = Color(0xFFEDE5D5),
    toolbarBackground = Color(0xFFE7DEC9),
    inkPrimary = Color(0xFF2D241E),
    inkSecondary = Color(0xFF766759),
    accent = Color(0xFF9C592C),
    accentSoft = Color(0x269C592C),
    divider = Color(0xFFDAD0BC),
    quoteBar = Color(0xFFB78556),
    codeBackground = Color(0xFFEAE1CF),
    cursorColor = Color(0xFF9C592C),
    selectionBackground = Color(0x3D9C592C)
)

val eInkLightPalette = TypeHushPalette(
    isDark = false,
    canvasBackground = Color(0xFFFAFAFA),
    surfaceElevated = Color(0xFFF0F1F2),
    toolbarBackground = Color(0xFFE8EAEC),
    inkPrimary = Color(0xFF161616),
    inkSecondary = Color(0xFF5F6368),
    accent = Color(0xFF2B4C7E),
    accentSoft = Color(0x1F2B4C7E),
    divider = Color(0xFFDADCE0),
    quoteBar = Color(0xFF5F6368),
    codeBackground = Color(0xFFECEEF0),
    cursorColor = Color(0xFF2B4C7E),
    selectionBackground = Color(0x332B4C7E)
)

val sageEyeCarePalette = TypeHushPalette(
    isDark = false,
    canvasBackground = Color(0xFFE8EFE2),
    surfaceElevated = Color(0xFFDCE6D4),
    toolbarBackground = Color(0xFFD2DEC8),
    inkPrimary = Color(0xFF203023),
    inkSecondary = Color(0xFF556B58),
    accent = Color(0xFF366B47),
    accentSoft = Color(0x24366B47),
    divider = Color(0xFFC3D2B8),
    quoteBar = Color(0xFF5A8A69),
    codeBackground = Color(0xFFD9E4D0),
    cursorColor = Color(0xFF366B47),
    selectionBackground = Color(0x33366B47)
)

val oledDarkPalette = TypeHushPalette(
    isDark = true,
    canvasBackground = Color(0xFF000000),
    surfaceElevated = Color(0xFF121315),
    toolbarBackground = Color(0xFF18191C),
    inkPrimary = Color(0xFFD9D2C8),
    inkSecondary = Color(0xFF8C857B),
    accent = Color(0xFFD4A373),
    accentSoft = Color(0x2ED4A373),
    divider = Color(0xFF26272B),
    quoteBar = Color(0xFF9C7B56),
    codeBackground = Color(0xFF16181C),
    cursorColor = Color(0xFFD4A373),
    selectionBackground = Color(0x40D4A373)
)

/**
 * High-contrast monochrome dedicated-machine palette inspired by King Jim Pomera DM250.
 */
val pomeraDarkPalette = TypeHushPalette(
    isDark = true,
    canvasBackground = Color(0xFF0B0D0C),
    surfaceElevated = Color(0xFF141816),
    toolbarBackground = Color(0xFF111412),
    inkPrimary = Color(0xFFE6EBE6),
    inkSecondary = Color(0xFF8D998F),
    accent = Color(0xFF8FBC8F),
    accentSoft = Color(0x298FBC8F),
    divider = Color(0xFF252D27),
    quoteBar = Color(0xFF6B8E6B),
    codeBackground = Color(0xFF161B18),
    cursorColor = Color(0xFFA8D5A8),
    selectionBackground = Color(0x3D8FBC8F)
)

fun ReaderTheme.toPalette(): TypeHushPalette = when (this) {
    ReaderTheme.WARM_PAPER -> warmPaperPalette
    ReaderTheme.EINK_LIGHT -> eInkLightPalette
    ReaderTheme.SAGE_EYE_CARE -> sageEyeCarePalette
    ReaderTheme.OLED_DARK -> oledDarkPalette
    ReaderTheme.POMERA_DARK -> pomeraDarkPalette
}

private val TypewriterComposeFont = FontFamily(
    Font(R.font.courier_prime_regular, FontWeight.Normal),
    Font(R.font.courier_prime_bold, FontWeight.Bold)
)

private val GoogleOpenComposeFont = FontFamily(
    Font(R.font.roboto_slab_regular, FontWeight.Normal),
    Font(R.font.roboto_slab_bold, FontWeight.Bold)
)

private val MacOsDefaultComposeFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_bold, FontWeight.Bold)
)

fun EditorFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    EditorFontFamily.SERIF -> FontFamily.Serif
    EditorFontFamily.SANS_SERIF -> FontFamily.SansSerif
    EditorFontFamily.MONOSPACE -> FontFamily.Monospace
    EditorFontFamily.TYPEWRITER -> TypewriterComposeFont
    EditorFontFamily.GOOGLE_OPEN -> GoogleOpenComposeFont
    EditorFontFamily.MACOS_SYSTEM -> MacOsDefaultComposeFont
}

private fun TypeHushPalette.toMaterialColorScheme(): ColorScheme {
    return if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF1A140F),
            primaryContainer = accentSoft,
            onPrimaryContainer = inkPrimary,
            secondary = inkSecondary,
            background = canvasBackground,
            onBackground = inkPrimary,
            surface = surfaceElevated,
            onSurface = inkPrimary,
            surfaceVariant = toolbarBackground,
            onSurfaceVariant = inkSecondary,
            outline = divider
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accentSoft,
            onPrimaryContainer = inkPrimary,
            secondary = inkSecondary,
            background = canvasBackground,
            onBackground = inkPrimary,
            surface = surfaceElevated,
            onSurface = inkPrimary,
            surfaceVariant = toolbarBackground,
            onSurfaceVariant = inkSecondary,
            outline = divider
        )
    }
}

@Composable
fun TypeHushTheme(
    readerTheme: ReaderTheme,
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val palette = readerTheme.toPalette()
    val strings = AppStrings.forLanguage(appLanguage)
    CompositionLocalProvider(
        LocalTypeHushPalette provides palette,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = palette.toMaterialColorScheme(),
            typography = Typography(),
            content = content
        )
    }
}
