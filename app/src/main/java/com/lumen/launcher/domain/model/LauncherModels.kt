package com.lumen.launcher.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class IconShape(val label: String) {
    SQUIRCLE("Squircle"),
    ROUNDED_SQUARE("Rounded"),
    CIRCLE("Circle"),
    TEARDROP("Teardrop"),
    HEXAGON("Hexagon")
}

@Serializable
enum class ThemeMode(val label: String) {
    AUTO("System Auto"),
    LIGHT("Luminous Light"),
    DARK("Frosted Dark"),
    AMOLED("AMOLED Black")
}

@Serializable
enum class AccentSource(val label: String) {
    WALLPAPER("Wallpaper Palette"),
    CUSTOM("Custom Accent")
}

@Serializable
enum class DrawerStyle(val label: String) {
    VERTICAL_GRID("All Apps Grid"),
    CATEGORIZED("Smart Categories")
}

@Serializable
enum class GestureAction(val label: String) {
    NONE("Do Nothing"),
    OPEN_DRAWER("Open App Drawer"),
    OPEN_NOTIFICATIONS("Notification Shade"),
    OPEN_SEARCH("Universal Search"),
    LOCK_SCREEN("Lock Screen"),
    EDIT_MODE("Edit Home & Widgets"),
    OPEN_SETTINGS("Lumen Settings")
}

enum class AppCategory(val label: String) {
    ALL("All"),
    COMMUNICATION("Connect"),
    MEDIA("Media"),
    PRODUCTIVITY("Work"),
    UTILITIES("Tools"),
    OTHER("Other")
}

data class AppEntry(
    val componentKey: String, // "pkg/cls#userSerial"
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val label: String,
    val customLabel: String? = null,
    val customIconUri: String? = null,
    val category: AppCategory = AppCategory.OTHER,
    val isWorkProfile: Boolean = false,
    val isSuspended: Boolean = false,
    val isDisabled: Boolean = false,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false,
    val notificationCount: Int = 0,
    val lastUsedEpochMs: Long = 0L
) {
    val displayLabel: String get() = customLabel?.takeIf { it.isNotBlank() } ?: label
}

data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val userSerial: Long,
    val shortLabel: String,
    val longLabel: String,
    val rank: Int
)

data class FolderChildItem(
    val id: String,
    val componentKey: String,
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val label: String,
    val orderIndex: Int
)

sealed interface HomeItem {
    val id: String
    val pageIndex: Int
    val cellX: Int
    val cellY: Int
    val spanX: Int
    val spanY: Int
    val inDock: Boolean
    val dockIndex: Int
    val placeholderUntilEpochMs: Long?

    data class App(
        override val id: String,
        override val pageIndex: Int,
        override val cellX: Int,
        override val cellY: Int,
        override val inDock: Boolean = false,
        override val dockIndex: Int = -1,
        val componentKey: String,
        val packageName: String,
        val className: String,
        val userSerial: Long,
        val fallbackLabel: String,
        override val placeholderUntilEpochMs: Long? = null
    ) : HomeItem {
        override val spanX: Int = 1
        override val spanY: Int = 1
    }

    data class Folder(
        override val id: String,
        override val pageIndex: Int,
        override val cellX: Int,
        override val cellY: Int,
        override val inDock: Boolean = false,
        override val dockIndex: Int = -1,
        val title: String,
        val children: List<FolderChildItem>
    ) : HomeItem {
        override val spanX: Int = 1
        override val spanY: Int = 1
        override val placeholderUntilEpochMs: Long? = null
    }

    data class Widget(
        override val id: String,
        override val pageIndex: Int,
        override val cellX: Int,
        override val cellY: Int,
        override val spanX: Int,
        override val spanY: Int,
        val appWidgetId: Int,
        val providerComponent: String
    ) : HomeItem {
        override val inDock: Boolean = false
        override val dockIndex: Int = -1
        override val placeholderUntilEpochMs: Long? = null
    }

    data class PinnedShortcut(
        override val id: String,
        override val pageIndex: Int,
        override val cellX: Int,
        override val cellY: Int,
        override val inDock: Boolean = false,
        override val dockIndex: Int = -1,
        val packageName: String,
        val shortcutId: String,
        val userSerial: Long,
        val label: String,
        override val placeholderUntilEpochMs: Long? = null
    ) : HomeItem {
        override val spanX: Int = 1
        override val spanY: Int = 1
    }
}

@Serializable
enum class SmartFeedCardType(val title: String) {
    CALENDAR("Today's Schedule"),
    MEDIA("Now Playing"),
    BATTERY_TOGGLES("Device & Quick Toggles"),
    RECENT_APPS("Recently Used")
}

data class SmartFeedCardState(
    val type: SmartFeedCardType,
    val orderIndex: Int,
    val isCollapsed: Boolean,
    val isEnabled: Boolean
)

data class CalendarPreviewEvent(
    val id: Long,
    val title: String,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val location: String?
)

data class ActiveMediaState(
    val title: String,
    val artist: String,
    val packageName: String,
    val isPlaying: Boolean
)

@Serializable
data class LauncherPreferences(
    val gridColumns: Int = 5,
    val gridRows: Int = 6,
    val dockCount: Int = 5,
    val iconScale: Float = 1.0f,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val themedMonochromeIcons: Boolean = false,
    val iconPackPackage: String? = null,
    val showHomeLabels: Boolean = true,
    val showDrawerLabels: Boolean = true,
    val drawerStyle: DrawerStyle = DrawerStyle.VERTICAL_GRID,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val accentSource: AccentSource = AccentSource.WALLPAPER,
    val customAccentArgb: Int = 0xFF4B6D9B.toInt(),
    val blurStrength: Float = 0.78f,
    val animationSpeed: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val gyroParallaxEnabled: Boolean = false,
    val showNotificationBadges: Boolean = true,
    val showBadgeCounts: Boolean = true,
    val swipeUpGesture: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownGesture: GestureAction = GestureAction.OPEN_NOTIFICATIONS,
    val doubleTapGesture: GestureAction = GestureAction.LOCK_SCREEN,
    val pinchGesture: GestureAction = GestureAction.EDIT_MODE,
    val twoFingerSwipeUpGesture: GestureAction = GestureAction.OPEN_SEARCH,
    val onboardingCompleted: Boolean = false
)
