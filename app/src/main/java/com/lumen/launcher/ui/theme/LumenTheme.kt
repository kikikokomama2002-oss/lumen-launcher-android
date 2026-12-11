package com.lumen.launcher.ui.theme

import android.graphics.Bitmap
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font as GoogleFontImpl
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.R
import com.lumen.launcher.domain.model.AccentSource
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.ThemeMode
import com.lumen.launcher.util.ColorTonalGenerator
import com.lumen.launcher.util.ContrastValidator
import com.lumen.launcher.util.LumenDynamicPalette

private val fontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val plusJakartaFont = GoogleFont("Plus Jakarta Sans")
private val outfitFont = GoogleFont("Outfit")

val LumenSansFamily = FontFamily(
    GoogleFontImpl(googleFont = plusJakartaFont, fontProvider = fontProvider, weight = FontWeight.Normal),
    GoogleFontImpl(googleFont = plusJakartaFont, fontProvider = fontProvider, weight = FontWeight.Medium),
    GoogleFontImpl(googleFont = plusJakartaFont, fontProvider = fontProvider, weight = FontWeight.SemiBold),
    GoogleFontImpl(googleFont = plusJakartaFont, fontProvider = fontProvider, weight = FontWeight.Bold)
)

val LumenDisplayFamily = FontFamily(
    GoogleFontImpl(googleFont = outfitFont, fontProvider = fontProvider, weight = FontWeight.Light),
    GoogleFontImpl(googleFont = outfitFont, fontProvider = fontProvider, weight = FontWeight.Normal),
    GoogleFontImpl(googleFont = outfitFont, fontProvider = fontProvider, weight = FontWeight.SemiBold)
)

val LumenMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium)
)

/**
 * Strict 4-level elevation hierarchy used across every Lumen surface.
 */
enum class LumenElevation(val keyShadow: Dp, val ambientShadow: Dp) {
    Dock(keyShadow = 4.dp, ambientShadow = 14.dp),
    Card(keyShadow = 3.dp, ambientShadow = 12.dp),
    Sheet(keyShadow = 8.dp, ambientShadow = 24.dp),
    Dialog(keyShadow = 12.dp, ambientShadow = 30.dp)
}

/**
 * Single continuous corner-radius family (8dp grid siblings).
 */
object LumenRadius {
    val Chip = 14.dp
    val Control = 16.dp
    val Card = 24.dp
    val Dock = 28.dp
    val Sheet = 32.dp
}

object LumenShapes {
    val Chip = RoundedCornerShape(LumenRadius.Chip)
    val Control = RoundedCornerShape(LumenRadius.Control)
    val Card = RoundedCornerShape(LumenRadius.Card)
    val Dock = RoundedCornerShape(LumenRadius.Dock)
    val Sheet = RoundedCornerShape(LumenRadius.Sheet)
    val Popup = RoundedCornerShape(LumenRadius.Card)
}

@Immutable
data class LumenColors(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val glassSurface: Color,
    val glassSurfaceDense: Color,
    val glassWallpaperTint: Color,
    val surfaceElevated: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val hairlineStroke: Color,
    val topHighlightStroke: Color,
    val homeTextColor: Color,
    val homeTextShadow: Color,
    val homeLabelColor: Color,
    val homeLabelShadow: Color,
    val topScrimColor: Color,
    val bottomScrimColor: Color,
    val danger: Color
)

object LumenMotion {
    fun <T> snappy(speed: Float, reducedMotion: Boolean): FiniteAnimationSpec<T> {
        if (reducedMotion) return tween(110)
        return spring(
            dampingRatio = 0.72f,
            stiffness = (520f * speed).coerceIn(200f, 1200f)
        )
    }

    fun <T> fluid(speed: Float, reducedMotion: Boolean): FiniteAnimationSpec<T> {
        if (reducedMotion) return tween(120)
        return spring(
            dampingRatio = 0.82f,
            stiffness = (340f * speed).coerceIn(140f, 900f)
        )
    }

    fun <T> gentle(speed: Float, reducedMotion: Boolean): FiniteAnimationSpec<T> {
        if (reducedMotion) return tween(130)
        return spring(
            dampingRatio = 0.90f,
            stiffness = (220f * speed).coerceIn(90f, 600f)
        )
    }
}

val LocalLumenColors = compositionLocalOf {
    buildLumenColors(
        palette = ColorTonalGenerator.DefaultLightFallback,
        themeMode = ThemeMode.DARK,
        accentSource = AccentSource.WALLPAPER,
        customAccentArgb = 0xFF4B6D9B.toInt(),
        systemDark = true
    )
}

val LocalBlurWallpaper = compositionLocalOf<Bitmap?> { null }
val LocalGrainBitmap = compositionLocalOf<Bitmap?> { null }
val LocalReducedMotion = compositionLocalOf { false }
val LocalAnimSpeed = compositionLocalOf { 1f }

fun buildLumenColors(
    palette: LumenDynamicPalette,
    themeMode: ThemeMode,
    accentSource: AccentSource,
    customAccentArgb: Int,
    systemDark: Boolean
): LumenColors {
    val useDark = when (themeMode) {
        ThemeMode.AUTO -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = themeMode == ThemeMode.AMOLED

    val accentScale = if (accentSource == AccentSource.CUSTOM) {
        ColorTonalGenerator.generateTonalScale(customAccentArgb, maxSaturation = 0.75f)
    } else {
        palette.primaryScale
    }

    val accent = if (useDark) accentScale.tone80 else accentScale.tone40
    val accentSoft = if (useDark) accentScale.tone20.copy(alpha = 0.68f) else accentScale.tone95
    val onAccent = if (useDark) accentScale.tone10 else Color.White

    val glassSurface = when {
        isAmoled -> Color(0xCC000000)
        useDark -> palette.surfaceScale.tone10.copy(alpha = 0.68f)
        else -> palette.surfaceScale.tone95.copy(alpha = 0.72f)
    }
    val glassSurfaceDense = when {
        isAmoled -> Color(0xF5000000)
        useDark -> palette.surfaceScale.tone10.copy(alpha = 0.88f)
        else -> Color(0xEDFAFBFD)
    }
    val glassWallpaperTint = when {
        isAmoled -> accent.copy(alpha = 0.03f)
        useDark -> palette.primaryScale.tone60.copy(alpha = 0.07f)
        else -> palette.primaryScale.tone80.copy(alpha = 0.07f)
    }
    val surfaceElevated = when {
        isAmoled -> Color.Black
        useDark -> palette.surfaceScale.tone20
        else -> Color.White
    }

    val onSurface = if (useDark) Color(0xFFF4F6FA) else Color(0xFF141820)
    val onSurfaceMuted = if (useDark) Color(0xFFAAB4C4) else Color(0xFF535D6E)
    // Hairline border 8-12% white in dark; subtle crisp frost edge on light
    val hairlineStroke = when {
        isAmoled -> Color.White.copy(alpha = 0.11f)
        useDark -> Color.White.copy(alpha = 0.11f)
        else -> Color.White.copy(alpha = 0.42f)
    }
    // 1dp top-edge highlight gradient peak (20-30% white in dark, crisp specular in light)
    val topHighlight = if (useDark) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.65f)

    // Independent top & bottom luminance contrast so bright-sky / dark-ridge wallpapers stay >= 4.5:1
    val topLightText = palette.topLuminance < 0.48f || useDark
    val homeTextColor = if (topLightText) Color(0xFFF7F9FC) else Color(0xFF12161E)
    val homeTextShadow = if (topLightText) Color.Black.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.45f)

    val bottomLightText = palette.bottomLuminance < 0.48f || useDark
    val homeLabelColor = if (bottomLightText) Color(0xFFF9FBFF) else Color(0xFF12161E)
    val homeLabelShadow = if (bottomLightText) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.55f)

    val topScrimAlpha = ContrastValidator.requiredScrimAlphaForText(palette.topLuminance, topLightText)
    val botScrimAlpha = ContrastValidator.requiredScrimAlphaForText(palette.bottomLuminance, bottomLightText)
    val topScrimTint = if (topLightText) Color(0xFF06090F) else Color(0xFFF2F5FA)
    val botScrimTint = if (bottomLightText) Color(0xFF06090F) else Color(0xFFF2F5FA)

    return LumenColors(
        isDark = useDark,
        isAmoled = isAmoled,
        accent = accent,
        accentSoft = accentSoft,
        onAccent = onAccent,
        glassSurface = glassSurface,
        glassSurfaceDense = glassSurfaceDense,
        glassWallpaperTint = glassWallpaperTint,
        surfaceElevated = surfaceElevated,
        onSurface = onSurface,
        onSurfaceMuted = onSurfaceMuted,
        hairlineStroke = hairlineStroke,
        topHighlightStroke = topHighlight,
        homeTextColor = homeTextColor,
        homeTextShadow = homeTextShadow,
        homeLabelColor = homeLabelColor,
        homeLabelShadow = homeLabelShadow,
        topScrimColor = topScrimTint.copy(alpha = topScrimAlpha),
        bottomScrimColor = botScrimTint.copy(alpha = botScrimAlpha),
        danger = if (useDark) Color(0xFFFF7A7A) else Color(0xFFC93B3B)
    )
}

private val LumenTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = LumenDisplayFamily,
        fontWeight = FontWeight.Light,
        fontSize = 64.sp,
        lineHeight = 66.sp,
        letterSpacing = (-2.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = LumenSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = LumenSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = LumenSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = LumenSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = LumenSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp
    )
)

@Composable
fun LumenTheme(
    palette: LumenDynamicPalette,
    preferences: LauncherPreferences,
    blurredWallpaper: Bitmap?,
    grainTile: Bitmap?,
    reducedMotion: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val lumenColors = buildLumenColors(
        palette = palette,
        themeMode = preferences.themeMode,
        accentSource = preferences.accentSource,
        customAccentArgb = preferences.customAccentArgb,
        systemDark = systemDark
    )

    val m3Scheme = if (lumenColors.isDark) {
        darkColorScheme(
            primary = lumenColors.accent,
            onPrimary = lumenColors.onAccent,
            surface = lumenColors.surfaceElevated,
            onSurface = lumenColors.onSurface,
            background = if (lumenColors.isAmoled) Color.Black else lumenColors.surfaceElevated
        )
    } else {
        lightColorScheme(
            primary = lumenColors.accent,
            onPrimary = lumenColors.onAccent,
            surface = lumenColors.surfaceElevated,
            onSurface = lumenColors.onSurface,
            background = lumenColors.surfaceElevated
        )
    }

    CompositionLocalProvider(
        LocalLumenColors provides lumenColors,
        LocalBlurWallpaper provides blurredWallpaper,
        LocalGrainBitmap provides grainTile,
        LocalReducedMotion provides reducedMotion,
        LocalAnimSpeed provides preferences.animationSpeed
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = LumenTypography,
            content = content
        )
    }
}

object LumenTheme {
    val colors: LumenColors
        @Composable get() = LocalLumenColors.current
}
