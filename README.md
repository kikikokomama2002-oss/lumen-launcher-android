# Lumen Launcher (Android 10+ / API 29–34)

A bright, calm, rounded custom Android home screen built for **Android 10 (API 29)** through **Android 14 (API 34)** using Kotlin, Jetpack Compose, Room, and DataStore—combining serene One UI Home ergonomics with 100% original typography (`Plus Jakarta Sans`), vector icons, and wallpapers.

---

## Key Features
- **True Android 10 Frosted Surfaces**: Uses a cached `1/8`-scale `FastStackBlur` bitmap re-rendered only when the wallpaper changes—delivering smooth frosted dock and search-pill blur on API 29 without `RenderEffect` or `READ_EXTERNAL_STORAGE`.
- **Light Hero, Charcoal Dark & AMOLED Black**: Defaults to a bright neutral light palette (`#F6F7F9` / `#FFFFFF` / `#1E6EE8`) with dynamic wallpaper palettes (`Sky Bloom`, `Mint Breeze`, `Midnight Silk`), charcoal Dark mode, and true `#000000` AMOLED Black.
- **Home Screen & Borderless Frosted Dock**: Default `5×5` grid (`4×5`, `4×6`, `5×5`, `5×6`, `6×6` presets) + `5`-slot borderless translucent dock, optional Apps button, optional top Google / Finder pill, squircle icons with optional **"Show icons in frames"** uniform backing, and red notification badges (number / dot / off).
- **3×3 Tinted Folders & Multi-Select**: Closed folders render a crisp 3×3 mini preview grid; open folders expand as centered spring popups with editable titles, 9-per-page pagination, and 5 folder tint swatches (`White`, `Mint`, `Blue`, `Peach`, `Lavender`). Long-press popup includes **Select** for multi-app folder grouping or bulk removal.
- **Pinch / Long-Press Edit Mode**: Dims the wallpaper cleanly and reveals horizontal page preview cards with left/right page reordering, page deletion, `+` page creation, soft grid borders, layout lock support, and bottom Wallpaper / Widgets / Settings tools.
- **Apps Screen (Vertical or Horizontal Pages)**: Swipe up anywhere on Home (or swipe down if configured) to open the Apps screen in either continuous **Vertical** scroll with an A–Z scrubber or **Horizontal Pages** (`HorizontalPager`), with configurable `4×5`–`5×6` grids, fuzzy + Pinyin search, hide/lock vault, and smart categories.
- **Now Brief Feed & Full `AppWidgetHost`**: Left-most feed page with soft, collapsible, drag-reorderable cards for schedule, media controls, battery, and recents, plus full `AppWidgetHostView` binding, configure flow, and grid-snapping resize handles.
- **Collapsing Home Screen Settings**: Large collapsing header, grouped rounded cards, spring-animated pill switches, backup/restore JSON, and `"Set as default home"`.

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
2. Open **Lumen** from the Apps screen to complete onboarding, or open **Settings → Apps → Default apps → Home app** and select **Lumen**.
3. Grant **Notification Access** when prompted for unread badges and Now Brief media controls.

---

## Architecture Overview
- `com.lumen.launcher.domain`: Pure Kotlin models (`HomeItem`, `AppEntry`, `LauncherPreferences`, `FolderTint`, `TopSearchBarMode`, `DrawerLayoutMode`) and deterministic engines (`GridPlacementEngine`, `SearchMatcher`).
- `com.lumen.launcher.data`: Room (`LumenDatabase` v2, `LauncherDao` with 72-hour missing-app grace period), `PreferencesDataStore`, `LayoutRepository`, `SmartFeedRepository`.
- `com.lumen.launcher.system`: `LauncherAppsMonitor`, `IconLoaderPipeline` (LRU + PNG disk cache + uniform icon frames + icon-pack support), `WallpaperThemeEngine`, `LumenNotificationListenerService`, optional `LumenAccessibilityService`, `PinConfirmActivity`.
- `com.lumen.launcher.widgets`: `LumenAppWidgetHost`, `WidgetContainerView`, `AppWidgetPickerSheet`.
- `com.lumen.launcher.ui` & `settings`: Jetpack Compose screens (`HomeWorkspace`, `AppDrawerSheet`, `SmartFeedPage`, `FolderOverlay`, `ShortcutPopupOverlay`, `OnboardingFlow`, `SettingsScreen`).

See `DESIGN_MANIFESTO.md`, `TECHNICAL_PLAN.md`, and `KNOWN_LIMITATIONS.md` for full details.
