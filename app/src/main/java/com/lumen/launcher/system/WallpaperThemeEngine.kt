package com.lumen.launcher.system

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import com.lumen.launcher.util.ColorTonalGenerator
import com.lumen.launcher.util.FastStackBlur
import com.lumen.launcher.util.LumenDynamicPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Extracts dynamic tonal palettes and cached blurred wallpaper bitmaps without ever
 * requesting READ_EXTERNAL_STORAGE. Uses WallpaperManager.getWallpaperColors() (API 27+)
 * and opportunistic getDrawable() when permitted by the device OEM.
 */
class WallpaperThemeEngine(private val context: Context) {

    private val wallpaperManager = WallpaperManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _palette = MutableStateFlow(ColorTonalGenerator.DefaultLightFallback)
    val palette: StateFlow<LumenDynamicPalette> = _palette.asStateFlow()

    private val _blurredWallpaper = MutableStateFlow<Bitmap?>(null)
    val blurredWallpaper: StateFlow<Bitmap?> = _blurredWallpaper.asStateFlow()

    val grainTile: Bitmap by lazy { FastStackBlur.createGrainTile(96, 14) }

    private var currentBlurRadius = 22
    private var lastSignature: Int = 0

    private val colorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
            refreshFromSystem(colors, forceReblur = true)
        }
    }

    private val wallpaperChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refreshFromSystem(null, forceReblur = true)
        }
    }

    fun start() {
        wallpaperManager.addOnColorsChangedListener(colorsListener, Handler(Looper.getMainLooper()))
        val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(wallpaperChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(wallpaperChangedReceiver, filter)
        }
        refreshFromSystem(null, forceReblur = true)
    }

    fun stop() {
        runCatching { wallpaperManager.removeOnColorsChangedListener(colorsListener) }
        runCatching { context.unregisterReceiver(wallpaperChangedReceiver) }
    }

    fun updateBlurStrength(strength: Float) {
        val nextRadius = (strength.coerceIn(0f, 1f) * 28f).toInt().coerceAtLeast(1)
        if (nextRadius != currentBlurRadius) {
            currentBlurRadius = nextRadius
            refreshFromSystem(null, forceReblur = true)
        }
    }

    fun applyBundledWallpaper(drawableResId: Int, onResult: (Boolean) -> Unit) {
        scope.launch {
            val ok = runCatching {
                wallpaperManager.setResource(drawableResId)
                true
            }.getOrDefault(false)
            if (ok) {
                refreshFromSystem(null, forceReblur = true)
            }
            Handler(Looper.getMainLooper()).post { onResult(ok) }
        }
    }

    fun refreshFromSystem(overrideColors: WallpaperColors? = null, forceReblur: Boolean = false) {
        scope.launch {
            val colors = overrideColors ?: runCatching {
                wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            }.getOrNull()

            // Opportunistic drawable access (succeeds on stock/some OEMs or when live wallpaper provides peek);
            // gracefully falls back to WallpaperColors synthesis without READ_EXTERNAL_STORAGE.
            val drawableBitmap = runCatching {
                wallpaperManager.peekFastDrawable()?.toBitmap(144, 256, Bitmap.Config.ARGB_8888)
                    ?: wallpaperManager.drawable?.toBitmap(144, 256, Bitmap.Config.ARGB_8888)
            }.getOrNull()

            val sig = (colors?.hashCode() ?: 0) * 31 + currentBlurRadius + (drawableBitmap?.generationId ?: 0)
            if (!forceReblur && sig == lastSignature && _blurredWallpaper.value != null) return@launch
            lastSignature = sig

            if (drawableBitmap != null) {
                val p = Palette.from(drawableBitmap).maximumColorCount(16).generate()
                val primary = p.getVibrantColor(p.getMutedColor(colors?.primaryColor?.toArgb() ?: 0xFF4B6D9B.toInt()))
                val secondary = p.getLightMutedColor(p.getDarkMutedColor(colors?.secondaryColor?.toArgb() ?: 0xFF7587A3.toInt()))
                val neutral = p.getDominantColor(colors?.tertiaryColor?.toArgb() ?: 0xFF8C97A8.toInt())
                val topLum = regionLuminance(drawableBitmap, 0, drawableBitmap.height / 3)
                val botLum = regionLuminance(drawableBitmap, (drawableBitmap.height * 2) / 3, drawableBitmap.height)

                _palette.value = ColorTonalGenerator.buildPalette(primary, secondary, neutral, topLum, botLum)

                val blurred = FastStackBlur.downscaleAndBlur(drawableBitmap, targetScale = 0.75f, radius = currentBlurRadius)
                drawableBitmap.recycle()
                swapBlurredBitmap(blurred)
            } else if (colors != null) {
                val primary = colors.primaryColor.toArgb()
                val secondary = colors.secondaryColor?.toArgb() ?: primary
                val tertiary = colors.tertiaryColor?.toArgb() ?: secondary
                val supportsDarkText = (colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT) != 0
                val estLum = if (supportsDarkText) 0.72f else 0.24f

                _palette.value = ColorTonalGenerator.buildPalette(primary, secondary, tertiary, estLum, estLum)
                val synthetic = synthesizeAtmosphericBlur(primary, secondary, tertiary, currentBlurRadius)
                swapBlurredBitmap(synthetic)
            }
        }
    }

    private fun swapBlurredBitmap(next: Bitmap) {
        val old = _blurredWallpaper.value
        _blurredWallpaper.value = next
        if (old != null && old !== next && !old.isRecycled) {
            // Delay recycle slightly or let GC collect safely; Compose draw loops hold ImageBitmap snapshots.
        }
    }

    private fun synthesizeAtmosphericBlur(primary: Int, secondary: Int, tertiary: Int, radius: Int): Bitmap {
        val w = 108
        val h = 192
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), primary, tertiary, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.35f, h * 0.35f, w * 0.9f,
                ColorUtils.setAlphaComponent(secondary, 185),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glowPaint)
        return FastStackBlur.blurInPlace(bmp, radius.coerceIn(4, 24))
    }

    private fun regionLuminance(bmp: Bitmap, yStart: Int, yEnd: Int): Float {
        var sum = 0.0
        var count = 0
        val stepX = (bmp.width / 12).coerceAtLeast(1)
        val stepY = ((yEnd - yStart) / 8).coerceAtLeast(1)
        var y = yStart.coerceIn(0, bmp.height - 1)
        while (y < yEnd.coerceAtMost(bmp.height)) {
            var x = 0
            while (x < bmp.width) {
                sum += ColorUtils.calculateLuminance(bmp.getPixel(x, y))
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 0.5f else (sum / count).toFloat()
    }
}
