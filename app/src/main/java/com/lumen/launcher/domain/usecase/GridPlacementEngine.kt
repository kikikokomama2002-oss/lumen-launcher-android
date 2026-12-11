package com.lumen.launcher.domain.usecase

import com.lumen.launcher.domain.model.FolderChildItem
import com.lumen.launcher.domain.model.HomeItem
import java.util.UUID
import kotlin.math.abs

data class GridCell(val pageIndex: Int, val x: Int, val y: Int)

/**
 * Pure deterministic grid engine handling placement, overlap reflow,
 * folder creation/merging, dock placement, and widget resize validation.
 */
object GridPlacementEngine {

    fun isCellOccupied(
        items: List<HomeItem>,
        pageIndex: Int,
        x: Int,
        y: Int,
        spanX: Int = 1,
        spanY: Int = 1,
        excludeId: String? = null
    ): Boolean {
        return items.any { item ->
            if (item.inDock || item.id == excludeId || item.pageIndex != pageIndex) return@any false
            rectsOverlap(
                x, y, spanX, spanY,
                item.cellX, item.cellY, item.spanX, item.spanY
            )
        }
    }

    fun rectsOverlap(
        ax: Int, ay: Int, aw: Int, ah: Int,
        bx: Int, by: Int, bw: Int, bh: Int
    ): Boolean {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    }

    fun findFirstAvailableCell(
        items: List<HomeItem>,
        columns: Int,
        rows: Int,
        spanX: Int = 1,
        spanY: Int = 1,
        preferredPage: Int = 0,
        reservedTopRowsOnPage0: Int = 2
    ): GridCell {
        var page = preferredPage.coerceAtLeast(0)
        while (page < 16) {
            val startY = if (page == 0) reservedTopRowsOnPage0.coerceAtMost(rows - 1) else 0
            for (y in startY..(rows - spanY)) {
                for (x in 0..(columns - spanX)) {
                    if (!isCellOccupied(items, page, x, y, spanX, spanY)) {
                        return GridCell(page, x, y)
                    }
                }
            }
            page++
        }
        return GridCell(preferredPage + 1, 0, 0)
    }

    fun findNearestFreeCell(
        items: List<HomeItem>,
        pageIndex: Int,
        targetX: Int,
        targetY: Int,
        columns: Int,
        rows: Int,
        spanX: Int = 1,
        spanY: Int = 1,
        excludeId: String? = null
    ): GridCell? {
        var bestCell: GridCell? = null
        var bestDist = Int.MAX_VALUE
        for (y in 0..(rows - spanY)) {
            for (x in 0..(columns - spanX)) {
                if (!isCellOccupied(items, pageIndex, x, y, spanX, spanY, excludeId)) {
                    val dist = abs(x - targetX) + abs(y - targetY)
                    if (dist < bestDist) {
                        bestDist = dist
                        bestCell = GridCell(pageIndex, x, y)
                    }
                }
            }
        }
        return bestCell
    }

    /**
     * Moves [draggedId] to ([targetPage], [targetX], [targetY]) with automatic neighbor reflow
     * or folder merge when dropped directly onto another 1x1 app or folder.
     */
    fun dropItemOnGrid(
        items: List<HomeItem>,
        draggedId: String,
        targetPage: Int,
        targetX: Int,
        targetY: Int,
        columns: Int,
        rows: Int,
        allowFolderMerge: Boolean = true
    ): List<HomeItem> {
        val dragged = items.find { it.id == draggedId } ?: return items
        val clampedX = targetX.coerceIn(0, (columns - dragged.spanX).coerceAtLeast(0))
        val clampedY = targetY.coerceIn(0, (rows - dragged.spanY).coerceAtLeast(0))

        // Check direct 1x1 overlap for folder creation/merge
        if (allowFolderMerge && dragged is HomeItem.App) {
            val targetItem = items.find {
                !it.inDock && it.id != draggedId && it.pageIndex == targetPage &&
                    it.cellX == clampedX && it.cellY == clampedY
            }
            if (targetItem is HomeItem.App) {
                return mergeTwoAppsIntoFolder(items, dragged, targetItem, targetPage, clampedX, clampedY)
            }
            if (targetItem is HomeItem.Folder) {
                return addAppToFolder(items, dragged, targetItem)
            }
        }

        val updated = items.toMutableList()
        val draggedIdx = updated.indexOfFirst { it.id == draggedId }
        val moved = moveToGridPosition(dragged, targetPage, clampedX, clampedY)
        updated[draggedIdx] = moved

        // Reflow any colliding items to nearest free cells
        val colliding = updated.filter {
            !it.inDock && it.id != draggedId && it.pageIndex == targetPage &&
                rectsOverlap(clampedX, clampedY, moved.spanX, moved.spanY, it.cellX, it.cellY, it.spanX, it.spanY)
        }
        for (collider in colliding) {
            val free = findNearestFreeCell(
                updated, targetPage, collider.cellX, collider.cellY,
                columns, rows, collider.spanX, collider.spanY, excludeId = collider.id
            ) ?: findFirstAvailableCell(updated, columns, rows, collider.spanX, collider.spanY, targetPage + 1, 0)
            val idx = updated.indexOfFirst { it.id == collider.id }
            if (idx >= 0) {
                updated[idx] = moveToGridPosition(collider, free.pageIndex, free.x, free.y)
            }
        }
        return updated
    }

    fun dropItemInDock(
        items: List<HomeItem>,
        draggedId: String,
        targetDockIndex: Int,
        dockCapacity: Int
    ): List<HomeItem> {
        val dragged = items.find { it.id == draggedId } ?: return items
        if (dragged is HomeItem.Widget) return items
        val clampedIndex = targetDockIndex.coerceIn(0, dockCapacity - 1)
        val existing = items.find { it.inDock && it.dockIndex == clampedIndex && it.id != draggedId }

        if (existing is HomeItem.App && dragged is HomeItem.App) {
            // Merge into dock folder
            val folder = HomeItem.Folder(
                id = "folder_${UUID.randomUUID()}",
                pageIndex = 0,
                cellX = 0,
                cellY = 0,
                inDock = true,
                dockIndex = clampedIndex,
                title = "Folder",
                children = listOf(
                    FolderChildItem(
                        id = existing.id,
                        componentKey = existing.componentKey,
                        packageName = existing.packageName,
                        className = existing.className,
                        userSerial = existing.userSerial,
                        label = existing.fallbackLabel,
                        orderIndex = 0
                    ),
                    FolderChildItem(
                        id = dragged.id,
                        componentKey = dragged.componentKey,
                        packageName = dragged.packageName,
                        className = dragged.className,
                        userSerial = dragged.userSerial,
                        label = dragged.fallbackLabel,
                        orderIndex = 1
                    )
                )
            )
            return items.filterNot { it.id == dragged.id || it.id == existing.id } + folder
        }

        if (existing is HomeItem.Folder && dragged is HomeItem.App) {
            return addAppToFolder(items, dragged, existing)
        }

        val updated = items.toMutableList()
        val draggedIdx = updated.indexOfFirst { it.id == draggedId }
        updated[draggedIdx] = moveToDockPosition(dragged, clampedIndex)

        if (existing != null) {
            val existingIdx = updated.indexOfFirst { it.id == existing.id }
            if (dragged.inDock) {
                updated[existingIdx] = moveToDockPosition(existing, dragged.dockIndex)
            } else {
                // Swap existing dock item back to dragged item's previous grid cell
                updated[existingIdx] = moveToGridPosition(existing, dragged.pageIndex, dragged.cellX, dragged.cellY)
            }
        }
        return updated
    }

    fun resizeWidget(
        items: List<HomeItem>,
        widgetId: String,
        newSpanX: Int,
        newSpanY: Int,
        columns: Int,
        rows: Int
    ): List<HomeItem> {
        val widget = items.find { it.id == widgetId } as? HomeItem.Widget ?: return items
        val clampedSpanX = newSpanX.coerceIn(1, columns - widget.cellX)
        val clampedSpanY = newSpanY.coerceIn(1, rows - widget.cellY)
        val conflict = isCellOccupied(
            items, widget.pageIndex, widget.cellX, widget.cellY,
            clampedSpanX, clampedSpanY, excludeId = widgetId
        )
        if (conflict) return items
        return items.map {
            if (it.id == widgetId) widget.copy(spanX = clampedSpanX, spanY = clampedSpanY) else it
        }
    }

    private fun mergeTwoAppsIntoFolder(
        items: List<HomeItem>,
        dragged: HomeItem.App,
        target: HomeItem.App,
        pageIndex: Int,
        x: Int,
        y: Int
    ): List<HomeItem> {
        val folder = HomeItem.Folder(
            id = "folder_${UUID.randomUUID()}",
            pageIndex = pageIndex,
            cellX = x,
            cellY = y,
            inDock = target.inDock,
            dockIndex = target.dockIndex,
            title = "Folder",
            children = listOf(
                FolderChildItem(
                    id = target.id,
                    componentKey = target.componentKey,
                    packageName = target.packageName,
                    className = target.className,
                    userSerial = target.userSerial,
                    label = target.fallbackLabel,
                    orderIndex = 0
                ),
                FolderChildItem(
                    id = dragged.id,
                    componentKey = dragged.componentKey,
                    packageName = dragged.packageName,
                    className = dragged.className,
                    userSerial = dragged.userSerial,
                    label = dragged.fallbackLabel,
                    orderIndex = 1
                )
            )
        )
        return items.filterNot { it.id == dragged.id || it.id == target.id } + folder
    }

    private fun addAppToFolder(
        items: List<HomeItem>,
        dragged: HomeItem.App,
        folder: HomeItem.Folder
    ): List<HomeItem> {
        if (folder.children.any { it.componentKey == dragged.componentKey }) {
            return items.filterNot { it.id == dragged.id }
        }
        val nextOrder = (folder.children.maxOfOrNull { it.orderIndex } ?: -1) + 1
        val newChild = FolderChildItem(
            id = dragged.id,
            componentKey = dragged.componentKey,
            packageName = dragged.packageName,
            className = dragged.className,
            userSerial = dragged.userSerial,
            label = dragged.fallbackLabel,
            orderIndex = nextOrder
        )
        return items.filterNot { it.id == dragged.id }.map {
            if (it.id == folder.id) folder.copy(children = folder.children + newChild) else it
        }
    }

    private fun moveToGridPosition(item: HomeItem, page: Int, x: Int, y: Int): HomeItem = when (item) {
        is HomeItem.App -> item.copy(pageIndex = page, cellX = x, cellY = y, inDock = false, dockIndex = -1)
        is HomeItem.Folder -> item.copy(pageIndex = page, cellX = x, cellY = y, inDock = false, dockIndex = -1)
        is HomeItem.Widget -> item.copy(pageIndex = page, cellX = x, cellY = y)
        is HomeItem.PinnedShortcut -> item.copy(pageIndex = page, cellX = x, cellY = y, inDock = false, dockIndex = -1)
    }

    private fun moveToDockPosition(item: HomeItem, dockIndex: Int): HomeItem = when (item) {
        is HomeItem.App -> item.copy(inDock = true, dockIndex = dockIndex)
        is HomeItem.Folder -> item.copy(inDock = true, dockIndex = dockIndex)
        is HomeItem.PinnedShortcut -> item.copy(inDock = true, dockIndex = dockIndex)
        is HomeItem.Widget -> item
    }
}
