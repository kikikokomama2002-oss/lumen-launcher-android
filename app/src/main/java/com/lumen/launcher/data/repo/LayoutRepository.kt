package com.lumen.launcher.data.repo

import com.lumen.launcher.data.db.AppCustomizationEntity
import com.lumen.launcher.data.db.FolderChildEntity
import com.lumen.launcher.data.db.HomeItemEntity
import com.lumen.launcher.data.db.LauncherDao
import com.lumen.launcher.data.db.SmartFeedCardEntity
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.FolderChildItem
import com.lumen.launcher.domain.model.FolderTint
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.SmartFeedCardState
import com.lumen.launcher.domain.model.SmartFeedCardType
import com.lumen.launcher.domain.usecase.GridPlacementEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class BackupHomeItemDto(
    val id: String,
    val type: String,
    val pageIndex: Int,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int,
    val spanY: Int,
    val inDock: Boolean,
    val dockIndex: Int,
    val componentKey: String?,
    val packageName: String?,
    val className: String?,
    val userSerial: Long,
    val label: String,
    val shortcutId: String?,
    val folderColor: String = "WHITE"
)

@Serializable
data class BackupFolderChildDto(
    val id: String,
    val folderId: String,
    val orderIndex: Int,
    val componentKey: String,
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val label: String
)

@Serializable
data class BackupCustomizationDto(
    val componentKey: String,
    val customLabel: String?,
    val customIconUri: String?,
    val isHidden: Boolean,
    val isLocked: Boolean
)

@Serializable
data class BackupSmartFeedCardDto(
    val cardType: String,
    val orderIndex: Int,
    val isCollapsed: Boolean,
    val isEnabled: Boolean
)

@Serializable
data class LauncherBackupPayload(
    val version: Int = 2,
    val exportedAtEpochMs: Long,
    val preferences: LauncherPreferences,
    val homeItems: List<BackupHomeItemDto>,
    val folderChildren: List<BackupFolderChildDto>,
    val customizations: List<BackupCustomizationDto>,
    val smartFeedCards: List<BackupSmartFeedCardDto> = emptyList()
)

class LayoutRepository(private val dao: LauncherDao) {

    companion object {
        private const val PLACEHOLDER_GRACE_MS = 72L * 60L * 60L * 1000L // 72h grace period
    }

    val homeItemsFlow: Flow<List<HomeItem>> = combine(
        dao.observeHomeItems(),
        dao.observeFolderChildren()
    ) { entities, children ->
        val childrenByFolder = children.groupBy { it.folderId }
        entities.mapNotNull { entity -> entity.toDomain(childrenByFolder[entity.id].orEmpty()) }
    }

    val customizationsFlow: Flow<Map<String, AppCustomizationEntity>> =
        dao.observeAppCustomizations().map { list -> list.associateBy { it.componentKey } }

    val smartFeedCardsFlow: Flow<List<SmartFeedCardState>> =
        dao.observeSmartFeedCards().map { entities ->
            if (entities.isEmpty()) defaultSmartFeedCards()
            else entities.mapNotNull { entity ->
                val type = runCatching { SmartFeedCardType.valueOf(entity.cardType) }.getOrNull()
                    ?: return@mapNotNull null
                SmartFeedCardState(type, entity.orderIndex, entity.isCollapsed, entity.isEnabled)
            }.sortedBy { it.orderIndex }
        }

    suspend fun seedInitialHomeIfEmpty(installedApps: List<AppEntry>, dockCount: Int, columns: Int, rows: Int) {
        val existing = dao.getHomeItemsOnce()
        if (existing.isNotEmpty() || installedApps.isEmpty()) return

        val dockApps = installedApps.take(dockCount)
        val gridApps = installedApps.drop(dockCount).take(8)
        val entities = mutableListOf<HomeItemEntity>()

        dockApps.forEachIndexed { idx, app ->
            entities += HomeItemEntity(
                id = "dock_${UUID.randomUUID()}",
                type = "APP",
                pageIndex = 0,
                cellX = 0,
                cellY = 0,
                spanX = 1,
                spanY = 1,
                inDock = true,
                dockIndex = idx,
                componentKey = app.componentKey,
                packageName = app.packageName,
                className = app.className,
                userSerial = app.userSerial,
                label = app.label,
                appWidgetId = -1,
                shortcutId = null,
                placeholderUntilEpochMs = null
            )
        }

        val placed = mutableListOf<HomeItem>()
        for (app in gridApps) {
            val cell = GridPlacementEngine.findFirstAvailableCell(
                items = placed,
                columns = columns,
                rows = rows,
                preferredPage = 0,
                reservedTopRowsOnPage0 = 2
            )
            val id = "home_${UUID.randomUUID()}"
            placed += HomeItem.App(
                id = id,
                pageIndex = cell.pageIndex,
                cellX = cell.x,
                cellY = cell.y,
                componentKey = app.componentKey,
                packageName = app.packageName,
                className = app.className,
                userSerial = app.userSerial,
                fallbackLabel = app.label
            )
            entities += HomeItemEntity(
                id = id,
                type = "APP",
                pageIndex = cell.pageIndex,
                cellX = cell.x,
                cellY = cell.y,
                spanX = 1,
                spanY = 1,
                inDock = false,
                dockIndex = -1,
                componentKey = app.componentKey,
                packageName = app.packageName,
                className = app.className,
                userSerial = app.userSerial,
                label = app.label,
                appWidgetId = -1,
                shortcutId = null,
                placeholderUntilEpochMs = null
            )
        }
        dao.upsertHomeItems(entities)
    }

    suspend fun saveLayout(items: List<HomeItem>) {
        val entities = mutableListOf<HomeItemEntity>()
        val folderChildren = mutableListOf<FolderChildEntity>()
        for (item in items) {
            when (item) {
                is HomeItem.App -> entities += HomeItemEntity(
                    id = item.id,
                    type = "APP",
                    pageIndex = item.pageIndex,
                    cellX = item.cellX,
                    cellY = item.cellY,
                    spanX = 1,
                    spanY = 1,
                    inDock = item.inDock,
                    dockIndex = item.dockIndex,
                    componentKey = item.componentKey,
                    packageName = item.packageName,
                    className = item.className,
                    userSerial = item.userSerial,
                    label = item.fallbackLabel,
                    appWidgetId = -1,
                    shortcutId = null,
                    placeholderUntilEpochMs = item.placeholderUntilEpochMs
                )
                is HomeItem.Folder -> {
                    entities += HomeItemEntity(
                        id = item.id,
                        type = "FOLDER",
                        pageIndex = item.pageIndex,
                        cellX = item.cellX,
                        cellY = item.cellY,
                        spanX = 1,
                        spanY = 1,
                        inDock = item.inDock,
                        dockIndex = item.dockIndex,
                        componentKey = null,
                        packageName = null,
                        className = null,
                        userSerial = 0L,
                        label = item.title,
                        appWidgetId = -1,
                        shortcutId = null,
                        placeholderUntilEpochMs = null,
                        folderColor = item.folderTint.name
                    )
                    item.children.forEachIndexed { idx, child ->
                        folderChildren += FolderChildEntity(
                            id = child.id,
                            folderId = item.id,
                            orderIndex = idx,
                            componentKey = child.componentKey,
                            packageName = child.packageName,
                            className = child.className,
                            userSerial = child.userSerial,
                            label = child.label
                        )
                    }
                }
                is HomeItem.Widget -> entities += HomeItemEntity(
                    id = item.id,
                    type = "WIDGET",
                    pageIndex = item.pageIndex,
                    cellX = item.cellX,
                    cellY = item.cellY,
                    spanX = item.spanX,
                    spanY = item.spanY,
                    inDock = false,
                    dockIndex = -1,
                    componentKey = item.providerComponent,
                    packageName = null,
                    className = null,
                    userSerial = 0L,
                    label = "Widget",
                    appWidgetId = item.appWidgetId,
                    shortcutId = null,
                    placeholderUntilEpochMs = null
                )
                is HomeItem.PinnedShortcut -> entities += HomeItemEntity(
                    id = item.id,
                    type = "SHORTCUT",
                    pageIndex = item.pageIndex,
                    cellX = item.cellX,
                    cellY = item.cellY,
                    spanX = 1,
                    spanY = 1,
                    inDock = item.inDock,
                    dockIndex = item.dockIndex,
                    componentKey = null,
                    packageName = item.packageName,
                    className = null,
                    userSerial = item.userSerial,
                    label = item.label,
                    appWidgetId = -1,
                    shortcutId = item.shortcutId,
                    placeholderUntilEpochMs = item.placeholderUntilEpochMs
                )
            }
        }
        dao.replaceHomeLayout(entities, folderChildren)
    }

    /**
     * Reconciles persisted home items with currently available apps.
     * Missing apps enter a 72-hour placeholder grace window rather than disappearing
     * permanently during app updates or work-profile restarts.
     */
    suspend fun reconcileMissingApps(installedKeys: Set<String>, nowEpochMs: Long) {
        if (installedKeys.isEmpty()) return
        val current = dao.getHomeItemsOnce()
        var dirty = false
        val updated = current.mapNotNull { entity ->
            if (entity.type != "APP") return@mapNotNull entity
            val key = entity.componentKey ?: return@mapNotNull null
            if (installedKeys.contains(key)) {
                if (entity.placeholderUntilEpochMs != null) {
                    dirty = true
                    entity.copy(placeholderUntilEpochMs = null)
                } else entity
            } else {
                val grace = entity.placeholderUntilEpochMs
                if (grace == null) {
                    dirty = true
                    entity.copy(placeholderUntilEpochMs = nowEpochMs + PLACEHOLDER_GRACE_MS)
                } else if (nowEpochMs > grace) {
                    dirty = true
                    null // Grace window expired
                } else {
                    entity
                }
            }
        }
        if (dirty) {
            dao.replaceHomeLayout(updated, dao.getFolderChildrenOnce())
        }
    }

    suspend fun updateAppCustomization(
        componentKey: String,
        customLabel: String? = null,
        customIconUri: String? = null,
        isHidden: Boolean? = null,
        isLocked: Boolean? = null,
        lastUsedEpochMs: Long? = null
    ) {
        val current = dao.getAppCustomizationsOnce().find { it.componentKey == componentKey }
            ?: AppCustomizationEntity(componentKey, null, null, false, false, 0L)
        dao.upsertAppCustomization(
            current.copy(
                customLabel = customLabel ?: current.customLabel,
                customIconUri = customIconUri ?: current.customIconUri,
                isHidden = isHidden ?: current.isHidden,
                isLocked = isLocked ?: current.isLocked,
                lastUsedEpochMs = lastUsedEpochMs ?: current.lastUsedEpochMs
            )
        )
    }

    suspend fun clearCustomLabel(componentKey: String) {
        val current = dao.getAppCustomizationsOnce().find { it.componentKey == componentKey } ?: return
        dao.upsertAppCustomization(current.copy(customLabel = null))
    }

    suspend fun clearCustomIcon(componentKey: String) {
        val current = dao.getAppCustomizationsOnce().find { it.componentKey == componentKey } ?: return
        dao.upsertAppCustomization(current.copy(customIconUri = null))
    }

    suspend fun saveSmartFeedCards(cards: List<SmartFeedCardState>) {
        dao.upsertSmartFeedCards(
            cards.mapIndexed { idx, c ->
                SmartFeedCardEntity(c.type.name, idx, c.isCollapsed, c.isEnabled)
            }
        )
    }

    suspend fun exportBackup(preferences: LauncherPreferences, smartFeedCards: List<SmartFeedCardState> = emptyList()): LauncherBackupPayload {
        val items = dao.getHomeItemsOnce().map {
            BackupHomeItemDto(
                id = it.id, type = it.type, pageIndex = it.pageIndex,
                cellX = it.cellX, cellY = it.cellY, spanX = it.spanX, spanY = it.spanY,
                inDock = it.inDock, dockIndex = it.dockIndex,
                componentKey = it.componentKey, packageName = it.packageName,
                className = it.className, userSerial = it.userSerial,
                label = it.label, shortcutId = it.shortcutId,
                folderColor = it.folderColor
            )
        }
        val children = dao.getFolderChildrenOnce().map {
            BackupFolderChildDto(
                id = it.id, folderId = it.folderId, orderIndex = it.orderIndex,
                componentKey = it.componentKey, packageName = it.packageName,
                className = it.className, userSerial = it.userSerial, label = it.label
            )
        }
        val customs = dao.getAppCustomizationsOnce().map {
            BackupCustomizationDto(
                componentKey = it.componentKey,
                customLabel = it.customLabel,
                customIconUri = it.customIconUri,
                isHidden = it.isHidden,
                isLocked = it.isLocked
            )
        }
        val feedDtos = smartFeedCards.map {
            BackupSmartFeedCardDto(
                cardType = it.type.name,
                orderIndex = it.orderIndex,
                isCollapsed = it.isCollapsed,
                isEnabled = it.isEnabled
            )
        }
        return LauncherBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            preferences = preferences,
            homeItems = items,
            folderChildren = children,
            customizations = customs,
            smartFeedCards = feedDtos
        )
    }

    suspend fun restoreBackup(payload: LauncherBackupPayload) {
        val items = payload.homeItems.filter { it.type != "WIDGET" }.map {
            HomeItemEntity(
                id = it.id, type = it.type, pageIndex = it.pageIndex,
                cellX = it.cellX, cellY = it.cellY, spanX = it.spanX, spanY = it.spanY,
                inDock = it.inDock, dockIndex = it.dockIndex,
                componentKey = it.componentKey, packageName = it.packageName,
                className = it.className, userSerial = it.userSerial,
                label = it.label, appWidgetId = -1, shortcutId = it.shortcutId,
                placeholderUntilEpochMs = null,
                folderColor = it.folderColor
            )
        }
        val children = payload.folderChildren.map {
            FolderChildEntity(
                id = it.id, folderId = it.folderId, orderIndex = it.orderIndex,
                componentKey = it.componentKey, packageName = it.packageName,
                className = it.className, userSerial = it.userSerial, label = it.label
            )
        }
        dao.replaceHomeLayout(items, children)
        dao.clearAppCustomizations()
        dao.upsertAppCustomizations(
            payload.customizations.map {
                AppCustomizationEntity(
                    componentKey = it.componentKey,
                    customLabel = it.customLabel,
                    customIconUri = it.customIconUri,
                    isHidden = it.isHidden,
                    isLocked = it.isLocked,
                    lastUsedEpochMs = 0L
                )
            }
        )
        if (payload.smartFeedCards.isNotEmpty()) {
            dao.clearSmartFeedCards()
            dao.upsertSmartFeedCards(
                payload.smartFeedCards.map {
                    SmartFeedCardEntity(it.cardType, it.orderIndex, it.isCollapsed, it.isEnabled)
                }
            )
        }
    }

    suspend fun clearLayout() {
        dao.replaceHomeLayout(emptyList(), emptyList())
        dao.clearAppCustomizations()
        dao.clearSmartFeedCards()
    }

    private fun defaultSmartFeedCards(): List<SmartFeedCardState> = listOf(
        SmartFeedCardState(SmartFeedCardType.CALENDAR, 0, isCollapsed = false, isEnabled = true),
        SmartFeedCardState(SmartFeedCardType.MEDIA, 1, isCollapsed = false, isEnabled = true),
        SmartFeedCardState(SmartFeedCardType.BATTERY_TOGGLES, 2, isCollapsed = false, isEnabled = true),
        SmartFeedCardState(SmartFeedCardType.RECENT_APPS, 3, isCollapsed = false, isEnabled = true)
    )

    private fun HomeItemEntity.toDomain(children: List<FolderChildEntity>): HomeItem? {
        return when (type) {
        "APP" -> HomeItem.App(
            id = id, pageIndex = pageIndex, cellX = cellX, cellY = cellY,
            inDock = inDock, dockIndex = dockIndex,
            componentKey = componentKey ?: return null,
            packageName = packageName ?: return null,
            className = className ?: return null,
            userSerial = userSerial, fallbackLabel = label,
            placeholderUntilEpochMs = placeholderUntilEpochMs
        )
        "FOLDER" -> HomeItem.Folder(
            id = id, pageIndex = pageIndex, cellX = cellX, cellY = cellY,
            inDock = inDock, dockIndex = dockIndex,
            title = label,
            children = children.sortedBy { it.orderIndex }.map {
                FolderChildItem(
                    id = it.id, componentKey = it.componentKey,
                    packageName = it.packageName, className = it.className,
                    userSerial = it.userSerial, label = it.label, orderIndex = it.orderIndex
                )
            },
            folderTint = runCatching { FolderTint.valueOf(folderColor) }.getOrDefault(FolderTint.WHITE)
        )
        "WIDGET" -> if (appWidgetId != -1) {
            HomeItem.Widget(
                id = id, pageIndex = pageIndex, cellX = cellX, cellY = cellY,
                spanX = spanX.coerceAtLeast(1), spanY = spanY.coerceAtLeast(1),
                appWidgetId = appWidgetId, providerComponent = componentKey.orEmpty()
            )
        } else null
        "SHORTCUT" -> HomeItem.PinnedShortcut(
            id = id, pageIndex = pageIndex, cellX = cellX, cellY = cellY,
            inDock = inDock, dockIndex = dockIndex,
            packageName = packageName ?: return null,
            shortcutId = shortcutId ?: return null,
            userSerial = userSerial, label = label,
            placeholderUntilEpochMs = placeholderUntilEpochMs
        )
        else -> null
        }
    }
}
