package com.lumen.launcher.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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

    private data class Hsl(val h: Float, val s: Float, val l: Float)

    private fun toHsl(argb: Int): Hsl {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val high = max(r, max(g, b))
        val low = min(r, min(g, b))
        val delta = high - low
        val lightness = (high + low) / 2f

        val saturation = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * lightness - 1f))
        }

        val hue = when {
            delta == 0f -> 0f
            high == r -> (((g - b) / delta) % 6f) / 6f
            high == g -> (((b - r) / delta) + 2f) / 6f
            else -> (((r - g) / delta) + 4f) / 6f
        }.let { if (it < 0f) it + 1f else it }

        return Hsl(hue, saturation, lightness)
    }

    private fun fromHsl(hsl: Hsl, alpha: Int = 255): Color {
        val h = hsl.h
        val s = hsl.s
        val l = hsl.l

        val chroma = (1f - abs(2f * l - 1f)) * s
        val x = chroma * (1f - abs((h * 6f) % 2f - 1f))

        val (r1, g1, b1) = when {
            h < 1f / 6f -> Triple(chroma, x, 0f)
            h < 2f / 6f -> Triple(x, chroma, 0f)
            h < 3f / 6f -> Triple(0f, chroma, x)
            h < 4f / 6f -> Triple(0f, x, chroma)
            h < 5f / 6f -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }

        val m = l - chroma / 2f
        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)

        val argb = ((alpha and 0xFF) shl 24) or
            (r shl 16) or (g shl 8) or b

        return Color(argb)
    }

    fun generateTonalScale(
        seedArgb: Int,
        maxSaturation: Float = 0.65f
    ): TonalScale {
        val hsl = toHsl(seedArgb)
        val saturation = hsl.s.coerceAtMost(maxSaturation)
        val alpha = (seedArgb ushr 24) and 0xFF

        fun atLightness(lightness: Float): Color {
            return fromHsl(
                Hsl(hsl.h, saturation, lightness.coerceIn(0.03f, 0.98f)),
                alpha
            )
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
            primaryScale = generateTonalScale(primarySeed, 0.72f),
            secondaryScale = generateTonalScale(secondarySeed, 0.52f),
            surfaceScale = generateTonalScale(neutralSeed, 0.08f),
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

    fun requiredScrimAlphaForText(
        backgroundLuminance: Float,
        textIsLight: Boolean,
        targetRatio: Float = 4.5f
    ): Float {
        val textLum = if (textIsLight) 0.96f else 0.04f
        val currentRatio =
            (max(textLum, backgroundLuminance) + 0.05f) /
                (min(textLum, backgroundLuminance) + 0.05f)

        if (currentRatio >= targetRatio) return 0.14f

        return ((targetRatio - currentRatio) / targetRatio)
            .coerceIn(0.18f, 0.54f)
    }
}
