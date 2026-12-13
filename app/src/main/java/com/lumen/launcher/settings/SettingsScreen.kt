package com.lumen.launcher.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.BuildConfig
import com.lumen.launcher.domain.model.AccentSource
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.DrawerLayoutMode
import com.lumen.launcher.domain.model.DrawerSortMode
import com.lumen.launcher.domain.model.IconShape
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.ThemeMode
import com.lumen.launcher.domain.model.TopSearchBarMode
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenMonoFamily
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.IconShapePath
import com.lumen.launcher.util.LumenHaptic

private val HOME_GRID_PRESETS = listOf(4 to 5, 4 to 6, 5 to 5, 5 to 6, 6 to 6)
private val APPS_GRID_PRESETS = listOf(4 to 5, 4 to 6, 5 to 5, 5 to 6)

private val CUSTOM_ACCENT_SWATCHES = listOf(
    0xFF1E6EE8.toInt(),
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
    onOpenWallpaperPicker: () -> Unit = {},
    onClose: () -> Unit
) {
    val colors = LumenTheme.colors
    val listState = rememberLazyListState()
    val collapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 72
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (colors.isAmoled) Color.Black else colors.surfaceElevated)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // One UI collapsing top toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0xFF2C2C2E) else Color.White)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    LumenVectors.BackArrow(colors.onSurface, 18.dp)
                }
                if (collapsed) {
                    Text(
                        text = "Home screen settings",
                        color = colors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Large One UI title block inside scroll container
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = "Home screen settings",
                            color = colors.onSurface,
                            fontSize = 30.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.7).sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Customize your One UI-inspired Lumen Home, Apps screen & badges",
                            color = colors.onSurfaceMuted,
                            fontSize = 13.sp
                        )
                    }
                }

                // Group 1: Grids & Layout
                item {
                    OneUiGroupCard("Layout & Apps screen") {
                        Text("Home screen layout", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HOME_GRID_PRESETS) { (cols, rows) ->
                                val selected = preferences.gridColumns == cols && preferences.gridRows == rows
                                OneUiChip("${cols}×$rows", selected) {
                                    onUpdatePrefs { it.copy(gridColumns = cols, gridRows = rows) }
                                }
                            }
                        }

                        OneUiDivider()
                        Text("Apps screen grid", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(APPS_GRID_PRESETS) { (cols, rows) ->
                                val selected = preferences.drawerGridColumns == cols && preferences.drawerGridRows == rows
                                OneUiChip("${cols}×$rows", selected) {
                                    onUpdatePrefs { it.copy(drawerGridColumns = cols, drawerGridRows = rows) }
                                }
                            }
                        }

                        OneUiDivider()
                        Text("Apps screen layout", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DrawerLayoutMode.entries.forEach { mode ->
                                OneUiChip(mode.label, preferences.drawerLayoutMode == mode) {
                                    onUpdatePrefs { it.copy(drawerLayoutMode = mode) }
                                }
                            }
                        }

                        OneUiDivider()
                        Text("Apps sort order", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DrawerSortMode.entries.forEach { sortMode ->
                                OneUiChip(sortMode.label, preferences.drawerSortMode == sortMode) {
                                    onUpdatePrefs { it.copy(drawerSortMode = sortMode) }
                                }
                            }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Show Apps screen button",
                            subtitle = "Add an Apps button on the right side of the dock",
                            checked = preferences.showAppsButton
                        ) { on ->
                            onUpdatePrefs { it.copy(showAppsButton = on) }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Add new apps to Home screen",
                            subtitle = "Automatically place newly installed apps on Home",
                            checked = preferences.autoAddNewAppsToHome
                        ) { on ->
                            onUpdatePrefs { it.copy(autoAddNewAppsToHome = on) }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Lock Home screen layout",
                            subtitle = "Prevent items from being moved or removed",
                            checked = preferences.lockHomeLayout
                        ) { on ->
                            onUpdatePrefs { it.copy(lockHomeLayout = on) }
                        }
                    }
                }

                // Group 2: Icons, Frames & Badges
                item {
                    OneUiGroupCard("Icons & notification badges") {
                        Text("Icon shape", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(IconShape.entries) { shape ->
                                val selected = preferences.iconShape == shape
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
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

                        OneUiSlider(
                            title = "Icon size",
                            valueText = "${(preferences.iconScale * 100).toInt()}%",
                            value = preferences.iconScale,
                            range = 0.8f..1.25f,
                            onChange = { v -> onUpdatePrefs { it.copy(iconScale = v) } }
                        )

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Show icons in frames",
                            subtitle = "Place every icon inside a uniform rounded tile",
                            checked = preferences.showIconFrames
                        ) { on ->
                            onUpdatePrefs { it.copy(showIconFrames = on) }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Themed monochrome icons",
                            subtitle = "Tint icon symbols with your dynamic accent",
                            checked = preferences.themedMonochromeIcons
                        ) { on ->
                            onUpdatePrefs { it.copy(themedMonochromeIcons = on) }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Show app icon labels",
                            subtitle = "Display app titles under icons on Home & Apps",
                            checked = preferences.showHomeLabels
                        ) { on ->
                            onUpdatePrefs { it.copy(showHomeLabels = on, showDrawerLabels = on) }
                        }

                        OneUiDivider()
                        Text("App icon badges", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OneUiChip(
                                "Number",
                                preferences.showNotificationBadges && preferences.showBadgeCounts
                            ) {
                                onUpdatePrefs { it.copy(showNotificationBadges = true, showBadgeCounts = true) }
                            }
                            OneUiChip(
                                "Dot",
                                preferences.showNotificationBadges && !preferences.showBadgeCounts
                            ) {
                                onUpdatePrefs { it.copy(showNotificationBadges = true, showBadgeCounts = false) }
                            }
                            OneUiChip(
                                "Off",
                                !preferences.showNotificationBadges
                            ) {
                                onUpdatePrefs { it.copy(showNotificationBadges = false) }
                            }
                        }
                    }
                }

                // Group 3: Gestures & Search Bar
                item {
                    OneUiGroupCard("Gestures & top search bar") {
                        Text("Top search bar", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TopSearchBarMode.entries) { mode ->
                                OneUiChip(mode.label, preferences.topSearchBarMode == mode) {
                                    onUpdatePrefs { it.copy(topSearchBarMode = mode) }
                                }
                            }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Swipe down for notification panel",
                            subtitle = "Off lets you swipe up or down to open Apps",
                            checked = preferences.swipeDownForNotifications
                        ) { on ->
                            onUpdatePrefs { it.copy(swipeDownForNotifications = on) }
                        }

                        OneUiDivider()
                        OneUiToggleRow(
                            title = "Tactile haptic feedback",
                            subtitle = "Gentle tick on long-press, scrubber & folder color",
                            checked = preferences.hapticsEnabled
                        ) { on ->
                            onUpdatePrefs { it.copy(hapticsEnabled = on) }
                        }
                    }
                }

                // Group 4: Theme, Palette & Wallpapers
                item {
                    OneUiGroupCard("Theme & wallpaper") {
                        Text("Theme mode", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ThemeMode.entries) { mode ->
                                OneUiChip(mode.label, preferences.themeMode == mode) {
                                    onUpdatePrefs { it.copy(themeMode = mode) }
                                }
                            }
                        }

                        OneUiDivider()
                        Text("Accent palette", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentSource.entries.forEach { src ->
                                OneUiChip(src.label, preferences.accentSource == src) {
                                    onUpdatePrefs { it.copy(accentSource = src) }
                                }
                            }
                        }

                        if (preferences.accentSource == AccentSource.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                                CUSTOM_ACCENT_SWATCHES.forEach { argb ->
                                    val selected = preferences.customAccentArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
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

                        OneUiSlider(
                            title = "Dock blur strength",
                            valueText = "${(preferences.blurStrength * 100).toInt()}%",
                            value = preferences.blurStrength,
                            range = 0f..1f,
                            onChange = { v -> onUpdatePrefs { it.copy(blurStrength = v) } }
                        )

                        SpringButton(
                            text = "Wallpapers & gallery",
                            onClick = onOpenWallpaperPicker,
                            primary = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Group 5: Hidden & Locked Apps
                if (hiddenOrLockedApps.isNotEmpty()) {
                    item {
                        OneUiGroupCard("Hide apps & privacy") {
                            hiddenOrLockedApps.forEach { app ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(app.displayLabel, color = colors.onSurface, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (app.isHidden) OneUiChip("Unhide", false) { onUnhideApp(app) }
                                        if (app.isLocked) OneUiChip("Unlock", false) { onUnlockApp(app) }
                                    }
                                }
                            }
                        }
                    }
                }

                if (installedIconPacks.isNotEmpty()) {
                    item {
                        OneUiGroupCard("Icon packs") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    OneUiChip("Default", preferences.iconPackPackage == null) {
                                        onUpdatePrefs { it.copy(iconPackPackage = null) }
                                    }
                                }
                                items(installedIconPacks, key = { it.first }) { (pkg, name) ->
                                    OneUiChip(name, preferences.iconPackPackage == pkg) {
                                        onUpdatePrefs { it.copy(iconPackPackage = pkg) }
                                    }
                                }
                            }
                        }
                    }
                }

                // Group 6: Default Home, Backup & About Home screen
                item {
                    OneUiGroupCard("Default home, backup & about") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = if (isDefaultLauncher) "Default home active" else "Set as default home",
                                    color = colors.onSurface,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (isDefaultLauncher) "Home button & shortcuts active" else "Choose Lumen in system Home role",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 12.sp
                                )
                            }
                            SpringButton(
                                text = if (isDefaultLauncher) "Change" else "Set default",
                                onClick = onMakeDefaultLauncher,
                                primary = !isDefaultLauncher
                            )
                        }

                        OneUiDivider()
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            SpringButton("Export JSON", onExportBackup, primary = false, modifier = Modifier.weight(1f))
                            SpringButton("Import JSON", onImportBackup, primary = false, modifier = Modifier.weight(1f))
                        }
                        SpringButton("Reset Home layout", onResetLayout, primary = false, modifier = Modifier.fillMaxWidth())

                        OneUiDivider()
                        Text(
                            text = "About Home screen · Lumen ${BuildConfig.VERSION_NAME} (API 29–34)",
                            color = colors.onSurfaceMuted,
                            fontFamily = LumenMonoFamily,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun OneUiGroupCard(title: String, content: @Composable () -> Unit) {
    val colors = LumenTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = colors.onSurfaceMuted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 2.dp,
                    shape = LumenShapes.Card,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.06f)
                )
                .clip(LumenShapes.Card)
                .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun OneUiDivider() {
    val colors = LumenTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(colors.hairlineStroke)
    )
}

@Composable
private fun OneUiChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LumenTheme.colors
    Box(
        modifier = Modifier
            .clip(LumenShapes.Control)
            .background(if (selected) colors.accent else colors.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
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
private fun OneUiSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val colors = LumenTheme.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = colors.accent, fontFamily = LumenMonoFamily, fontSize = 12.5.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
        )
    }
}

@Composable
private fun OneUiToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val colors = LumenTheme.colors
    val view = LocalView.current
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = LumenMotion.snappy(speed, reducedMotion),
        label = "oneUiSwitchThumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.onSurface.copy(alpha = 0.22f),
        animationSpec = LumenMotion.snappy(speed, reducedMotion),
        label = "oneUiSwitchTrack"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                HapticController.perform(view, LumenHaptic.TICK)
                onToggle(!checked)
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.onSurfaceMuted, fontSize = 12.sp)
        }
        Box(
            modifier = Modifier
                .size(width = 46.dp, height = 26.dp)
                .clip(CircleShape)
                .background(trackColor),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}
