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
        require(columns > 0) { "Grid columns must be positive" }
        require(rows > 0) { "Grid rows must be positive" }
        require(spanX in 1..columns) { "Widget width exceeds grid bounds" }
        require(spanY in 1..rows) { "Widget height exceeds grid bounds" }

        var page = preferredPage.coerceAtLeast(0)

        while (true) {
            val firstY = if (page == 0) {
                reservedTopRowsOnPage0.coerceAtLeast(0)
            } else {
                0
            }
            val lastY = rows - spanY

            if (firstY <= lastY) {
                for (y in firstY..lastY) {
                    for (x in 0..(columns - spanX)) {
                        if (!isCellOccupied(items, page, x, y, spanX, spanY)) {
                            return GridCell(page, x, y)
                        }
                    }
                }
            }

            check(page < Int.MAX_VALUE) { "No available home page index" }
            page++
        }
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
        if (pageIndex < 0 || columns <= 0 || rows <= 0) return null
        if (spanX !in 1..columns || spanY !in 1..rows) return null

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
        if (columns <= 0 || rows <= 0) return items
        if (dragged.spanX !in 1..columns || dragged.spanY !in 1..rows) return items
        if (targetPage < 0 || targetPage == Int.MAX_VALUE) return items

        val clampedX = targetX.coerceIn(0, columns - dragged.spanX)
        val clampedY = targetY.coerceIn(0, rows - dragged.spanY)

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
            if (collider.spanX !in 1..columns || collider.spanY !in 1..rows) continue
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
        if (dockCapacity <= 0) return items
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

        if (columns <= 0 || rows <= 0) return items
        if (widget.cellX !in 0 until columns || widget.cellY !in 0 until rows) return items
        if (newSpanX <= 0 || newSpanY <= 0) return items

        val maxSpanX = columns - widget.cellX
        val maxSpanY = rows - widget.cellY
        if (maxSpanX <= 0 || maxSpanY <= 0) return items

        val clampedSpanX = newSpanX.coerceIn(1, maxSpanX)
        val clampedSpanY = newSpanY.coerceIn(1, maxSpanY)

        val conflict = isCellOccupied(
            items, widget.pageIndex, widget.cellX, widget.cellY,
            clampedSpanX, clampedSpanY, excludeId = widgetId
        )
        if (conflict) return items

        return items.map {
            if (it.id == widgetId) {
                widget.copy(spanX = clampedSpanX, spanY = clampedSpanY)
            } else {
                it
            }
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

    fun reorderPage(items: List<HomeItem>, fromPage: Int, toPage: Int): List<HomeItem> {
        if (fromPage == toPage || fromPage < 0 || toPage < 0) return items
        return items.map { item ->
            if (item.inDock) return@map item
            val nextPage = when {
                item.pageIndex == fromPage -> toPage
                fromPage < toPage && item.pageIndex in (fromPage + 1)..toPage -> item.pageIndex - 1
                fromPage > toPage && item.pageIndex in toPage until fromPage -> item.pageIndex + 1
                else -> item.pageIndex
            }
            if (nextPage == item.pageIndex) item else moveToPage(item, nextPage)
        }
    }

    fun deletePage(items: List<HomeItem>, pageToDelete: Int): List<HomeItem> {
        if (pageToDelete < 0) return items
        return items.mapNotNull { item ->
            if (item.inDock) return@mapNotNull item
            when {
                item.pageIndex == pageToDelete -> null
                item.pageIndex > pageToDelete -> moveToPage(item, item.pageIndex - 1)
                else -> item
            }
        }
    }

    fun groupItemsIntoFolder(items: List<HomeItem>, selectedIds: Set<String>): List<HomeItem> {
        if (selectedIds.size < 2) return items
        val selectedApps = items.filter { it.id in selectedIds && it is HomeItem.App }.filterIsInstance<HomeItem.App>()
        if (selectedApps.size < 2) return items
        val anchor = selectedApps.first()
        val folder = HomeItem.Folder(
            id = "folder_${UUID.randomUUID()}",
            pageIndex = anchor.pageIndex,
            cellX = anchor.cellX,
            cellY = anchor.cellY,
            inDock = anchor.inDock,
            dockIndex = anchor.dockIndex,
            title = "Folder",
            children = selectedApps.mapIndexed { idx, app ->
                FolderChildItem(
                    id = app.id,
                    componentKey = app.componentKey,
                    packageName = app.packageName,
                    className = app.className,
                    userSerial = app.userSerial,
                    label = app.fallbackLabel,
                    orderIndex = idx
                )
            }
        )
        val consumedIds = selectedApps.map { it.id }.toSet()
        return items.filterNot { it.id in consumedIds } + folder
    }

    private fun moveToPage(item: HomeItem, page: Int): HomeItem = when (item) {
        is HomeItem.App -> item.copy(pageIndex = page)
        is HomeItem.Folder -> item.copy(pageIndex = page)
        is HomeItem.Widget -> item.copy(pageIndex = page)
        is HomeItem.PinnedShortcut -> item.copy(pageIndex = page)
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
