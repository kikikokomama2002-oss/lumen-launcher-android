# Lumen Launcher — Technical Architecture Plan

## 1. Assumptions & Target Environment
- **Target API Baseline**: `minSdk = 29` (Android 10), `targetSdk = 34`, `compileSdk = 34`, Kotlin `1.9.24`, Jetpack Compose BOM `2024.06.00`, AGP `8.5.1`.
- **Android 10 (API 29) First-Class Compatibility**:
  - **Blur**: `RenderEffect.createBlurEffect` requires API 31+. Lumen renders frosted surfaces on API 29–30 via `FastStackBlur` on a `1/8`-downscaled wallpaper bitmap cached in memory and invalidated *only* on `WallpaperManager.OnColorsChangedListener` / `ACTION_WALLPAPER_CHANGED` or user blur-strength changes. On API 31+, `FastStackBlur` remains available for consistent cross-window glass cards over live wallpapers while optional `RenderEffect` is supported for static layer blur.
  - **Wallpaper Colors without Storage Permission**: On Android 10, `WallpaperManager.getDrawable()` can throw `SecurityException` when `READ_EXTERNAL_STORAGE` is absent. Lumen **never** requests storage permission; it reads `WallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)` (permission-free on API 27+) to derive the 6-tone palette and synthetic atmospheric blur mesh, and opportunistically samples `getDrawable()` only if readable without permission.
  - **Notification Shade Expansion**: Uses `StatusBarManager.expandNotificationsPanel()` via hidden-API safe reflection wrapper on API 29, with graceful fallback to `AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS` if OEM restrictions block reflection.
  - **Default Launcher Role**: Uses `RoleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)` (API 29+) with `Settings.ACTION_HOME_SETTINGS` fallback.
  - **Widget Corner Clipping**: Uses manual superellipse `Path` clipping (`24.dp`) on Android 10–11, and respects `@android:dimen/system_app_widget_background_radius` semantics on API 31+.
- **DI Strategy**: Lightweight manual `LumenAppContainer` constructor-injection graph inside `LumenApplication` for instant cold-start (< 400 ms) without annotation-processing overhead.

## 2. Architecture & Data Flow (MVVM + Unidirectional Data Flow)
```
System Services (LauncherApps, AppWidgetHost, NotificationListener, WallpaperManager, UsageStats)
        │
        ▼ (Flow / Callbacks on Dispatchers.IO / Default)
  Data & System Layer (Room DB, DataStore, IconLoaderPipeline, WallpaperThemeEngine)
        │
        ▼ (Domain UseCases: GridPlacementEngine, SearchMatcher, FolderMergeEngine)
  LauncherViewModel & SettingsViewModel (StateFlow<LauncherUiState>, SharedFlow<LauncherEvent>)
        │
        ▼ (Immutable Snapshot State, graphicsLayer animations, derivedStateOf)
  Jetpack Compose UI (HomePager -> SmartFeed | HomeGrid + Dock | Drawer | Folder | Widgets | Settings)
```

## 3. Data Models
- **Room Entities (`com.lumen.launcher.data.db`)**:
  - `HomeItemEntity`: `id`, `type` (`APP`, `FOLDER`, `WIDGET`, `SHORTCUT`), `pageIndex`, `cellX`, `cellY`, `spanX`, `spanY`, `inDock`, `dockIndex`, `componentName`, `userSerial`, `customLabel`, `customIconUri`, `appWidgetId`, `shortcutId`, `placeholderUntilEpochMs`.
  - `FolderItemEntity`: `folderId`, `itemId`, `orderIndex`, `componentName`, `userSerial`, `label`.
  - `SmartFeedCardEntity`: `cardId`, `orderIndex`, `isCollapsed`, `isEnabled`.
  - `HiddenLockedAppEntity`: `componentKey`, `isHidden`, `isLocked`.
- **DataStore (`com.lumen.launcher.data.prefs`)**:
  - `LauncherPreferences`: grid columns/rows (`5x6` default), dock count (`5`), icon size (`0.8f..1.25f`), `IconShape`, icon pack package, show labels, drawer style (`VERTICAL_GRID` / `CATEGORIZED`), theme mode (`AUTO` / `LIGHT` / `DARK` / `AMOLED`), accent source (`WALLPAPER` / `CUSTOM`), blur strength (`0f..1f`), animation speed (`0.5f..1.5f`), haptics enabled, gyro parallax enabled, gesture bindings (`swipeUp`, `swipeDown`, `doubleTap`, `pinch`, `twoFingerSwipeUp`).

## 4. Package Structure (`com.lumen.launcher`)
- `ui/` — `theme/`, `components/`, `home/`, `drawer/`, `smartfeed/`, `folder/`, `search/`, `shortcuts/`, `onboarding/`, `edit/`
- `data/` — `db/`, `prefs/`, `repo/`
- `domain/` — `model/`, `usecase/`
- `system/` — `LauncherAppsMonitor`, `IconLoaderPipeline`, `LumenNotificationListenerService`, `LumenAccessibilityService`, `WallpaperThemeEngine`, `StatusBarExpander`, `PinShortcutReceiver`, `DefaultLauncherHelper`
- `widgets/` — `LumenAppWidgetHost`, `WidgetContainerView`, `AppWidgetPickerSheet`
- `settings/` — `SettingsScreen`, `SettingsViewModel`, `BackupRestoreManager`
- `util/` — `FastStackBlur`, `HapticController`, `PinyinTransliterator`, `ColorTonalGenerator`, `ContrastValidator`, `ReducedMotionHelper`
