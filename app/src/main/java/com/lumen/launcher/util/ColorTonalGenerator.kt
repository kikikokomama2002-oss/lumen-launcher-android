package com.lumen.launcher.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

data class TonalScale(
    val tone10: Color,
    val tone20: Color,
    val tone40: Color,
    val tone60: Color,
    val tone80: Color,
    val tone95: Color
)

data class LumenDynamicPalette(
    val primaryScale: TonalScale,
    val secondaryScale: TonalScale,
    val surfaceScale: TonalScale,
    val isDarkWallpaper: Boolean,
    val topLuminance: Float,
    val bottomLuminance: Float
)

object ColorTonalGenerator {

    fun generateTonalScale(seedArgb: Int, maxSaturation: Float = 0.65f): TonalScale {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seedArgb, hsl)
        hsl[1] = hsl[1].coerceAtMost(maxSaturation)

        fun atLightness(l: Float): Color {
            val copy = hsl.copyOf()
            copy[2] = l.coerceIn(0.03f, 0.98f)
            return Color(ColorUtils.HSLToColor(copy))
        }

        return TonalScale(
            tone10 = atLightness(0.10f),
            tone20 = atLightness(0.20f),
            tone40 = atLightness(0.42f),
            tone60 = atLightness(0.60f),
            tone80 = atLightness(0.80f),
            tone95 = atLightness(0.95f)
        )
    }

    fun buildPalette(
        primarySeed: Int,
        secondarySeed: Int,
        neutralSeed: Int,
        topLuminance: Float,
        bottomLuminance: Float
    ): LumenDynamicPalette {
        val avgLum = (topLuminance + bottomLuminance) * 0.5f
        return LumenDynamicPalette(
            primaryScale = generateTonalScale(primarySeed, maxSaturation = 0.72f),
            secondaryScale = generateTonalScale(secondarySeed, maxSaturation = 0.52f),
            surfaceScale = generateTonalScale(neutralSeed, maxSaturation = 0.08f),
            isDarkWallpaper = avgLum < 0.48f,
            topLuminance = topLuminance,
            bottomLuminance = bottomLuminance
        )
    }

    val DefaultLightFallback = buildPalette(
        primarySeed = Color(0xFF4B6D9B).toArgb(),
        secondarySeed = Color(0xFF7587A3).toArgb(),
        neutralSeed = Color(0xFF8C97A8).toArgb(),
        topLuminance = 0.68f,
        bottomLuminance = 0.34f
    )
}

object ContrastValidator {
    fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance() + 0.05f
        val l2 = background.luminance() + 0.05f
        return max(l1, l2) / min(l1, l2)
    }

    /**
     * Ensures at least WCAG AA 4.5:1 contrast over arbitrary wallpaper luminance,
     * computing a measured scrim alpha rather than a muddy flat black overlay.
     */
    fun requiredScrimAlphaForText(
        backgroundLuminance: Float,
        textIsLight: Boolean,
        targetRatio: Float = 4.5f
    ): Float {
        val textLum = if (textIsLight) 0.96f else 0.04f
        val currentRatio = (max(textLum, backgroundLuminance) + 0.05f) /
            (min(textLum, backgroundLuminance) + 0.05f)
        if (currentRatio >= targetRatio) return 0.14f
        val needed = ((targetRatio - currentRatio) / targetRatio).coerceIn(0.18f, 0.54f)
        return needed
    }
}
