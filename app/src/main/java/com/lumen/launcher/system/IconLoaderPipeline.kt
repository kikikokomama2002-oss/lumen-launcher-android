package com.lumen.launcher.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.UserManager
import android.util.LruCache
import androidx.core.graphics.ColorUtils
import com.lumen.launcher.domain.model.IconShape
import com.lumen.launcher.util.IconShapePath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Async icon rendering pipeline with:
 * - LRU memory cache + PNG disk cache
 * - Sculpted inner top-to-bottom sheen and 1dp specular rim highlight
 * - Proper AdaptiveIconDrawable layer rendering clipped to IconShape
 * - Themed monochrome accent mode on a tonal tile
 * - Unified luminous backdrop for legacy non-adaptive icons
 * - ADW / Nova / Apex appfilter.xml icon pack loading
 * - Per-app custom icon URI support
 * - Suspended / disabled greyscale desaturation
 * - Work-profile briefcase badge overlay
 */
class IconLoaderPipeline(private val context: Context) {

    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val diskCacheDir = File(context.cacheDir, "lumen_icons").apply { mkdirs() }

    private val memoryCache = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 10).coerceIn(16_384, 65_536)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val iconPackMaps = ConcurrentHashMap<String, Map<String, String>>()

    fun clearCaches() {
        memoryCache.evictAll()
        diskCacheDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun loadIcon(
        componentName: ComponentName,
        userSerial: Long,
        shape: IconShape,
        iconPackPackage: String?,
        customIconUri: String?,
        isSuspended: Boolean,
        isWorkProfile: Boolean,
        themedMonochrome: Boolean = false,
        showIconFrames: Boolean = false,
        accentArgb: Int = 0xFF1E6EE8.toInt(),
        surfaceTintArgb: Int = 0xFFEAF0F8.toInt(),
        sizePx: Int = 168
    ): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = buildString {
            append(componentName.flattenToShortString())
            append('#').append(userSerial)
            append('#').append(shape.name)
            append('#').append(iconPackPackage ?: "system")
            append('#').append(customIconUri ?: "default")
            append('#').append(if (isSuspended) "susp" else "act")
            append('#').append(if (showIconFrames) "framed" else "unframed")
            append('#').append(if (themedMonochrome) "mono_${accentArgb}_$surfaceTintArgb" else "color")
        }

        memoryCache.get(cacheKey)?.let { if (!it.isRecycled) return@withContext it }

        val diskFile = File(diskCacheDir, "${cacheKey.hashCode()}.png")
        if (diskFile.exists()) {
            val decoded = BitmapFactory.decodeFile(diskFile.absolutePath)
            if (decoded != null) {
                memoryCache.put(cacheKey, decoded)
                return@withContext decoded
            }
        }

        val rendered = renderIconBitmap(
            componentName = componentName,
            userSerial = userSerial,
            shape = shape,
            iconPackPackage = iconPackPackage,
            customIconUri = customIconUri,
            isSuspended = isSuspended,
            isWorkProfile = isWorkProfile,
            themedMonochrome = themedMonochrome,
            showIconFrames = showIconFrames,
            accentArgb = accentArgb,
            surfaceTintArgb = surfaceTintArgb,
            sizePx = sizePx
        )

        memoryCache.put(cacheKey, rendered)
        runCatching {
            FileOutputStream(diskFile).use { out ->
                rendered.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }
        rendered
    }

    private fun renderIconBitmap(
        componentName: ComponentName,
        userSerial: Long,
        shape: IconShape,
        iconPackPackage: String?,
        customIconUri: String?,
        isSuspended: Boolean,
        isWorkProfile: Boolean,
        themedMonochrome: Boolean,
        showIconFrames: Boolean,
        accentArgb: Int,
        surfaceTintArgb: Int,
        sizePx: Int
    ): Bitmap {
        val rawDrawable = loadCustomUriDrawable(customIconUri)
            ?: loadFromIconPack(componentName, iconPackPackage)
            ?: loadSystemActivityDrawable(componentName, userSerial)

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val shapePath = IconShapePath.buildAndroidPath(shape, sizePx.toFloat(), sizePx.toFloat())

        val layer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layer)

        if (themedMonochrome) {
            renderMonochromeTile(layerCanvas, rawDrawable, accentArgb, surfaceTintArgb, sizePx)
        } else if (rawDrawable != null) {
            if (showIconFrames) {
                val frameBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, sizePx.toFloat(),
                        Color.argb(252, 255, 255, 255),
                        Color.argb(248, 240, 244, 250),
                        Shader.TileMode.CLAMP
                    )
                }
                layerCanvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), frameBg)
                val pad = (sizePx * 0.14f).toInt()
                rawDrawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                rawDrawable.draw(layerCanvas)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && rawDrawable is AdaptiveIconDrawable) {
                val inset = (-sizePx * 0.18f).toInt()
                rawDrawable.background?.let { bg ->
                    bg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                    bg.draw(layerCanvas)
                }
                rawDrawable.foreground?.let { fg ->
                    fg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                    fg.draw(layerCanvas)
                }
            } else {
                // Non-adaptive legacy icon over a sculpted luminous tile backdrop
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, 0f, sizePx.toFloat(),
                        Color.argb(250, 248, 250, 253),
                        Color.argb(245, 232, 237, 246),
                        Shader.TileMode.CLAMP
                    )
                }
                layerCanvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), bgPaint)
                val pad = (sizePx * 0.16f).toInt()
                rawDrawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
                rawDrawable.draw(layerCanvas)
            }
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentArgb }
            layerCanvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), fallbackPaint)
        }

        // Sculpted top-to-bottom inner sheen inside tile
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, sizePx.toFloat(),
                intArrayOf(
                    Color.argb(54, 255, 255, 255),
                    Color.TRANSPARENT,
                    Color.argb(34, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        layerCanvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), sheenPaint)

        // Clip to custom superellipse / shape path
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawPath(shapePath, maskPaint)
        maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        if (isSuspended) {
            val cm = ColorMatrix().apply { setSaturation(0.15f) }
            maskPaint.colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(layer, 0f, 0f, maskPaint)
        layer.recycle()

        // Directional top-edge specular rim highlight (24% white fading to transparent)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            shader = LinearGradient(
                0f, 0f, 0f, sizePx.toFloat(),
                Color.argb(72, 255, 255, 255),
                Color.argb(18, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(shapePath, rimPaint)

        if (isWorkProfile) {
            drawWorkBadge(canvas, sizePx)
        }
        return out
    }

    private fun renderMonochromeTile(
        canvas: Canvas,
        rawDrawable: Drawable?,
        accentArgb: Int,
        surfaceTintArgb: Int,
        sizePx: Int
    ) {
        val topTile = ColorUtils.blendARGB(surfaceTintArgb, Color.WHITE, 0.10f)
        val bottomTile = ColorUtils.blendARGB(surfaceTintArgb, accentArgb, 0.14f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, sizePx.toFloat(), topTile, bottomTile, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), bgPaint)

        if (rawDrawable == null) return

        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(accentArgb, PorterDuff.Mode.SRC_IN)
        }
        val monoBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val monoCanvas = Canvas(monoBitmap)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && rawDrawable is AdaptiveIconDrawable && rawDrawable.monochrome != null) {
            val inset = (-sizePx * 0.14f).toInt()
            rawDrawable.monochrome?.let { mono ->
                mono.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                mono.draw(monoCanvas)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && rawDrawable is AdaptiveIconDrawable && rawDrawable.foreground != null) {
            val inset = (-sizePx * 0.14f).toInt()
            rawDrawable.foreground?.let { fg ->
                fg.setBounds(inset, inset, sizePx - inset, sizePx - inset)
                fg.draw(monoCanvas)
            }
        } else {
            val pad = (sizePx * 0.22f).toInt()
            rawDrawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
            rawDrawable.draw(monoCanvas)
        }

        canvas.drawBitmap(monoBitmap, 0f, 0f, fgPaint)
        monoBitmap.recycle()
    }

    private fun drawWorkBadge(canvas: Canvas, sizePx: Int) {
        val badgeRadius = sizePx * 0.16f
        val cx = sizePx - badgeRadius - sizePx * 0.04f
        val cy = sizePx - badgeRadius - sizePx * 0.04f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(45, 0, 0, 0)
        }
        val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 92, 168) }
        canvas.drawCircle(cx, cy, badgeRadius, bg)
        canvas.drawCircle(cx, cy, badgeRadius, stroke)
        val bw = badgeRadius * 0.95f
        val bh = badgeRadius * 0.72f
        canvas.drawRoundRect(
            cx - bw * 0.5f, cy - bh * 0.4f,
            cx + bw * 0.5f, cy + bh * 0.55f,
            3f, 3f, fg
        )
    }

    private fun loadSystemActivityDrawable(componentName: ComponentName, userSerial: Long): Drawable? {
        val user = userManager.getUserForSerialNumber(userSerial) ?: android.os.Process.myUserHandle()
        val list = runCatching { launcherApps.getActivityList(componentName.packageName, user) }.getOrNull()
        val match = list?.find { it.componentName == componentName } ?: list?.firstOrNull()
        return runCatching { match?.getIcon(0) }.getOrNull()
            ?: runCatching { context.packageManager.getActivityIcon(componentName) }.getOrNull()
    }

    private fun loadCustomUriDrawable(uriStr: String?): Drawable? {
        if (uriStr.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriStr)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                Drawable.createFromStream(stream, uriStr)
            }
        }.getOrNull()
    }

    private fun loadFromIconPack(componentName: ComponentName, packPackage: String?): Drawable? {
        if (packPackage.isNullOrBlank()) return null
        val map = iconPackMaps.getOrPut(packPackage) { parseAppFilter(packPackage) }
        val key = "ComponentInfo{${componentName.packageName}/${componentName.className}}"
        val drawableName = map[key] ?: return null
        return runCatching {
            val packRes = context.packageManager.getResourcesForApplication(packPackage)
            val resId = packRes.getIdentifier(drawableName, "drawable", packPackage)
            if (resId != 0) packRes.getDrawable(resId, null) else null
        }.getOrNull()
    }

    private fun parseAppFilter(packPackage: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        runCatching {
            val packRes = context.packageManager.getResourcesForApplication(packPackage)
            val xmlId = packRes.getIdentifier("appfilter", "xml", packPackage)
            if (xmlId != 0) {
                val parser = packRes.getXml(xmlId)
                collectAppFilterEntries(parser, result)
            } else {
                packRes.assets.open("appfilter.xml").use { input ->
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(input, "UTF-8")
                    collectAppFilterEntries(parser, result)
                }
            }
        }
        return result
    }

    private fun collectAppFilterEntries(parser: XmlPullParser, out: MutableMap<String, String>) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    out[component] = drawable
                }
            }
            event = parser.next()
        }
    }
}
