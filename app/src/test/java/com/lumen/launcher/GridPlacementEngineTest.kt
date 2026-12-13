package com.lumen.launcher

import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.usecase.GridPlacementEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridPlacementEngineTest {

    private fun appItem(id: String, page: Int, x: Int, y: Int, pkg: String = "com.example.$id"): HomeItem.App =
        HomeItem.App(
            id = id,
            pageIndex = page,
            cellX = x,
            cellY = y,
            componentKey = "$pkg/.Main#0",
            packageName = pkg,
            className = ".Main",
            userSerial = 0L,
            fallbackLabel = id
        )

    @Test
    fun `dropping app onto another app creates a folder`() {
        val a = appItem("a", 0, 1, 2)
        val b = appItem("b", 0, 2, 2)
        val result = GridPlacementEngine.dropItemOnGrid(
            items = listOf(a, b),
            draggedId = "a",
            targetPage = 0,
            targetX = 2,
            targetY = 2,
            columns = 5,
            rows = 6
        )

        assertEquals(1, result.size)
        val folder = result.first() as HomeItem.Folder
        assertEquals(2, folder.cellX)
        assertEquals(2, folder.cellY)
        assertEquals(2, folder.children.size)
    }

    @Test
    fun `dropping widget over occupied app reflows the app to nearest free cell`() {
        val app = appItem("a", 0, 1, 2)
        val widget = HomeItem.Widget(
            id = "w1", pageIndex = 0, cellX = 0, cellY = 4, spanX = 2, spanY = 2,
            appWidgetId = 12, providerComponent = "com.weather/.Widget"
        )
        val result = GridPlacementEngine.dropItemOnGrid(
            items = listOf(app, widget),
            draggedId = "w1",
            targetPage = 0,
            targetX = 0,
            targetY = 2,
            columns = 5,
            rows = 6,
            allowFolderMerge = false
        )

        val movedWidget = result.find { it.id == "w1" } as HomeItem.Widget
        val reflowedApp = result.find { it.id == "a" } as HomeItem.App
        assertEquals(0, movedWidget.cellX)
        assertEquals(2, movedWidget.cellY)
        assertFalse(
            GridPlacementEngine.rectsOverlap(
                movedWidget.cellX, movedWidget.cellY, movedWidget.spanX, movedWidget.spanY,
                reflowedApp.cellX, reflowedApp.cellY, 1, 1
            )
        )
    }

    @Test
    fun `widget resize rejects collision with existing item`() {
        val widget = HomeItem.Widget(
            id = "w1", pageIndex = 0, cellX = 0, cellY = 2, spanX = 2, spanY = 1,
            appWidgetId = 5, providerComponent = "com.cal/.Widget"
        )
        val blocker = appItem("b", 0, 2, 2)
        val result = GridPlacementEngine.resizeWidget(
            items = listOf(widget, blocker),
            widgetId = "w1",
            newSpanX = 3,
            newSpanY = 1,
            columns = 5,
            rows = 6
        )
        val unchanged = result.find { it.id == "w1" } as HomeItem.Widget
        assertEquals(2, unchanged.spanX)
    }

    @Test
    fun `dock drop swaps existing dock item back to grid cell`() {
        val gridApp = appItem("g1", 0, 3, 4)
        val dockApp = appItem("d1", 0, 0, 0).copy(inDock = true, dockIndex = 1)
        val result = GridPlacementEngine.dropItemInDock(
            items = listOf(gridApp, dockApp),
            draggedId = "g1",
            targetDockIndex = 1,
            dockCapacity = 5
        )
        // Two apps dropped on dock slot merge into dock folder
        assertEquals(1, result.size)
        val dockItem = result.first()
        assertTrue(dockItem.inDock)
        assertEquals(1, dockItem.dockIndex)
    }

    @Test
    fun `findFirstAvailableCell skips reserved hero clock rows on page 0`() {
        val cell = GridPlacementEngine.findFirstAvailableCell(
            items = emptyList(),
            columns = 5,
            rows = 6,
            preferredPage = 0,
            reservedTopRowsOnPage0 = 2
        )
        assertEquals(0, cell.pageIndex)
        assertEquals(0, cell.x)
        assertEquals(2, cell.y)
    }

    @Test
    fun `findFirstAvailableCell continues beyond sixteen full pages`() {
        val occupied = (0 until 16).flatMap { page ->
            (0 until 2).flatMap { y ->
                (0 until 2).map { x ->
                    appItem("p${page}_${x}_$y", page, x, y)
                }
            }
        }

        val cell = GridPlacementEngine.findFirstAvailableCell(
            items = occupied,
            columns = 2,
            rows = 2,
            preferredPage = 0,
            reservedTopRowsOnPage0 = 0
        )

        assertEquals(16, cell.pageIndex)
        assertEquals(0, cell.x)
        assertEquals(0, cell.y)
    }

    @Test
    fun `findFirstAvailableCell rejects invalid grid dimensions`() {
        val result = runCatching {
            GridPlacementEngine.findFirstAvailableCell(
                items = emptyList(),
                columns = 0,
                rows = 4
            )
        }

        assertTrue(result.isFailure)
    }

    @Test
    fun `findFirstAvailableCell rejects widget spans larger than grid`() {
        val result = runCatching {
            GridPlacementEngine.findFirstAvailableCell(
                items = emptyList(),
                columns = 4,
                rows = 4,
                spanX = 5,
                spanY = 2
            )
        }

        assertTrue(result.isFailure)
    }


    @Test
    fun `resizeWidget safely rejects widget outside grid bounds`() {
        val widget = HomeItem.Widget(
            id = "bad", pageIndex = 0, cellX = 5, cellY = 2,
            spanX = 1, spanY = 1, appWidgetId = 9,
            providerComponent = "com.example/.Widget"
        )
        val result = GridPlacementEngine.resizeWidget(
            listOf(widget), "bad", 2, 2, 5, 6
        )
        assertEquals(listOf(widget), result)
    }

    @Test
    fun `resizeWidget rejects non positive grid dimensions`() {
        val widget = HomeItem.Widget(
            id = "w", pageIndex = 0, cellX = 0, cellY = 0,
            spanX = 1, spanY = 1, appWidgetId = 10,
            providerComponent = "com.example/.Widget"
        )
        val result = GridPlacementEngine.resizeWidget(
            listOf(widget), "w", 2, 2, 0, 5
        )
        assertEquals(listOf(widget), result)
    }

    @Test
    fun `resizeWidget rejects non positive requested spans`() {
        val widget = HomeItem.Widget(
            id = "w", pageIndex = 0, cellX = 0, cellY = 0,
            spanX = 1, spanY = 1, appWidgetId = 11,
            providerComponent = "com.example/.Widget"
        )
        val result = GridPlacementEngine.resizeWidget(
            listOf(widget), "w", 0, 2, 5, 6
        )
        assertEquals(listOf(widget), result)
    }

    @Test
    fun `findNearestFreeCell rejects invalid spans`() {
        val result = GridPlacementEngine.findNearestFreeCell(
            items = emptyList(),
            pageIndex = 0,
            targetX = 0,
            targetY = 0,
            columns = 5,
            rows = 6,
            spanX = 6,
            spanY = 1
        )
        assertEquals(null, result)
    }

    @Test
    fun `dropItemInDock safely ignores zero dock capacity`() {
        val app = appItem("a", 0, 1, 2)
        val result = GridPlacementEngine.dropItemInDock(
            items = listOf(app),
            draggedId = "a",
            targetDockIndex = 0,
            dockCapacity = 0
        )
        assertEquals(listOf(app), result)
    }

    @Test
    fun `deletePage removes its items and shifts later pages without changing dock`() {
        val pageZero = appItem("p0", 0, 0, 2)
        val pageOne = appItem("p1", 1, 0, 0)
        val pageTwo = appItem("p2", 2, 0, 0)
        val dock = appItem("dock", 0, 0, 0).copy(inDock = true, dockIndex = 0)
        val result = GridPlacementEngine.deletePage(
            listOf(pageZero, pageOne, pageTwo, dock),
            pageToDelete = 1
        )

        assertEquals(listOf(pageZero, pageTwo.copy(pageIndex = 1), dock), result)
    }

    @Test
    fun `findNearestFreeCell rejects negative page index`() {
        val result = GridPlacementEngine.findNearestFreeCell(
            items = emptyList(),
            pageIndex = -1,
            targetX = 0,
            targetY = 0,
            columns = 5,
            rows = 6
        )
        assertEquals(null, result)
    }

}
