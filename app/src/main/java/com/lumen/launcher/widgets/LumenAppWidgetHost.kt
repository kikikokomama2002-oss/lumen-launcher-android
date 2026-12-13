package com.lumen.launcher.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GroupedWidgetProvider(
    val packageName: String,
    val appLabel: String,
    val providers: List<WidgetProviderDescriptor>
)

data class WidgetProviderDescriptor(
    val info: AppWidgetProviderInfo,
    val label: String,
    val minSpanX: Int,
    val minSpanY: Int,
    val preview: Drawable?
)

class LumenAppWidgetHost(private val context: Context) : AppWidgetHost(context, HOST_ID) {

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)

    fun safeStartListening() {
        runCatching { startListening() }
    }

    fun safeStopListening() {
        runCatching { stopListening() }
    }

    fun safeCreateView(appWidgetId: Int): AppWidgetHostView? {
        return runCatching {
            val info = appWidgetManager.getAppWidgetInfo(appWidgetId) ?: return null
            createView(context, appWidgetId, info)
        }.getOrNull()
    }

    fun canBindOrRequest(appWidgetId: Int, provider: AppWidgetProviderInfo): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider.provider)
        }.getOrDefault(false)
    }

    suspend fun loadGroupedProviders(gridColumns: Int, gridRows: Int): List<GroupedWidgetProvider> =
        withContext(Dispatchers.IO) {
            if (gridColumns <= 0 || gridRows <= 0) return@withContext emptyList()
            val pm = context.packageManager
            val providers = runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())
            val density = DisplayMetrics.DENSITY_DEFAULT

            val grouped = linkedMapOf<String, MutableList<WidgetProviderDescriptor>>()
            val appLabels = mutableMapOf<String, String>()

            for (info in providers) {
                val pkg = info.provider.packageName
                if (!appLabels.containsKey(pkg)) {
                    val appLabel = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    appLabels[pkg] = appLabel
                }

                val spanX = ((info.minWidth + 30) / 70).coerceIn(1, gridColumns)
                val spanY = ((info.minHeight + 30) / 70).coerceIn(1, gridRows)
                val preview = runCatching {
                    info.loadPreviewImage(context, density) ?: info.loadIcon(context, density)
                }.getOrNull()

                grouped.getOrPut(pkg) { mutableListOf() }.add(
                    WidgetProviderDescriptor(
                        info = info,
                        label = info.loadLabel(pm),
                        minSpanX = spanX,
                        minSpanY = spanY,
                        preview = preview
                    )
                )
            }

            grouped.entries
                .map { (pkg, list) ->
                    GroupedWidgetProvider(
                        packageName = pkg,
                        appLabel = appLabels[pkg] ?: pkg,
                        providers = list.sortedBy { it.label }
                    )
                }
                .sortedBy { it.appLabel.lowercase() }
        }

    companion object {
        const val HOST_ID = 0x4C554D // "LUM"
    }
}
