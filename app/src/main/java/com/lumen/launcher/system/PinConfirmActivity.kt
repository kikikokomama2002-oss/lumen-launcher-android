package com.lumen.launcher.system

import android.content.pm.LauncherApps
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lumen.launcher.LumenApplication
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.usecase.GridPlacementEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Handles system ACTION_CONFIRM_PIN_SHORTCUT requests cleanly and persists pinned shortcuts
 * directly onto the next free home grid cell.
 */
class PinConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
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

        setContent {
            Surface(modifier = Modifier.padding(24.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Add \"$label\" to Lumen Home?")
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { finish() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Cancel") }
                        Button(
                            onClick = {
                                if (request.accept()) {
                                    val shortcut = request.shortcutInfo
                                    if (shortcut != null) {
                                        val container = (application as LumenApplication).container
                                        CoroutineScope(Dispatchers.IO).launch {
                                            val prefs = container.preferencesStore.preferences.first()
                                            val current = container.layoutRepository.homeItemsFlow.first()
                                            val cell = GridPlacementEngine.findFirstAvailableCell(
                                                current, prefs.gridColumns, prefs.gridRows
                                            )
                                            val item = HomeItem.PinnedShortcut(
                                                id = "shortcut_${UUID.randomUUID()}",
                                                pageIndex = cell.pageIndex,
                                                cellX = cell.x,
                                                cellY = cell.y,
                                                packageName = shortcut.`package`,
                                                shortcutId = shortcut.id,
                                                userSerial = 0L,
                                                label = shortcut.shortLabel?.toString() ?: label
                                            )
                                            container.layoutRepository.saveLayout(current + item)
                                        }
                                    }
                                }
                                finish()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Add") }
                    }
                }
            }
        }
    }
}
