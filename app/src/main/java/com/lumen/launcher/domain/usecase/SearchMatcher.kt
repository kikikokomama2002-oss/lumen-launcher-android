package com.lumen.launcher.domain.usecase

import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.AppShortcutItem
import com.lumen.launcher.util.PinyinTransliterator

data class SettingSearchResult(
    val id: String,
    val title: String,
    val subtitle: String
)

data class GroupedSearchResults(
    val apps: List<AppEntry> = emptyList(),
    val shortcuts: List<Pair<AppEntry, AppShortcutItem>> = emptyList(),
    val settings: List<SettingSearchResult> = emptyList()
) {
    val isEmpty: Boolean get() = apps.isEmpty() && shortcuts.isEmpty() && settings.isEmpty()
}

object SearchMatcher {

    val searchableSettings = listOf(
        SettingSearchResult("grid", "Home Grid & Dock", "Columns, rows, dock count"),
        SettingSearchResult("icons", "Icon Shape & Size", "Squircle, circle, teardrop, icon packs"),
        SettingSearchResult("theme", "Appearance & AMOLED", "Wallpaper palette, dark mode, blur"),
        SettingSearchResult("gestures", "Gestures", "Swipe up, swipe down, double-tap, pinch"),
        SettingSearchResult("backup", "Backup & Restore", "Export or import layout JSON"),
        SettingSearchResult("default", "Default Home App", "Set Lumen as system launcher"),
        SettingSearchResult("hidden", "Hidden & Locked Apps", "Manage private drawer apps")
    )

    fun search(
        query: String,
        apps: List<AppEntry>,
        shortcutsByPackage: Map<String, List<AppShortcutItem>>,
        includeHidden: Boolean = false
    ): GroupedSearchResults {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return GroupedSearchResults(
                apps = apps.filter { includeHidden || !it.isHidden }
            )
        }

        val matchedApps = apps
            .filter { includeHidden || !it.isHidden }
            .mapNotNull { app ->
                val score = PinyinTransliterator.scoreMatch(trimmed, app.displayLabel)
                if (score != null) app to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }

        val appByPkg = apps.associateBy { it.packageName }
        val matchedShortcuts = mutableListOf<Triple<AppEntry, AppShortcutItem, Int>>()
        for ((pkg, shortcuts) in shortcutsByPackage) {
            val owner = appByPkg[pkg] ?: continue
            if (!includeHidden && owner.isHidden) continue
            for (sc in shortcuts) {
                val score = PinyinTransliterator.scoreMatch(trimmed, sc.shortLabel)
                if (score != null) {
                    matchedShortcuts += Triple(owner, sc, score)
                }
            }
        }

        val matchedSettings = searchableSettings
            .mapNotNull { setting ->
                val titleScore = PinyinTransliterator.scoreMatch(trimmed, setting.title)
                val subScore = PinyinTransliterator.scoreMatch(trimmed, setting.subtitle)
                val best = listOfNotNull(titleScore, subScore).maxOrNull()
                if (best != null) setting to best else null
            }
            .sortedByDescending { it.second }
            .map { it.first }

        return GroupedSearchResults(
            apps = matchedApps,
            shortcuts = matchedShortcuts.sortedByDescending { it.third }.map { it.first to it.second }.take(8),
            settings = matchedSettings.take(4)
        )
    }
}
