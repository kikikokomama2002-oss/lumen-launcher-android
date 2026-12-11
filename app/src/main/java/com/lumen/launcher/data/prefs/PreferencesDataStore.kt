package com.lumen.launcher.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lumen.launcher.domain.model.AccentSource
import com.lumen.launcher.domain.model.DrawerStyle
import com.lumen.launcher.domain.model.GestureAction
import com.lumen.launcher.domain.model.IconShape
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lumenDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumen_prefs")

class PreferencesDataStore(private val context: Context) {

    private object Keys {
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val DOCK_COUNT = intPreferencesKey("dock_count")
        val ICON_SCALE = floatPreferencesKey("icon_scale")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val THEMED_MONOCHROME = booleanPreferencesKey("themed_monochrome_icons")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val SHOW_DRAWER_LABELS = booleanPreferencesKey("show_drawer_labels")
        val DRAWER_STYLE = stringPreferencesKey("drawer_style")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_SOURCE = stringPreferencesKey("accent_source")
        val CUSTOM_ACCENT = intPreferencesKey("custom_accent")
        val BLUR_STRENGTH = floatPreferencesKey("blur_strength")
        val ANIM_SPEED = floatPreferencesKey("anim_speed")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val GYRO_PARALLAX = booleanPreferencesKey("gyro_parallax")
        val SHOW_BADGES = booleanPreferencesKey("show_badges")
        val SHOW_BADGE_COUNTS = booleanPreferencesKey("show_badge_counts")
        val GESTURE_SWIPE_UP = stringPreferencesKey("gesture_swipe_up")
        val GESTURE_SWIPE_DOWN = stringPreferencesKey("gesture_swipe_down")
        val GESTURE_DOUBLE_TAP = stringPreferencesKey("gesture_double_tap")
        val GESTURE_PINCH = stringPreferencesKey("gesture_pinch")
        val GESTURE_TWO_FINGER_UP = stringPreferencesKey("gesture_two_finger_up")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferences: Flow<LauncherPreferences> = context.lumenDataStore.data.map { prefs ->
        LauncherPreferences(
            gridColumns = prefs[Keys.GRID_COLUMNS] ?: 5,
            gridRows = prefs[Keys.GRID_ROWS] ?: 6,
            dockCount = prefs[Keys.DOCK_COUNT] ?: 5,
            iconScale = prefs[Keys.ICON_SCALE] ?: 1.0f,
            iconShape = prefs[Keys.ICON_SHAPE]?.let { runCatching { IconShape.valueOf(it) }.getOrNull() } ?: IconShape.SQUIRCLE,
            themedMonochromeIcons = prefs[Keys.THEMED_MONOCHROME] ?: false,
            iconPackPackage = prefs[Keys.ICON_PACK]?.takeIf { it.isNotBlank() },
            showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            showDrawerLabels = prefs[Keys.SHOW_DRAWER_LABELS] ?: true,
            drawerStyle = prefs[Keys.DRAWER_STYLE]?.let { runCatching { DrawerStyle.valueOf(it) }.getOrNull() } ?: DrawerStyle.VERTICAL_GRID,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.AUTO,
            accentSource = prefs[Keys.ACCENT_SOURCE]?.let { runCatching { AccentSource.valueOf(it) }.getOrNull() } ?: AccentSource.WALLPAPER,
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT] ?: 0xFF4B6D9B.toInt(),
            blurStrength = prefs[Keys.BLUR_STRENGTH] ?: 0.78f,
            animationSpeed = prefs[Keys.ANIM_SPEED] ?: 1.0f,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            gyroParallaxEnabled = prefs[Keys.GYRO_PARALLAX] ?: false,
            showNotificationBadges = prefs[Keys.SHOW_BADGES] ?: true,
            showBadgeCounts = prefs[Keys.SHOW_BADGE_COUNTS] ?: true,
            swipeUpGesture = prefs[Keys.GESTURE_SWIPE_UP]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.OPEN_DRAWER,
            swipeDownGesture = prefs[Keys.GESTURE_SWIPE_DOWN]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.OPEN_NOTIFICATIONS,
            doubleTapGesture = prefs[Keys.GESTURE_DOUBLE_TAP]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.LOCK_SCREEN,
            pinchGesture = prefs[Keys.GESTURE_PINCH]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.EDIT_MODE,
            twoFingerSwipeUpGesture = prefs[Keys.GESTURE_TWO_FINGER_UP]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.OPEN_SEARCH,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun update(transform: (LauncherPreferences) -> LauncherPreferences) {
        context.lumenDataStore.edit { prefs ->
            val current = LauncherPreferences(
                gridColumns = prefs[Keys.GRID_COLUMNS] ?: 5,
                gridRows = prefs[Keys.GRID_ROWS] ?: 6,
                dockCount = prefs[Keys.DOCK_COUNT] ?: 5,
                iconScale = prefs[Keys.ICON_SCALE] ?: 1.0f,
                iconShape = prefs[Keys.ICON_SHAPE]?.let { runCatching { IconShape.valueOf(it) }.getOrNull() } ?: IconShape.SQUIRCLE,
                themedMonochromeIcons = prefs[Keys.THEMED_MONOCHROME] ?: false,
                iconPackPackage = prefs[Keys.ICON_PACK]?.takeIf { it.isNotBlank() },
                showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: true,
                showDrawerLabels = prefs[Keys.SHOW_DRAWER_LABELS] ?: true,
                drawerStyle = prefs[Keys.DRAWER_STYLE]?.let { runCatching { DrawerStyle.valueOf(it) }.getOrNull() } ?: DrawerStyle.VERTICAL_GRID,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.AUTO,
                accentSource = prefs[Keys.ACCENT_SOURCE]?.let { runCatching { AccentSource.valueOf(it) }.getOrNull() } ?: AccentSource.WALLPAPER,
                customAccentArgb = prefs[Keys.CUSTOM_ACCENT] ?: 0xFF4B6D9B.toInt(),
                blurStrength = prefs[Keys.BLUR_STRENGTH] ?: 0.78f,
                animationSpeed = prefs[Keys.ANIM_SPEED] ?: 1.0f,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                gyroParallaxEnabled = prefs[Keys.GYRO_PARALLAX] ?: false,
                showNotificationBadges = prefs[Keys.SHOW_BADGES] ?: true,
                showBadgeCounts = prefs[Keys.SHOW_BADGE_COUNTS] ?: true,
                swipeUpGesture = prefs[Keys.GESTURE_SWIPE_UP]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.OPEN_DRAWER,
                swipeDownGesture = prefs[Keys.GESTURE_SWIPE_DOWN]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.OPEN_NOTIFICATIONS,
                doubleTapGesture = prefs[Keys.GESTURE_DOUBLE_TAP]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.LOCK_SCREEN,
                pinchGesture = prefs[Keys.GESTURE_PINCH]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.EDIT_MODE,
                twoFingerSwipeUpGesture = prefs[Keys.GESTURE_TWO_FINGER_UP]?.let { runCatching { GestureAction.valueOf(it) }.getOrNull() } ?: GestureAction.OPEN_SEARCH,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            )
            val next = transform(current)
            prefs[Keys.GRID_COLUMNS] = next.gridColumns.coerceIn(4, 7)
            prefs[Keys.GRID_ROWS] = next.gridRows.coerceIn(4, 8)
            prefs[Keys.DOCK_COUNT] = next.dockCount.coerceIn(3, 6)
            prefs[Keys.ICON_SCALE] = next.iconScale.coerceIn(0.75f, 1.3f)
            prefs[Keys.ICON_SHAPE] = next.iconShape.name
            prefs[Keys.THEMED_MONOCHROME] = next.themedMonochromeIcons
            prefs[Keys.ICON_PACK] = next.iconPackPackage ?: ""
            prefs[Keys.SHOW_HOME_LABELS] = next.showHomeLabels
            prefs[Keys.SHOW_DRAWER_LABELS] = next.showDrawerLabels
            prefs[Keys.DRAWER_STYLE] = next.drawerStyle.name
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.ACCENT_SOURCE] = next.accentSource.name
            prefs[Keys.CUSTOM_ACCENT] = next.customAccentArgb
            prefs[Keys.BLUR_STRENGTH] = next.blurStrength.coerceIn(0f, 1f)
            prefs[Keys.ANIM_SPEED] = next.animationSpeed.coerceIn(0.4f, 1.6f)
            prefs[Keys.HAPTICS_ENABLED] = next.hapticsEnabled
            prefs[Keys.GYRO_PARALLAX] = next.gyroParallaxEnabled
            prefs[Keys.SHOW_BADGES] = next.showNotificationBadges
            prefs[Keys.SHOW_BADGE_COUNTS] = next.showBadgeCounts
            prefs[Keys.GESTURE_SWIPE_UP] = next.swipeUpGesture.name
            prefs[Keys.GESTURE_SWIPE_DOWN] = next.swipeDownGesture.name
            prefs[Keys.GESTURE_DOUBLE_TAP] = next.doubleTapGesture.name
            prefs[Keys.GESTURE_PINCH] = next.pinchGesture.name
            prefs[Keys.GESTURE_TWO_FINGER_UP] = next.twoFingerSwipeUpGesture.name
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
        }
    }

    suspend fun resetAll() {
        context.lumenDataStore.edit { it.clear() }
    }
}
