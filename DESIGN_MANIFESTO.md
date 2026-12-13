# Lumen Launcher — Design Manifesto

**Lumen** is an Android 10+ home screen environment designed around one premise: **bright, calm, rounded clarity inspired by modern One UI Home—effortless to read, friendly to touch, and physically responsive on Android 10 through 14.**

---

## 1. Visual Direction & Mood
- **Light Hero, Calm Charcoal Dark**: Light mode (`#F6F7F9` surface / `#FFFFFF` grouped cards / `#1E6EE8` restrained accent) leads the visual identity. Dark mode transitions cleanly to true charcoal (`#1C1C1E`) and **AMOLED True Black** (`#000000`) while keeping identical spatial geometry.
- **Soft Depth, Zero Visual Noise**: No neon glows, harsh drop shadows, or hard borders around the dock. Depth comes from gentle translucency, soft shadows, and crisp `8.dp` spatial rhythm.
- **100% Original Craft**: All icons, typography (`Plus Jakarta Sans` + `JetBrains Mono`), and abstract wallpapers (*Sky Bloom*, *Mint Breeze*, *Midnight Silk*) are original assets.

## 2. Dynamic Tonal Color System & Contrast Discipline
- **Wallpaper-Driven Palette**: Extracted in real time via `androidx.palette.graphics.Palette` (or `WallpaperColors` fallback on Android 10) into 6-tone tonal ramps for Primary, Secondary, Neutral Surface, and On-Surface across Auto, Light, Dark, and AMOLED Black modes.
- **WCAG AA Guarantee Over Any Wallpaper**: Computes regional luminance across the clock, icon grid, and dock, applying subtle directional scrims plus soft micro-text-shadows on home labels so text stays legible against bright daylight gradients or dark silk.

## 3. Shape Language: Continuous Superellipse Geometry
- **Unified Curvature Scale** (anchored to an `8.dp` grid):
  - **Icons & Uniform Frames**: Smooth squircle geometry (`Squircle` default, plus `RoundedSquare`, `Circle`, `Teardrop`, `Hexagon`), with optional **"Show icons in frames"** uniform rounded-square tile backing.
  - **Closed Folders**: Crisp **3×3 mini app preview tiles** with customizable folder tint swatches (`White`, `Mint`, `Blue`, `Peach`, `Lavender`).
  - **Dock Bar**: Borderless frosted rounded bar (`28.dp`) floating above the gesture navigation bar with generous inner padding and optional Apps screen button.
  - **Now Brief Cards, Popups & Grouped Settings**: Large `24.dp`–`32.dp` continuous corners (`LumenShapes.Card` / `LumenShapes.Sheet`).

## 4. Typographic Hierarchy
- **Open-Licensed Geometric Sans**: *Plus Jakarta Sans* (`Light` 300 for serene oversized clock numerals, `Medium`/`SemiBold` for labels and grouped settings) with strict `fontFeatureSettings = "tnum"` (tabular numerals) so time and counters never shift.
- **Monospace Counters & Tokens**: *JetBrains Mono* (`tabular-nums`) for battery, focus timers, and color tokens.

## 5. Depth & Elevation Model
1. **Level 0 — Living Wallpaper**: `1.06x` oversized canvas for horizontal parallax (`±18.dp`) and gentle edit-mode dimming.
2. **Level 1 — Home Grid, Clock & Top Search Pill**: Floating cleanly over adaptive directional scrims with soft micro shadows.
3. **Level 2 — Borderless Frosted Dock & Now Brief Cards**: Cached API 29 `FastStackBlur` backdrop (`1/8x` scale) or clean rounded opaque cards on Now Brief.
4. **Level 3 — Centered 3×3 Folder Popup, Multi-Select Bar & App Drawer**: Smooth spring expansion supporting both continuous vertical scroll and horizontal paged drawer modes.
5. **Level 4 — Dragged Icon / Lifted Widget**: Scales to `1.10f` with soft elevation and light haptic feedback.

## 6. Physical Motion Principles
- **Spring Physics Everywhere**: Tuned across Snappy Tactile (`0.72f / 520f`), Fluid Spatial (`0.82f / 340f`), and Gentle Ambient (`0.90f / 220f`) curves—including animated spring pill switches, page indicator dots, pinch-to-edit page overview cards, and folder zoom.
- **Reduced Motion**: Reads `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` and shifts automatically to calm `120ms` crossfades.
