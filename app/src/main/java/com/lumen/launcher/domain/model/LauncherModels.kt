package com.lumen.launcher.domain.model

import android.graphics.Bitmap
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
    LIGHT("Light Hero"),
    DARK("Charcoal Dark"),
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
enum class DrawerLayoutMode(val label: String) {
    VERTICAL("Vertical"),
    HORIZONTAL_PAGES("Pages")
}

@Serializable
enum class DrawerSortMode(val label: String) {
    ALPHABETICAL("A–Z"),
    MOST_USED("Most Used")
}

@Serializable
enum class TopSearchBarMode(val label: String) {
    GOOGLE("Google Search"),
    FINDER("Finder"),
    BOTH("Both"),
    NONE("None")
}

@Serializable
enum class FolderTint(val label: String, val swatchArgb: Long) {
    WHITE("White", 0xFFFFFFFFL),
    MINT("Mint", 0xFFD9F3EAL),
    BLUE("Blue", 0xFFDCEAFEL),
    PEACH("Peach", 0xFFFDE5D8L),
    LAVENDER("Lavender", 0xFFEBE4FAL)
}

@Serializable
enum class GestureAction(val label: String) {
    NONE("Do Nothing"),
    OPEN_DRAWER("Open Apps Screen"),
    OPEN_NOTIFICATIONS("Notification Panel"),
    OPEN_SEARCH("Finder Search"),
    LOCK_SCREEN("Lock Screen"),
    EDIT_MODE("Edit Home Screen"),
    OPEN_SETTINGS("Home Screen Settings")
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
        val children: List<FolderChildItem>,
        val folderTint: FolderTint = FolderTint.WHITE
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
    val isPlaying: Boolean,
    val albumArt: Bitmap? = null
)

@Serializable
data class LauncherPreferences(
    val gridColumns: Int = 5,
    val gridRows: Int = 5,
    val dockCount: Int = 5,
    val iconScale: Float = 1.0f,
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val showIconFrames: Boolean = false,
    val themedMonochromeIcons: Boolean = false,
    val iconPackPackage: String? = null,
    val showHomeLabels: Boolean = true,
    val showDrawerLabels: Boolean = true,
    val drawerStyle: DrawerStyle = DrawerStyle.VERTICAL_GRID,
    val drawerLayoutMode: DrawerLayoutMode = DrawerLayoutMode.VERTICAL,
    val drawerGridColumns: Int = 4,
    val drawerGridRows: Int = 5,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.ALPHABETICAL,
    val showAppsButton: Boolean = true,
    val topSearchBarMode: TopSearchBarMode = TopSearchBarMode.FINDER,
    val autoAddNewAppsToHome: Boolean = true,
    val lockHomeLayout: Boolean = false,
    val swipeDownForNotifications: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentSource: AccentSource = AccentSource.WALLPAPER,
    val customAccentArgb: Int = 0xFF1E6EE8.toInt(),
    val blurStrength: Float = 0.78f,
    val animationSpeed: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val gyroParallaxEnabled: Boolean = false,
    val showNotificationBadges: Boolean = true,
    val showBadgeCounts: Boolean = true,
    val swipeUpGesture: GestureAction = GestureAction.OPEN_DRAWER,
    val swipeDownGesture: GestureAction = GestureAction.OPEN_DRAWER,
    val doubleTapGesture: GestureAction = GestureAction.LOCK_SCREEN,
    val pinchGesture: GestureAction = GestureAction.EDIT_MODE,
    val twoFingerSwipeUpGesture: GestureAction = GestureAction.OPEN_SEARCH,
    val onboardingCompleted: Boolean = false
)
