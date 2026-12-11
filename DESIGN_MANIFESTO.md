# Lumen Launcher — Design Manifesto

**Lumen** is an Android 10+ home screen environment designed around one premise: **the launcher should feel like architectural frosted glass suspended over living light—calm, luminous, physically responsive, and effortless to read over any wallpaper.**

---

## 1. Visual Direction & Mood
- **Calm, Luminous Glass**: Surfaces are never opaque slabs or generic flat dark cards. Every floating layer—the dock, Smart Feed cards, open folders, search bar, and shortcut sheets—is sculpted from translucent frosted glass backed by a cached, downscaled StackBlur of the live wallpaper, topped by a crisp `1.dp` directional specular highlight (`Brush.verticalGradient` from `white@0.28` to `white@0.02`) and a subtle 2.5% procedural luminance grain texture to eliminate 8-bit gradient banding.
- **No Cartoonish Motion, No Visual Clutter**: Edit mode never shakes icons like worried teeth; instead, icons settle gently to `0.94f` scale inside soft hairline boundary cells while a floating bottom tool capsule reveals Widgets, Wallpaper, and Settings.

## 2. Dynamic Tonal Color System & Contrast Discipline
- **Wallpaper-Driven Palette**: Extracted in real time via `androidx.palette.graphics.Palette` (or `WallpaperColors` when storage access is restricted on Android 10) into **6-tone tonal ramps** (`tone10`, `tone20`, `tone40`, `tone60`, `tone80`, `tone95`) for **Primary**, **Secondary**, **Neutral Surface**, and **On-Surface** across Light, Dark, and **AMOLED True Black** modes.
- **60 / 30 / 10 Budget**:
  - `60%` open wallpaper breathing room with gentle depth scrims.
  - `30%` frosted glass structural containers (`surfaceContainer` at 62%–76% alpha over StackBlur).
  - `10%` crisp wallpaper-harmonized accent reserved strictly for active page indicators, scrubber bubble, toggles, and focus states.
- **WCAG AA Guarantee Over Any Wallpaper**: Instead of a muddy flat black overlay, Lumen computes mean luminance in the upper hero region, icon label rows, and Smart Feed regions, applying an **adaptive directional scrim** (`Brush.verticalGradient` of tinted neutral shadow at `0.18f`–`0.48f` alpha) plus soft micro-text-shadow (`2.dp` radius) on home labels so every label stays $\ge 4.5:1$ against bright snow, sunlit sand, or obsidian silk.

## 3. Shape Language: Continuous Superellipse Geometry
- **Unified Curvature Scale** (based on an `8.dp` spatial grid):
  - **Icons**: 5 geometric masks (`Squircle`, `RoundedSquare`, `Circle`, `Teardrop`, `Hexagon`) using cubic Bézier superellipse curves (`G2`-continuous corner transitions, `0.28` exponent smoothness) rather than harsh circular-arc rectangles.
  - **Cards & Widget Frames**: `24.dp` continuous corners (`LumenShapes.Card`).
  - **Dock & Floating Toolbars**: `28.dp` continuous corners (`LumenShapes.Dock`), inset `16.dp` horizontally and `12.dp` above gesture navigation insets.
  - **Folders & Modal Sheets**: `32.dp` continuous corners (`LumenShapes.Sheet`).
  - **Nested Radius Rule**: `innerRadius = outerRadius - padding` (e.g., `28.dp` dock with `10.dp` padding -> `18.dp` inner icon grid cells).

## 4. Typographic Hierarchy
- **Font Stack**:
  - **Display / Hero Clock & Headers**: *Plus Jakarta Sans* (`SemiBold` / `Bold`) — geometric proportions with open apertures, tight `-0.03em` tracking on `56.sp`+ clock numerals, and **strict `fontFeatureSettings = "tnum"`** (tabular figures) so time updates never jitter horizontally.
  - **UI & App Labels**: *Plus Jakarta Sans* (`Medium` / `Regular`), `12.sp` home labels with `maxLines = 1` + ellipsis, `14.sp`–`16.sp` body and settings copy, `1.45` line-height.
  - **Monospace Telemetry (Battery / Coordinates / Hex Tokens)**: *JetBrains Mono* (`tabular-nums`).
- **Dark Mode Optical Compensation**: Light text over dark glass uses `FontWeight.Medium` (500) instead of `400` and `+0.01em` tracking for crisp legibility.

## 5. Depth & Elevation Model
1. **Level 0 — Living Wallpaper**: `1.06x` oversized canvas for horizontal page parallax (`±18.dp`) + optional low-pass filtered gyroscope micro-tilt (`±6.dp`).
2. **Level 1 — Home Grid & Hero Clock**: Floating directly over adaptive directional scrims with soft `4.dp` ambient drop shadow.
3. **Level 2 — Frosted Dock, Search Pill & Smart Feed Cards**: Cached `StackBlur` backdrop (`radius = 22f` downscaled `1/8x`) + `1.dp` top-edge specular stroke + `8.dp` soft ambient shadow.
4. **Level 3 — Expanded Folder, Shortcut Popup & App Drawer**: Progressive backdrop blur + `0.32f` tonal dim + `16.dp` ambient shadow.
5. **Level 4 — Dragged Icon / Lifted Widget**: Scales to `1.10f` with `24.dp` soft elevation shadow and light haptic tick (`CLOCK_TICK`).

## 6. Physical Motion Principles
- **100% Spring Physics**: Zero linear or default Material tween curves for spatial UI. Every transition uses `androidx.compose.animation.core.spring(...)` tuned to three physical archetypes:
  - **Snappy Tactile** (`dampingRatio = 0.72f`, `stiffness = 520f`): Icon press (`0.92f` scale + soft radial glow), shortcut popup reveal, toggle switches.
  - **Fluid Spatial** (`dampingRatio = 0.82f`, `stiffness = 340f`): Drawer 1:1 finger tracking settle, folder expand-from-icon bounds, grid reflow when dragging icons.
  - **Gentle Ambient** (`dampingRatio = 0.90f`, `stiffness = 220f`): Wallpaper tonal crossfades, Smart Feed card reorder settle, edit mode outlines.
- **Reduced Motion**: Reads `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` and switches all spring transitions to crisp `120ms` crossfades without spatial scale jumps.
