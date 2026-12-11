# Lumen Launcher (Android 10+ / API 29–34)

A luminous, frosted-glass Android home screen engineered specifically for **Android 10 (API 29)** through **Android 14 (API 34)** using Kotlin, Jetpack Compose, Room, and DataStore.

---

## Key Features
- **True Android 10 Frosted Glass**: Uses a cached `1/8`-scale `FastStackBlur` + procedural noise/grain overlay re-rendered only when the system wallpaper changes—delivering real glass refraction on API 29 without `RenderEffect` or `READ_EXTERNAL_STORAGE`.
- **Dynamic Wallpaper Palette**: Extracts 6-tone tonal scales via `Palette` and `WallpaperManager.OnColorsChangedListener` (with `WallpaperColors` fallback when OEMs restrict drawable access) plus WCAG AA adaptive scrims.
- **Multi-Profile App Engine (`LauncherApps`)**: Lists personal and work-profile apps (with briefcase badge), reacts live to install/uninstall/update/suspend events, and launches with `makeClipRevealAnimation`.
- **Paged Home Grid & Persistent Dock**: Default `5×6` grid + `5`-slot frosted dock, spring-animated drag-and-drop reflow, drop-on-icon folder creation, edge-drag page switching with `setSystemGestureExclusionRects`, and top Remove/Uninstall targets.
- **1:1 App Drawer & Universal Search**: Finger-tracked vertical drawer, alphabetical scrubber with floating letter bubble, recent apps strip, smart categories, fuzzy & Pinyin-agnostic search across apps, dynamic shortcuts, and launcher settings, plus hide & biometric lock.
- **Full `AppWidgetHost` Support**: Bind permission flow, configure activity support, grid-snapping resize handles, grouped live-preview picker, and manual superellipse rounded-corner clipping on Android 10–11.
- **Smart Feed Page**: Left-most page featuring collapsible, reorderable glass cards for Calendar agenda (optional permission), active Media Session playback controls, Battery + Quick Settings panels, and Recently Used apps.
- **Configurable Gestures & Settings Studio**: Customize grid size, dock count, 5 icon shapes (`Squircle`, `Rounded`, `Circle`, `Teardrop`, `Hexagon`), ADW/Nova/Apex `appfilter.xml` icon packs, Light/Dark/Auto/**AMOLED Black** themes, blur strength, spring speed, and JSON backup/restore.

---

## Setup & Build

### Prerequisites
- Android Studio Jellyfish / Koala+ with **JDK 17** and **Android SDK Platform 34** (plus an Android 10 / API 29 emulator or device for verification).

### Build Commands
```bash
cd android-launcher
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew testDebugUnitTest
```

### Setting Lumen as Default Launcher
1. Install the debug or release APK onto your Android 10+ device (`adb install app/build/outputs/apk/debug/app-debug.apk`).
2. Open **Lumen** from the app drawer to complete the 4-screen onboarding flow, or open **Settings → Apps & notifications → Default apps → Home app** and select **Lumen**.
3. Grant **Notification Access** when prompted if you want unread icon dots/counts and Smart Feed media controls.

---

## Architecture Overview
- `com.lumen.launcher.domain`: Pure Kotlin models (`HomeItem`, `AppEntry`, `LauncherPreferences`) and deterministic engines (`GridPlacementEngine`, `SearchMatcher`).
- `com.lumen.launcher.data`: Room (`LumenDatabase`, `LauncherDao` with 72-hour missing-app grace period), `PreferencesDataStore`, `LayoutRepository`, `SmartFeedRepository`.
- `com.lumen.launcher.system`: `LauncherAppsMonitor`, `IconLoaderPipeline` (LRU + PNG disk cache + adaptive/legacy/icon-pack renderer), `WallpaperThemeEngine`, `LumenNotificationListenerService`, optional `LumenAccessibilityService`, `PinConfirmActivity`.
- `com.lumen.launcher.widgets`: `LumenAppWidgetHost`, `WidgetContainerView`, `AppWidgetPickerSheet`.
- `com.lumen.launcher.ui` & `settings`: Jetpack Compose screens (`HomeWorkspace`, `AppDrawerSheet`, `SmartFeedPage`, `FolderOverlay`, `ShortcutPopupOverlay`, `OnboardingFlow`, `SettingsScreen`).

See `DESIGN_MANIFESTO.md`, `TECHNICAL_PLAN.md`, and `KNOWN_LIMITATIONS.md` for full details.
