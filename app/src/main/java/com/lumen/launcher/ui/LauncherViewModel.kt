package com.lumen.launcher.ui

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.View
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumen.launcher.LumenAppContainer
import com.lumen.launcher.data.repo.DeviceTelemetry
import com.lumen.launcher.data.repo.LauncherBackupPayload
import com.lumen.launcher.domain.model.ActiveMediaState
import com.lumen.launcher.domain.model.AppCategory
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.AppShortcutItem
import com.lumen.launcher.domain.model.CalendarPreviewEvent
import com.lumen.launcher.domain.model.FolderTint
import com.lumen.launcher.domain.model.GestureAction
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.SmartFeedCardState
import com.lumen.launcher.domain.model.SmartFeedCardType
import com.lumen.launcher.domain.usecase.GridPlacementEngine
import com.lumen.launcher.domain.usecase.GroupedSearchResults
import com.lumen.launcher.domain.usecase.SearchMatcher
import com.lumen.launcher.system.LumenAccessibilityService
import com.lumen.launcher.system.LumenNotificationListenerService
import com.lumen.launcher.system.StatusBarExpander
import com.lumen.launcher.util.ColorTonalGenerator
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.LumenDynamicPalette
import com.lumen.launcher.util.ReducedMotionHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

sealed interface LauncherUiEvent {
    data object HomePressed : LauncherUiEvent
    data object OpenSettings : LauncherUiEvent
    data class OpenApp(val app: AppEntry) : LauncherUiEvent
    data class ShowMessage(val message: String) : LauncherUiEvent
    data class RequestBiometricForApp(val app: AppEntry, val bounds: Rect?) : LauncherUiEvent
    data object OpenWallpaperPicker : LauncherUiEvent
}

data class LauncherUiState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val palette: LumenDynamicPalette = ColorTonalGenerator.DefaultLightFallback,
    val blurredWallpaper: Bitmap? = null,
    val apps: List<AppEntry> = emptyList(),
    val homeItems: List<HomeItem> = emptyList(),
    val pageCount: Int = 2,
    val smartFeedCards: List<SmartFeedCardState> = emptyList(),
    val calendarEvents: List<CalendarPreviewEvent> = emptyList(),
    val deviceTelemetry: DeviceTelemetry = DeviceTelemetry(100, false, null),
    val activeMedia: ActiveMediaState? = null,
    val searchQuery: String = "",
    val selectedCategory: AppCategory = AppCategory.ALL,
    val searchResults: GroupedSearchResults = GroupedSearchResults(),
    val isEditMode: Boolean = false,
    val openFolderId: String? = null,
    val shortcutPopupApp: AppEntry? = null,
    val shortcutPopupItems: List<AppShortcutItem> = emptyList(),
    val shortcutPopupHomeItemId: String? = null,
    val showWidgetPicker: Boolean = false,
    val showSearchOverlay: Boolean = false,
    val selectedItemIds: Set<String> = emptySet(),
    val reducedMotion: Boolean = false
)

class LauncherViewModel(
    application: Application,
    val container: LumenAppContainer
) : AndroidViewModel(application) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val _events = MutableSharedFlow<LauncherUiEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private fun rejectIfHomeLayoutLocked(): Boolean {
        if (!uiState.value.preferences.lockHomeLayout) return false
        _events.tryEmit(LauncherUiEvent.ShowMessage("Home screen layout is locked"))
        return true
    }

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow(AppCategory.ALL)
    private val _isEditMode = MutableStateFlow(false)
    private val _openFolderId = MutableStateFlow<String?>(null)
    private val _shortcutPopup = MutableStateFlow<Triple<AppEntry, List<AppShortcutItem>, String?>?>(null)
    private val _showWidgetPicker = MutableStateFlow(false)
    private val _showSearchOverlay = MutableStateFlow(false)
    private val _minPageCount = MutableStateFlow(2)
    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    private val _calendarEvents = MutableStateFlow<List<CalendarPreviewEvent>>(emptyList())
    private val _telemetry = MutableStateFlow(container.smartFeedRepository.readDeviceTelemetry())
    private var knownAppKeys: Set<String> = emptySet()

    val mergedAppsFlow: StateFlow<List<AppEntry>> = combine(
        container.launcherAppsMonitor.rawApps,
        container.layoutRepository.customizationsFlow,
        LumenNotificationListenerService.badgeCounts
    ) { raw, customs, badges ->
        raw.map { entry ->
            val custom = customs[entry.componentKey]
            entry.copy(
                customLabel = custom?.customLabel,
                customIconUri = custom?.customIconUri,
                isHidden = custom?.isHidden ?: false,
                isLocked = custom?.isLocked ?: false,
                lastUsedEpochMs = custom?.lastUsedEpochMs ?: 0L,
                notificationCount = badges[entry.packageName] ?: 0
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val baseFlow = combine(
        container.preferencesStore.preferences,
        container.wallpaperThemeEngine.palette,
        container.wallpaperThemeEngine.blurredWallpaper,
        mergedAppsFlow,
        container.layoutRepository.homeItemsFlow
    ) { prefs, palette, blur, apps, homeItems ->
        HapticController.isEnabled = prefs.hapticsEnabled
        container.wallpaperThemeEngine.updateBlurStrength(prefs.blurStrength)
        BaseSnapshot(prefs, palette, blur, apps, homeItems)
    }

    private val overlayFlow = combine(
        _searchQuery,
        _selectedCategory,
        _isEditMode,
        _openFolderId,
        _shortcutPopup
    ) { query, cat, edit, folderId, popup ->
        OverlaySnapshot(query, cat, edit, folderId, popup)
    }

    private val feedFlow = combine(
        container.layoutRepository.smartFeedCardsFlow,
        _calendarEvents,
        _telemetry,
        LumenNotificationListenerService.activeMedia,
        ReducedMotionHelper.observeReducedMotion(application)
    ) { cards, cal, tel, media, reduced ->
        FeedSnapshot(cards, cal, tel, media, reduced)
    }

    private val miscOverlayFlow = combine(
        _showWidgetPicker,
        _showSearchOverlay,
        _minPageCount,
        _selectedItemIds
    ) { widgetPicker, searchOverlay, minPages, selectedIds ->
        MiscOverlaySnapshot(widgetPicker, searchOverlay, minPages, selectedIds)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        baseFlow,
        overlayFlow,
        feedFlow,
        container.launcherAppsMonitor.shortcutsByPackage,
        miscOverlayFlow
    ) { values ->
        val base = values[0] as BaseSnapshot
        val overlay = values[1] as OverlaySnapshot
        val feed = values[2] as FeedSnapshot
        @Suppress("UNCHECKED_CAST")
        val shortcutsMap = values[3] as Map<String, List<AppShortcutItem>>
        val misc = values[4] as MiscOverlaySnapshot

        val maxPage = base.homeItems.filter { !it.inDock }.maxOfOrNull { it.pageIndex } ?: 0
        val results = SearchMatcher.search(
            query = overlay.query,
            apps = base.apps,
            shortcutsByPackage = shortcutsMap
        )

        LauncherUiState(
            preferences = base.prefs,
            palette = base.palette,
            blurredWallpaper = base.blur,
            apps = base.apps,
            homeItems = base.homeItems,
            pageCount = (maxPage + 1).coerceAtLeast(misc.minPages),
            smartFeedCards = feed.cards,
            calendarEvents = feed.calendarEvents,
            deviceTelemetry = feed.telemetry,
            activeMedia = feed.media,
            searchQuery = overlay.query,
            selectedCategory = overlay.category,
            searchResults = results,
            isEditMode = overlay.isEditMode,
            openFolderId = overlay.openFolderId,
            shortcutPopupApp = overlay.shortcutPopup?.first,
            shortcutPopupItems = overlay.shortcutPopup?.second.orEmpty(),
            shortcutPopupHomeItemId = overlay.shortcutPopup?.third,
            showWidgetPicker = misc.showWidgetPicker,
            showSearchOverlay = misc.showSearchOverlay,
            selectedItemIds = misc.selectedItemIds,
            reducedMotion = feed.reducedMotion
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherUiState())

    init {
        viewModelScope.launch {
            combine(mergedAppsFlow, container.preferencesStore.preferences) { apps, prefs -> apps to prefs }
                .collect { (apps, prefs) ->
                    if (apps.isNotEmpty()) {
                        container.layoutRepository.seedInitialHomeIfEmpty(
                            installedApps = apps,
                            dockCount = prefs.dockCount,
                            columns = prefs.gridColumns,
                            rows = prefs.gridRows
                        )
                        val currentKeys = apps.map { it.componentKey }.toSet()
                        if (knownAppKeys.isNotEmpty() && prefs.autoAddNewAppsToHome && !prefs.lockHomeLayout) {
                            val added = apps.filter { it.componentKey !in knownAppKeys }
                            added.forEach { newApp ->
                                val alreadyOnHome = uiState.value.homeItems.any {
                                    (it is HomeItem.App && it.componentKey == newApp.componentKey)
                                }
                                if (!alreadyOnHome) addAppToHome(newApp, 0)
                            }
                        }
                        knownAppKeys = currentKeys
                        container.layoutRepository.reconcileMissingApps(
                            installedKeys = currentKeys,
                            nowEpochMs = System.currentTimeMillis()
                        )
                    }
                }
        }
        refreshSmartFeed()
    }

    fun refreshSmartFeed() {
        viewModelScope.launch {
            _telemetry.value = container.smartFeedRepository.readDeviceTelemetry()
            _calendarEvents.value = container.smartFeedRepository.loadTodayEvents()
        }
    }

    fun onHomeButtonPressed() {
        _isEditMode.value = false
        _openFolderId.value = null
        _shortcutPopup.value = null
        _showWidgetPicker.value = false
        _showSearchOverlay.value = false
        _selectedItemIds.value = emptySet()
        _searchQuery.value = ""
        _events.tryEmit(LauncherUiEvent.HomePressed)
    }

    fun launchApp(app: AppEntry, sourceView: View?, bounds: Rect?) {
        if (app.isLocked) {
            _events.tryEmit(LauncherUiEvent.RequestBiometricForApp(app, bounds))
            return
        }
        performAppLaunch(app, sourceView, bounds)
    }

    fun performAppLaunch(app: AppEntry, sourceView: View?, bounds: Rect?) {
        val cn = ComponentName(app.packageName, app.className)
        val launched = container.launcherAppsMonitor.launchApp(cn, app.userSerial, sourceView, bounds)
        if (launched) {
            viewModelScope.launch {
                container.layoutRepository.updateAppCustomization(
                    componentKey = app.componentKey,
                    lastUsedEpochMs = System.currentTimeMillis()
                )
            }
        } else {
            _events.tryEmit(LauncherUiEvent.ShowMessage("Unable to launch ${app.displayLabel}"))
        }
    }

    fun launchShortcut(pkg: String, shortcutId: String, userSerial: Long, sourceView: View?, bounds: Rect?) {
        _shortcutPopup.value = null
        if (!container.launcherAppsMonitor.launchShortcut(pkg, shortcutId, userSerial, sourceView, bounds)) {
            _events.tryEmit(LauncherUiEvent.ShowMessage("Set Lumen as default launcher to launch shortcuts"))
        }
    }

    fun openShortcutPopup(app: AppEntry, homeItemId: String?) {
        viewModelScope.launch {
            val shortcuts = container.launcherAppsMonitor.queryShortcutsForApp(app.packageName, app.userSerial)
            _shortcutPopup.value = Triple(app, shortcuts, homeItemId)
        }
    }

    fun dismissShortcutPopup() {
        _shortcutPopup.value = null
    }

    fun setEditMode(enabled: Boolean) {
        _isEditMode.value = enabled
        if (!enabled) _showWidgetPicker.value = false
    }

    fun addHomePage(): Int {
        if (rejectIfHomeLayoutLocked()) return (uiState.value.pageCount - 1).coerceAtLeast(0)
        val next = (uiState.value.pageCount + 1).coerceAtMost(8)
        _minPageCount.value = next
        return next - 1
    }

    fun openFolder(folderId: String?) {
        _openFolderId.value = folderId
    }

    fun renameFolder(folderId: String, newTitle: String) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val updated = uiState.value.homeItems.map {
                if (it is HomeItem.Folder && it.id == folderId) it.copy(title = newTitle.ifBlank { "Folder" })
                else it
            }
            container.layoutRepository.saveLayout(updated)
        }
    }

    fun setFolderTint(folderId: String, tint: FolderTint) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val updated = uiState.value.homeItems.map {
                if (it is HomeItem.Folder && it.id == folderId) it.copy(folderTint = tint)
                else it
            }
            container.layoutRepository.saveLayout(updated)
        }
    }

    fun toggleSelectItem(itemId: String) {
        val current = _selectedItemIds.value
        _selectedItemIds.value = if (itemId in current) current - itemId else current + itemId
    }

    fun clearSelection() {
        _selectedItemIds.value = emptySet()
    }

    fun groupSelectedIntoFolder() {
        if (rejectIfHomeLayoutLocked()) return
        val selected = _selectedItemIds.value
        if (selected.size < 2) return
        viewModelScope.launch {
            val next = GridPlacementEngine.groupItemsIntoFolder(uiState.value.homeItems, selected)
            container.layoutRepository.saveLayout(next)
            _selectedItemIds.value = emptySet()
        }
    }

    fun removeSelectedItems() {
        val selected = _selectedItemIds.value
        if (selected.isEmpty()) return
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val current = uiState.value.homeItems
            val removedWidgets = current
                .filter { it.id in selected }
                .filterIsInstance<HomeItem.Widget>()
            val next = current.filterNot { it.id in selected }

            runCatching { container.layoutRepository.saveLayout(next) }
                .onSuccess {
                    removedWidgets.forEach { widget ->
                        runCatching { container.appWidgetHost.deleteAppWidgetId(widget.appWidgetId) }
                    }
                    _selectedItemIds.value = emptySet()
                }
                .onFailure {
                    _events.tryEmit(LauncherUiEvent.ShowMessage("Could not remove selected items"))
                }
        }
    }

    fun reorderHomePage(fromPage: Int, toPage: Int) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val next = GridPlacementEngine.reorderPage(uiState.value.homeItems, fromPage, toPage)
            container.layoutRepository.saveLayout(next)
        }
    }

    fun deleteHomePage(pageIndex: Int) {
        if (rejectIfHomeLayoutLocked()) return
        if (uiState.value.pageCount <= 1) return
        if (pageIndex !in 0 until uiState.value.pageCount) return
        viewModelScope.launch {
            val current = uiState.value.homeItems
            val removedWidgets = current
                .filter { !it.inDock && it.pageIndex == pageIndex }
                .filterIsInstance<HomeItem.Widget>()
            val next = GridPlacementEngine.deletePage(current, pageIndex)

            runCatching { container.layoutRepository.saveLayout(next) }
                .onSuccess {
                    removedWidgets.forEach { widget ->
                        runCatching { container.appWidgetHost.deleteAppWidgetId(widget.appWidgetId) }
                    }
                    _minPageCount.value = (uiState.value.pageCount - 1).coerceAtLeast(1)
                }
                .onFailure {
                    _events.tryEmit(LauncherUiEvent.ShowMessage("Could not delete home page"))
                }
        }
    }

    fun removeChildFromFolder(folderId: String, childId: String) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val updated = uiState.value.homeItems.flatMap { item ->
                if (item is HomeItem.Folder && item.id == folderId) {
                    val remaining = item.children.filterNot { it.id == childId }
                    when {
                        remaining.isEmpty() -> emptyList()
                        remaining.size == 1 -> {
                            val only = remaining.first()
                            listOf(
                                HomeItem.App(
                                    id = only.id,
                                    pageIndex = item.pageIndex,
                                    cellX = item.cellX,
                                    cellY = item.cellY,
                                    inDock = item.inDock,
                                    dockIndex = item.dockIndex,
                                    componentKey = only.componentKey,
                                    packageName = only.packageName,
                                    className = only.className,
                                    userSerial = only.userSerial,
                                    fallbackLabel = only.label
                                )
                            )
                        }
                        else -> listOf(item.copy(children = remaining))
                    }
                } else listOf(item)
            }
            if (updated.none { it.id == folderId }) _openFolderId.value = null
            container.layoutRepository.saveLayout(updated)
        }
    }

    fun addAppToHome(app: AppEntry, preferredPage: Int) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val current = uiState.value.homeItems
            val cell = GridPlacementEngine.findFirstAvailableCell(
                items = current,
                columns = prefs.gridColumns,
                rows = prefs.gridRows,
                preferredPage = preferredPage
            )
            val newItem = HomeItem.App(
                id = "home_${UUID.randomUUID()}",
                pageIndex = cell.pageIndex,
                cellX = cell.x,
                cellY = cell.y,
                componentKey = app.componentKey,
                packageName = app.packageName,
                className = app.className,
                userSerial = app.userSerial,
                fallbackLabel = app.displayLabel
            )
            container.layoutRepository.saveLayout(current + newItem)
        }
    }

    fun dropItemOnGrid(draggedId: String, targetPage: Int, targetX: Int, targetY: Int) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val next = GridPlacementEngine.dropItemOnGrid(
                items = uiState.value.homeItems,
                draggedId = draggedId,
                targetPage = targetPage,
                targetX = targetX,
                targetY = targetY,
                columns = prefs.gridColumns,
                rows = prefs.gridRows
            )
            container.layoutRepository.saveLayout(next)
        }
    }

    fun dropItemInDock(draggedId: String, targetDockIndex: Int) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val next = GridPlacementEngine.dropItemInDock(
                items = uiState.value.homeItems,
                draggedId = draggedId,
                targetDockIndex = targetDockIndex,
                dockCapacity = prefs.dockCount
            )
            container.layoutRepository.saveLayout(next)
        }
    }

    fun removeHomeItem(itemId: String) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val current = uiState.value.homeItems
            val item = current.find { it.id == itemId }
            val next = current.filterNot { it.id == itemId }
            runCatching { container.layoutRepository.saveLayout(next) }
                .onSuccess {
                    if (item is HomeItem.Widget) {
                        runCatching { container.appWidgetHost.deleteAppWidgetId(item.appWidgetId) }
                    }
                }
                .onFailure {
                    _events.tryEmit(LauncherUiEvent.ShowMessage("Could not remove item"))
                }
        }
    }

    fun addWidgetToHome(appWidgetId: Int, providerComponent: String, spanX: Int, spanY: Int, pageIndex: Int) {
        if (rejectIfHomeLayoutLocked()) {
            runCatching { container.appWidgetHost.deleteAppWidgetId(appWidgetId) }
            return
        }
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val current = uiState.value.homeItems

            if (appWidgetId < 0 || providerComponent.isBlank()) {
                runCatching { container.appWidgetHost.deleteAppWidgetId(appWidgetId) }
                _events.tryEmit(LauncherUiEvent.ShowMessage("Invalid widget"))
                return@launch
            }

            if (prefs.gridColumns <= 0 || prefs.gridRows <= 0) {
                runCatching { container.appWidgetHost.deleteAppWidgetId(appWidgetId) }
                _events.tryEmit(LauncherUiEvent.ShowMessage("Invalid home grid"))
                return@launch
            }

            val safeSpanX = spanX.coerceIn(1, prefs.gridColumns)
            val safeSpanY = spanY.coerceIn(1, prefs.gridRows)

            val cell = runCatching {
                GridPlacementEngine.findFirstAvailableCell(
                    items = current,
                    columns = prefs.gridColumns,
                    rows = prefs.gridRows,
                    spanX = safeSpanX,
                    spanY = safeSpanY,
                    preferredPage = pageIndex
                )
            }.getOrElse {
                runCatching { container.appWidgetHost.deleteAppWidgetId(appWidgetId) }
                _events.tryEmit(LauncherUiEvent.ShowMessage("Could not place widget"))
                return@launch
            }

            val widget = HomeItem.Widget(
                id = "widget_${UUID.randomUUID()}",
                pageIndex = cell.pageIndex,
                cellX = cell.x,
                cellY = cell.y,
                spanX = safeSpanX,
                spanY = safeSpanY,
                appWidgetId = appWidgetId,
                providerComponent = providerComponent
            )

            runCatching {
                container.layoutRepository.saveLayout(current + widget)
            }.onFailure {
                runCatching { container.appWidgetHost.deleteAppWidgetId(appWidgetId) }
                _events.tryEmit(LauncherUiEvent.ShowMessage("Could not save widget"))
            }
        }
    }

    fun resizeWidget(widgetId: String, newSpanX: Int, newSpanY: Int) {
        if (rejectIfHomeLayoutLocked()) return
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val next = GridPlacementEngine.resizeWidget(
                items = uiState.value.homeItems,
                widgetId = widgetId,
                newSpanX = newSpanX,
                newSpanY = newSpanY,
                columns = prefs.gridColumns,
                rows = prefs.gridRows
            )
            container.layoutRepository.saveLayout(next)
        }
    }

    fun setShowWidgetPicker(show: Boolean) {
        _showWidgetPicker.value = show
    }

    fun setShowSearchOverlay(show: Boolean) {
        _showSearchOverlay.value = show
        if (!show) _searchQuery.value = ""
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun selectCategory(cat: AppCategory) {
        _selectedCategory.value = cat
    }

    fun hideApp(app: AppEntry, hidden: Boolean) {
        _shortcutPopup.value = null
        viewModelScope.launch {
            container.layoutRepository.updateAppCustomization(app.componentKey, isHidden = hidden)
        }
    }

    fun lockApp(app: AppEntry, locked: Boolean) {
        _shortcutPopup.value = null
        viewModelScope.launch {
            container.layoutRepository.updateAppCustomization(app.componentKey, isLocked = locked)
        }
    }

    fun renameApp(app: AppEntry, customLabel: String) {
        viewModelScope.launch {
            if (customLabel.isBlank()) {
                container.layoutRepository.clearCustomLabel(app.componentKey)
            } else {
                container.layoutRepository.updateAppCustomization(app.componentKey, customLabel = customLabel.trim())
            }
        }
    }

    fun setCustomAppIcon(app: AppEntry, iconUri: String?) {
        viewModelScope.launch {
            if (iconUri.isNullOrBlank()) {
                container.layoutRepository.clearCustomIcon(app.componentKey)
            } else {
                container.layoutRepository.updateAppCustomization(app.componentKey, customIconUri = iconUri)
            }
            container.iconLoaderPipeline.clearCaches()
        }
    }

    fun applyBundledWallpaper(drawableResId: Int) {
        container.wallpaperThemeEngine.applyBundledWallpaper(drawableResId) { ok ->
            if (!ok) {
                _events.tryEmit(LauncherUiEvent.ShowMessage("Unable to set system wallpaper"))
            }
        }
    }

    fun toggleSmartFeedCardCollapse(type: SmartFeedCardType) {
        viewModelScope.launch {
            val updated = uiState.value.smartFeedCards.map {
                if (it.type == type) it.copy(isCollapsed = !it.isCollapsed) else it
            }
            container.layoutRepository.saveSmartFeedCards(updated)
        }
    }

    fun moveSmartFeedCard(type: SmartFeedCardType, direction: Int) {
        viewModelScope.launch {
            val sorted = uiState.value.smartFeedCards.sortedBy { it.orderIndex }.toMutableList()
            val idx = sorted.indexOfFirst { it.type == type }
            val target = (idx + direction).coerceIn(0, sorted.lastIndex)
            if (idx >= 0 && target != idx) {
                val item = sorted.removeAt(idx)
                sorted.add(target, item)
                container.layoutRepository.saveSmartFeedCards(
                    sorted.mapIndexed { index, card -> card.copy(orderIndex = index) }
                )
            }
        }
    }

    fun executeGesture(action: GestureAction, openDrawer: () -> Unit) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.OPEN_DRAWER -> openDrawer()
            GestureAction.OPEN_NOTIFICATIONS -> {
                if (!StatusBarExpander.expandNotifications(getApplication())) {
                    _events.tryEmit(LauncherUiEvent.ShowMessage("Enable Accessibility helper in Settings for shade gesture fallback"))
                }
            }
            GestureAction.OPEN_SEARCH -> _showSearchOverlay.value = true
            GestureAction.LOCK_SCREEN -> {
                if (!LumenAccessibilityService.lockScreen()) {
                    _events.tryEmit(LauncherUiEvent.ShowMessage("Enable Lumen Accessibility Service in Settings for double-tap lock"))
                }
            }
            GestureAction.EDIT_MODE -> _isEditMode.value = !_isEditMode.value
            GestureAction.OPEN_SETTINGS -> _events.tryEmit(LauncherUiEvent.OpenSettings)
        }
    }

    fun updatePreferences(transform: (LauncherPreferences) -> LauncherPreferences) {
        viewModelScope.launch {
            container.preferencesStore.update(transform)
            container.iconLoaderPipeline.clearCaches()
        }
    }

    suspend fun exportBackupJson(): String {
        val prefs = container.preferencesStore.preferences.first()
        val payload = container.layoutRepository.exportBackup(prefs, uiState.value.smartFeedCards)
        return json.encodeToString(payload)
    }

    suspend fun restoreBackupJson(rawJson: String): Boolean {
        return runCatching {
            val payload = json.decodeFromString<LauncherBackupPayload>(rawJson)
            require(payload.version in 1..2) { "Unsupported backup version" }
            val existingWidgets = uiState.value.homeItems.filterIsInstance<HomeItem.Widget>()
            container.layoutRepository.restoreBackup(payload)
            container.preferencesStore.update { payload.preferences }
            existingWidgets.forEach { widget ->
                runCatching { container.appWidgetHost.deleteAppWidgetId(widget.appWidgetId) }
            }
            true
        }.getOrDefault(false)
    }

    fun resetToDefaults() {
        viewModelScope.launch {
            val existingWidgets = uiState.value.homeItems.filterIsInstance<HomeItem.Widget>()
            runCatching {
                container.layoutRepository.clearLayout()
                existingWidgets.forEach { widget ->
                    runCatching { container.appWidgetHost.deleteAppWidgetId(widget.appWidgetId) }
                }
                container.preferencesStore.resetAll()
                val apps = mergedAppsFlow.value
                container.layoutRepository.seedInitialHomeIfEmpty(apps, 5, 5, 5)
            }.onSuccess {
                _minPageCount.value = 2
                _selectedItemIds.value = emptySet()
            }.onFailure {
                _events.tryEmit(LauncherUiEvent.ShowMessage("Could not reset Lumen"))
            }
        }
    }

    private data class BaseSnapshot(
        val prefs: LauncherPreferences,
        val palette: LumenDynamicPalette,
        val blur: Bitmap?,
        val apps: List<AppEntry>,
        val homeItems: List<HomeItem>
    )

    private data class OverlaySnapshot(
        val query: String,
        val category: AppCategory,
        val isEditMode: Boolean,
        val openFolderId: String?,
        val shortcutPopup: Triple<AppEntry, List<AppShortcutItem>, String?>?
    )

    private data class FeedSnapshot(
        val cards: List<SmartFeedCardState>,
        val calendarEvents: List<CalendarPreviewEvent>,
        val telemetry: DeviceTelemetry,
        val media: ActiveMediaState?,
        val reducedMotion: Boolean
    )

    private data class MiscOverlaySnapshot(
        val showWidgetPicker: Boolean,
        val showSearchOverlay: Boolean,
        val minPages: Int,
        val selectedItemIds: Set<String>
    )
}
