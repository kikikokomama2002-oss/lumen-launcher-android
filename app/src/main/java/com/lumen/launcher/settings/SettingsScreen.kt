package com.lumen.launcher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.BuildConfig
import com.lumen.launcher.domain.model.AccentSource
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.DrawerStyle
import com.lumen.launcher.domain.model.GestureAction
import com.lumen.launcher.domain.model.IconShape
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.ThemeMode
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMonoFamily
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.IconShapePath

private val CUSTOM_ACCENT_SWATCHES = listOf(
    0xFF4B6D9B.toInt(),
    0xFF2D8A78.toInt(),
    0xFFC27A48.toInt(),
    0xFF7D5EA8.toInt(),
    0xFFB8546A.toInt()
)

@Composable
fun SettingsScreen(
    preferences: LauncherPreferences,
    hiddenOrLockedApps: List<AppEntry>,
    installedIconPacks: List<Pair<String, String>>,
    isDefaultLauncher: Boolean,
    onUpdatePrefs: ((LauncherPreferences) -> LauncherPreferences) -> Unit,
    onUnhideApp: (AppEntry) -> Unit,
    onUnlockApp: (AppEntry) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetLayout: () -> Unit,
    onMakeDefaultLauncher: () -> Unit,
    onClose: () -> Unit
) {
    val colors = LumenTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (colors.isAmoled) Color.Black else colors.surfaceElevated.copy(alpha = 0.94f))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .border(0.75.dp, colors.hairlineStroke, CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    LumenVectors.BackArrow(colors.onSurface, 18.dp)
                }
                Text(
                    text = "Lumen Settings",
                    color = colors.onSurface,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Default Home Banner
                item {
                    GlassCard(
                        shape = LumenShapes.Card,
                        elevationLevel = LumenElevation.Card,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = if (isDefaultLauncher) "Default Home active" else "Set as default home",
                                    color = colors.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isDefaultLauncher) "Home button & app shortcuts active" else "Tap to choose Lumen in system Home role",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 12.5.sp
                                )
                            }
                            SpringButton(
                                text = if (isDefaultLauncher) "Change" else "Set as default home",
                                onClick = onMakeDefaultLauncher,
                                primary = !isDefaultLauncher
                            )
                        }
                    }
                }

                // Appearance & Dynamic Theme
                item {
                    SettingsSection("Appearance & Glass") {
                        Text("Theme Mode", color = colors.onSurfaceMuted, fontSize = 12.5.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ThemeMode.entries) { mode ->
                                SegmentedOption(
                                    label = mode.label,
                                    selected = preferences.themeMode == mode,
                                    onClick = { onUpdatePrefs { it.copy(themeMode = mode) } }
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text("Accent Palette", color = colors.onSurfaceMuted, fontSize = 12.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentSource.entries.forEach { src ->
                                SegmentedOption(
                                    label = src.label,
                                    selected = preferences.accentSource == src,
                                    onClick = { onUpdatePrefs { it.copy(accentSource = src) } }
                                )
                            }
                        }

                        if (preferences.accentSource == AccentSource.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                                CUSTOM_ACCENT_SWATCHES.forEach { argb ->
                                    val selected = preferences.customAccentArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .then(
                                                if (selected) Modifier.border(2.5.dp, colors.onSurface, CircleShape)
                                                else Modifier
                                            )
                                            .clickable { onUpdatePrefs { it.copy(customAccentArgb = argb) } }
                                    )
                                }
                            }
                        }

                        LabeledSlider(
                            title = "Frosted Blur Strength",
                            valueText = "${(preferences.blurStrength * 100).toInt()}%",
                            value = preferences.blurStrength,
                            range = 0f..1f,
                            onChange = { v -> onUpdatePrefs { it.copy(blurStrength = v) } }
                        )
                        LabeledSlider(
                            title = "Spring Animation Speed",
                            valueText = "${String.format(java.util.Locale.US, "%.1fx", preferences.animationSpeed)}",
                            value = preferences.animationSpeed,
                            range = 0.5f..1.5f,
                            onChange = { v -> onUpdatePrefs { it.copy(animationSpeed = v) } }
                        )
                    }
                }

                // Icons & Grid
                item {
                    SettingsSection("Grid, Dock & Icons") {
                        Text("Icon Shape", color = colors.onSurfaceMuted, fontSize = 12.5.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(IconShape.entries) { shape ->
                                val selected = preferences.iconShape == shape
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) colors.accentSoft else colors.onSurface.copy(alpha = 0.05f))
                                        .clickable { onUpdatePrefs { it.copy(iconShape = shape) } }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(IconShapePath.toComposeShape(shape))
                                            .background(if (selected) colors.accent else colors.onSurfaceMuted.copy(alpha = 0.45f))
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(shape.label, color = colors.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        LabeledSlider(
                            title = "Home Columns",
                            valueText = "${preferences.gridColumns}",
                            value = preferences.gridColumns.toFloat(),
                            range = 4f..6f,
                            steps = 1,
                            onChange = { v -> onUpdatePrefs { it.copy(gridColumns = v.toInt()) } }
                        )
                        LabeledSlider(
                            title = "Home Rows",
                            valueText = "${preferences.gridRows}",
                            value = preferences.gridRows.toFloat(),
                            range = 5f..7f,
                            steps = 1,
                            onChange = { v -> onUpdatePrefs { it.copy(gridRows = v.toInt()) } }
                        )
                        LabeledSlider(
                            title = "Dock App Slots",
                            valueText = "${preferences.dockCount}",
                            value = preferences.dockCount.toFloat(),
                            range = 3f..6f,
                            steps = 2,
                            onChange = { v -> onUpdatePrefs { it.copy(dockCount = v.toInt()) } }
                        )
                        LabeledSlider(
                            title = "Icon Size",
                            valueText = "${(preferences.iconScale * 100).toInt()}%",
                            value = preferences.iconScale,
                            range = 0.8f..1.25f,
                            onChange = { v -> onUpdatePrefs { it.copy(iconScale = v) } }
                        )

                        SettingToggleRow("Themed Monochrome Icons", preferences.themedMonochromeIcons) { on ->
                            onUpdatePrefs { it.copy(themedMonochromeIcons = on) }
                        }
                        SettingToggleRow("Home Screen Labels", preferences.showHomeLabels) { on ->
                            onUpdatePrefs { it.copy(showHomeLabels = on) }
                        }
                        SettingToggleRow("App Drawer Labels", preferences.showDrawerLabels) { on ->
                            onUpdatePrefs { it.copy(showDrawerLabels = on) }
                        }
                        SettingToggleRow("Notification Badges", preferences.showNotificationBadges) { on ->
                            onUpdatePrefs { it.copy(showNotificationBadges = on) }
                        }
                        SettingToggleRow("Show Badge Counts", preferences.showBadgeCounts) { on ->
                            onUpdatePrefs { it.copy(showBadgeCounts = on) }
                        }
                        SettingToggleRow("Tactile Haptic Feedback", preferences.hapticsEnabled) { on ->
                            onUpdatePrefs { it.copy(hapticsEnabled = on) }
                        }
                        SettingToggleRow("Gyroscope Wallpaper Parallax", preferences.gyroParallaxEnabled) { on ->
                            onUpdatePrefs { it.copy(gyroParallaxEnabled = on) }
                        }

                        Text("Drawer Style", color = colors.onSurfaceMuted, fontSize = 12.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DrawerStyle.entries.forEach { ds ->
                                SegmentedOption(
                                    label = ds.label,
                                    selected = preferences.drawerStyle == ds,
                                    onClick = { onUpdatePrefs { it.copy(drawerStyle = ds) } }
                                )
                            }
                        }

                        if (installedIconPacks.isNotEmpty()) {
                            Text("Icon Pack (ADW / Nova)", color = colors.onSurfaceMuted, fontSize = 12.5.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    SegmentedOption(
                                        label = "System Adaptive",
                                        selected = preferences.iconPackPackage == null,
                                        onClick = { onUpdatePrefs { it.copy(iconPackPackage = null) } }
                                    )
                                }
                                items(installedIconPacks, key = { it.first }) { (pkg, name) ->
                                    SegmentedOption(
                                        label = name,
                                        selected = preferences.iconPackPackage == pkg,
                                        onClick = { onUpdatePrefs { it.copy(iconPackPackage = pkg) } }
                                    )
                                }
                            }
                        }
                    }
                }

                // Gestures
                item {
                    SettingsSection("Gestures") {
                        GestureSelector("Swipe Up", preferences.swipeUpGesture) { act ->
                            onUpdatePrefs { it.copy(swipeUpGesture = act) }
                        }
                        GestureSelector("Swipe Down", preferences.swipeDownGesture) { act ->
                            onUpdatePrefs { it.copy(swipeDownGesture = act) }
                        }
                        GestureSelector("Double Tap", preferences.doubleTapGesture) { act ->
                            onUpdatePrefs { it.copy(doubleTapGesture = act) }
                        }
                        GestureSelector("Pinch Home", preferences.pinchGesture) { act ->
                            onUpdatePrefs { it.copy(pinchGesture = act) }
                        }
                    }
                }

                // Hidden & Locked Apps
                if (hiddenOrLockedApps.isNotEmpty()) {
                    item {
                        SettingsSection("Hidden & Locked Apps") {
                            hiddenOrLockedApps.forEach { app ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(app.displayLabel, color = colors.onSurface, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (app.isHidden) {
                                            SegmentedOption("Unhide", false) { onUnhideApp(app) }
                                        }
                                        if (app.isLocked) {
                                            SegmentedOption("Unlock", false) { onUnlockApp(app) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Backup & Reset
                item {
                    SettingsSection("Backup, Restore & About") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            SpringButton("Export JSON", onExportBackup, primary = false, modifier = Modifier.weight(1f))
                            SpringButton("Import JSON", onImportBackup, primary = false, modifier = Modifier.weight(1f))
                        }
                        SpringButton("Reset Home Layout", onResetLayout, primary = false, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Lumen Launcher ${BuildConfig.VERSION_NAME} · Target API 29–34 · Zero telemetry",
                            color = colors.onSurfaceMuted,
                            fontFamily = LumenMonoFamily,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    val colors = LumenTheme.colors
    GlassCard(
        shape = LumenShapes.Card,
        elevationLevel = LumenElevation.Card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SegmentedOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LumenTheme.colors
    Box(
        modifier = Modifier
            .clip(LumenShapes.Control)
            .background(if (selected) colors.accent else colors.onSurface.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else colors.onSurface,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit
) {
    val colors = LumenTheme.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = colors.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = colors.accent, fontFamily = LumenMonoFamily, fontSize = 12.5.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
        )
    }
}

@Composable
private fun SettingToggleRow(title: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = LumenTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = colors.onSurface, fontSize = 14.sp)
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent)
        )
    }
}

@Composable
private fun GestureSelector(
    label: String,
    current: GestureAction,
    onSelect: (GestureAction) -> Unit
) {
    val colors = LumenTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$label · ${current.label}", color = colors.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(GestureAction.entries) { action ->
                SegmentedOption(
                    label = action.label,
                    selected = action == current,
                    onClick = { onSelect(action) }
                )
            }
        }
    }
}
