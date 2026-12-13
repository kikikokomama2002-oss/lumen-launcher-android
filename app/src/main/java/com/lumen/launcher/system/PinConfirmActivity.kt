package com.lumen.launcher.system

import android.appwidget.AppWidgetManager
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.LumenApplication
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.usecase.GridPlacementEngine
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Handles system ACTION_CONFIRM_PIN_SHORTCUT & ACTION_CONFIRM_PIN_APPWIDGET requests
 * with frosted-glass Lumen styling and deterministic persistence prior to finishing.
 */
class PinConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
        val userManager = getSystemService(USER_SERVICE) as UserManager
        val request = launcherApps.getPinItemRequest(intent)
        if (request == null || !request.isValid) {
            finish()
            return
        }

        val label = when (request.requestType) {
            LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT ->
                request.shortcutInfo?.shortLabel?.toString() ?: "Shortcut"
            LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET ->
                request.getAppWidgetProviderInfo(this)?.loadLabel(packageManager) ?: "Widget"
            else -> "Item"
        }

        val container = (application as LumenApplication).container

        setContent {
            val prefs by container.preferencesStore.preferences.collectAsState(
                initial = com.lumen.launcher.domain.model.LauncherPreferences()
            )
            val palette by container.wallpaperThemeEngine.palette.collectAsState()
            val blurred by container.wallpaperThemeEngine.blurredWallpaper.collectAsState()
            val scope = rememberCoroutineScope()

            LumenTheme(
                palette = palette,
                preferences = prefs,
                blurredWallpaper = blurred,
                grainTile = container.wallpaperThemeEngine.grainTile,
                reducedMotion = false
            ) {
                val colors = LumenTheme.colors
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(
                        shape = LumenShapes.Sheet,
                        dense = true,
                        elevationLevel = LumenElevation.Dialog,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Add \"$label\" to Lumen Home?",
                                color = colors.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (request.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET) {
                                    "Places this widget on the next available space on your home grid."
                                } else {
                                    "Creates a pinned shortcut directly on your home grid."
                                },
                                color = colors.onSurfaceMuted,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SpringButton(
                                    text = "Cancel",
                                    onClick = { finish() },
                                    primary = false,
                                    modifier = Modifier.weight(1f)
                                )
                                SpringButton(
                                    text = "Add",
                                    onClick = {
                                        scope.launch {
                                            val failure = runCatching {
                                                withContext(Dispatchers.IO) {
                                                    persistPinRequest(request, userManager, label, container)
                                                }
                                            }.exceptionOrNull()
                                            if (failure != null) {
                                                Toast.makeText(
                                                    this@PinConfirmActivity,
                                                    "Could not add item to Lumen Home",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                            finish()
                                        }
                                    },
                                    primary = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun persistPinRequest(
        request: LauncherApps.PinItemRequest,
        userManager: UserManager,
        label: String,
        container: com.lumen.launcher.LumenAppContainer
    ) {
        val prefs = container.preferencesStore.preferences.first()
        val current = container.layoutRepository.homeItemsFlow.first()
        require(!prefs.lockHomeLayout) { "Home screen layout is locked" }
        require(prefs.gridColumns > 0 && prefs.gridRows > 0) { "Invalid home grid" }

        when (request.requestType) {
            LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> {
                if (!request.accept()) return
                val shortcut = request.shortcutInfo ?: return
                val serial = runCatching { userManager.getSerialNumberForUser(shortcut.userHandle) }.getOrDefault(0L)
                val cell = GridPlacementEngine.findFirstAvailableCell(current, prefs.gridColumns, prefs.gridRows)
                val item = HomeItem.PinnedShortcut(
                    id = "shortcut_${UUID.randomUUID()}",
                    pageIndex = cell.pageIndex,
                    cellX = cell.x,
                    cellY = cell.y,
                    packageName = shortcut.`package`,
                    shortcutId = shortcut.id,
                    userSerial = serial,
                    label = shortcut.shortLabel?.toString() ?: label
                )
                container.layoutRepository.saveLayout(current + item)
            }
            LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> {
                val info = request.getAppWidgetProviderInfo(this) ?: return
                val spanX = ((info.minWidth + 30) / 70).coerceIn(1, prefs.gridColumns)
                val spanY = ((info.minHeight + 30) / 70).coerceIn(1, prefs.gridRows)
                val cell = GridPlacementEngine.findFirstAvailableCell(
                    current, prefs.gridColumns, prefs.gridRows, spanX, spanY
                )
                val widgetId = container.appWidgetHost.allocateAppWidgetId()
                try {
                    val extras = Bundle().apply {
                        putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                    if (!request.accept(extras)) {
                        container.appWidgetHost.deleteAppWidgetId(widgetId)
                        return
                    }

                    val item = HomeItem.Widget(
                        id = "widget_${UUID.randomUUID()}",
                        pageIndex = cell.pageIndex,
                        cellX = cell.x,
                        cellY = cell.y,
                        spanX = spanX,
                        spanY = spanY,
                        appWidgetId = widgetId,
                        providerComponent = info.provider.flattenToString()
                    )
                    container.layoutRepository.saveLayout(current + item)
                } catch (error: Throwable) {
                    runCatching { container.appWidgetHost.deleteAppWidgetId(widgetId) }
                    throw error
                }
            }
        }
    }
}
