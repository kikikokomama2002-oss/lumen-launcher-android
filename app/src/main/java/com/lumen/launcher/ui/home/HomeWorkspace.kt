package com.lumen.launcher.ui.home

import android.content.ComponentName
import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.GestureAction
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.model.SmartFeedCardType
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.ui.LauncherUiState
import com.lumen.launcher.ui.components.FolderPreviewTile
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.IconTile
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.smartfeed.SmartFeedPage
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.LumenHaptic
import com.lumen.launcher.widgets.LumenAppWidgetHost
import com.lumen.launcher.widgets.WidgetContainerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun HomeWorkspace(
    state: LauncherUiState,
    pagerState: PagerState,
    widgetHost: LumenAppWidgetHost,
    iconLoader: IconLoaderPipeline,
    hasCalendarPermission: Boolean,
    onRequestCalendarPermission: () -> Unit,
    onLaunchApp: (AppEntry, View?, Rect?) -> Unit,
    onLaunchShortcut: (String, String, Long, View?, Rect?) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenShortcutPopup: (AppEntry, String?) -> Unit,
    onDropOnGrid: (draggedId: String, page: Int, cellX: Int, cellY: Int) -> Unit,
    onDropInDock: (draggedId: String, dockIndex: Int) -> Unit,
    onRemoveHomeItem: (String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit,
    onResizeWidget: (String, Int, Int) -> Unit,
    onToggleEditMode: (Boolean) -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onDrawerDragDelta: (Float) -> Unit,
    onDrawerDragEnd: (Float) -> Unit,
    onExecuteGesture: (GestureAction) -> Unit,
    onToggleFeedCollapse: (SmartFeedCardType) -> Unit,
    onMoveFeedCard: (SmartFeedCardType, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LumenTheme.colors
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current

    val appsByKey = remember(state.apps) { state.apps.associateBy { it.componentKey } }
    val recentApps = remember(state.apps) {
        state.apps.filter { !it.isHidden && it.lastUsedEpochMs > 0L }
            .sortedByDescending { it.lastUsedEpochMs }
    }

    var draggedItem by remember { mutableStateOf<HomeItem?>(null) }
    var dragPointerWindow by remember { mutableStateOf(Offset.Zero) }
    var gridBoundsPx by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var dockBoundsPx by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var removeZoneBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var uninstallZoneBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }

    // Edge-drag auto page switch on Android 10+ with gesture exclusion
    LaunchedEffect(draggedItem != null, dragPointerWindow) {
        val item = draggedItem ?: return@LaunchedEffect
        val edgePx = with(density) { 36.dp.toPx() }
        val screenWidth = view.width.toFloat().coerceAtLeast(1f)
        if (dragPointerWindow.x < edgePx && pagerState.currentPage > 1) {
            delay(550)
            if (draggedItem?.id == item.id) {
                HapticController.perform(view, LumenHaptic.TICK)
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
        } else if (dragPointerWindow.x > screenWidth - edgePx && pagerState.currentPage < pagerState.pageCount - 1) {
            delay(550)
            if (draggedItem?.id == item.id) {
                HapticController.perform(view, LumenHaptic.TICK)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    LaunchedEffect(draggedItem != null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            view.systemGestureExclusionRects = if (draggedItem != null) {
                val w = view.width
                val h = view.height
                val edge = with(density) { 40.dp.toPx().toInt() }
                listOf(Rect(0, 0, edge, h), Rect(w - edge, 0, w, h))
            } else emptyList()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Multi-touch pinch for overview / edit mode
            .pointerInput(state.preferences.pinchGesture) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom < 0.86f) {
                        onExecuteGesture(state.preferences.pinchGesture)
                    }
                }
            }
            // Empty canvas double tap + vertical swipe gestures
            .pointerInput(state.preferences.doubleTapGesture) {
                detectTapGestures(
                    onDoubleTap = { onExecuteGesture(state.preferences.doubleTapGesture) },
                    onLongPress = {
                        HapticController.perform(view, LumenHaptic.PICKUP)
                        onToggleEditMode(!state.isEditMode)
                    }
                )
            }
            .pointerInput(state.preferences.swipeUpGesture, state.preferences.swipeDownGesture) {
                var totalDy = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDy = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (draggedItem == null) {
                            totalDy += dragAmount
                            if (totalDy < -12f) {
                                change.consume()
                                onDrawerDragDelta(-dragAmount)
                            }
                        }
                    },
                    onDragEnd = {
                        if (totalDy < -70f) {
                            onDrawerDragEnd(-totalDy)
                        } else if (totalDy > 90f) {
                            onExecuteGesture(state.preferences.swipeDownGesture)
                        } else {
                            onDrawerDragEnd(0f)
                        }
                    },
                    onDragCancel = { onDrawerDragEnd(0f) }
                )
            }
    ) {
        // Adaptive directional top & bottom scrims over live wallpaper
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(Brush.verticalGradient(listOf(colors.topScrimColor, Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.bottomScrimColor)))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Drop Targets (Remove / Uninstall) when dragging
            AnimatedVisibility(
                visible = draggedItem != null,
                enter = fadeIn(LumenMotion.snappy(speed, reducedMotion)),
                exit = fadeOut(LumenMotion.snappy(speed, reducedMotion))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DropTargetPill(
                        label = "Remove",
                        isActive = removeZoneBounds.contains(dragPointerWindow),
                        isDanger = false,
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { removeZoneBounds = it.boundsInWindow() }
                    )
                    if (draggedItem is HomeItem.App) {
                        DropTargetPill(
                            label = "Uninstall",
                            isActive = uninstallZoneBounds.contains(dragPointerWindow),
                            isDanger = true,
                            modifier = Modifier
                                .weight(1f)
                                .onGloballyPositioned { uninstallZoneBounds = it.boundsInWindow() }
                        )
                    }
                }
            }

            // Main Pager: Page 0 = Smart Feed, Pages 1..N = Home Grid Pages
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { gridBoundsPx = it.boundsInWindow() }
            ) { pagerIdx ->
                val pageOffset = ((pagerState.currentPage - pagerIdx) + pagerState.currentPageOffsetFraction)
                val pageScale by animateFloatAsState(
                    targetValue = (1f - (abs(pageOffset) * 0.04f)).coerceIn(0.92f, 1f),
                    animationSpec = LumenMotion.gentle(speed, reducedMotion),
                    label = "pageDepthScale"
                )

                if (pagerIdx == 0) {
                    SmartFeedPage(
                        cards = state.smartFeedCards,
                        calendarEvents = state.calendarEvents,
                        hasCalendarPermission = hasCalendarPermission,
                        telemetry = state.deviceTelemetry,
                        activeMedia = state.activeMedia,
                        recentApps = recentApps,
                        preferences = state.preferences,
                        iconLoader = iconLoader,
                        onRequestCalendarPermission = onRequestCalendarPermission,
                        onToggleCollapse = onToggleFeedCollapse,
                        onMoveCard = onMoveFeedCard,
                        onLaunchApp = { app -> onLaunchApp(app, view, null) },
                        modifier = Modifier.graphicsLayer {
                            scaleX = pageScale
                            scaleY = pageScale
                            alpha = (1f - abs(pageOffset) * 0.35f).coerceIn(0.4f, 1f)
                        }
                    )
                } else {
                    val homePageIndex = pagerIdx - 1
                    val pageItems = remember(state.homeItems, homePageIndex) {
                        state.homeItems.filter { !it.inDock && it.pageIndex == homePageIndex }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .graphicsLayer {
                                scaleX = pageScale
                                scaleY = pageScale
                            }
                    ) {
                        val cols = state.preferences.gridColumns
                        val rows = state.preferences.gridRows
                        val cellW = maxWidth / cols
                        val cellH = maxHeight / rows
                        val cellWPx = with(density) { cellW.toPx() }
                        val cellHPx = with(density) { cellH.toPx() }

                        // Hero Clock on Home Page 1 (rows 0..1) when unoccupied by a widget
                        if (homePageIndex == 0 && pageItems.none { it.cellY <= 1 }) {
                            HeroClockHeader(
                                telemetry = state.deviceTelemetry,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(cellH * 2)
                            )
                        }

                        // Grid items with animated spring reflow
                        pageItems.forEach { item ->
                            val targetX by animateDpAsState(
                                targetValue = cellW * item.cellX,
                                animationSpec = LumenMotion.fluid(speed, reducedMotion),
                                label = "cellX_${item.id}"
                            )
                            val targetY by animateDpAsState(
                                targetValue = cellH * item.cellY,
                                animationSpec = LumenMotion.fluid(speed, reducedMotion),
                                label = "cellY_${item.id}"
                            )

                            val isBeingDragged = draggedItem?.id == item.id
                            var itemBounds by remember { mutableStateOf<Rect?>(null) }

                            Box(
                                modifier = Modifier
                                    .offset(x = targetX, y = targetY)
                                    .size(width = cellW * item.spanX, height = cellH * item.spanY)
                                    .graphicsLayer { alpha = if (isBeingDragged) 0.15f else 1f }
                                    .onGloballyPositioned { coords ->
                                        val b = coords.boundsInWindow()
                                        itemBounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                    }
                                    .pointerInput(item.id, cols, rows, cellWPx, cellHPx) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                HapticController.perform(view, LumenHaptic.PICKUP)
                                                draggedItem = item
                                                val b = itemBounds
                                                if (b != null) {
                                                    dragPointerWindow = Offset(b.left + localOffset.x, b.top + localOffset.y)
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragPointerWindow += dragAmount
                                            },
                                            onDragEnd = {
                                                val active = draggedItem
                                                draggedItem = null
                                                if (active != null) {
                                                    handleDrop(
                                                        item = active,
                                                        pointer = dragPointerWindow,
                                                        currentHomePage = pagerState.currentPage - 1,
                                                        cols = cols,
                                                        rows = rows,
                                                        dockCount = state.preferences.dockCount,
                                                        gridBounds = gridBoundsPx,
                                                        dockBounds = dockBoundsPx,
                                                        removeBounds = removeZoneBounds,
                                                        uninstallBounds = uninstallZoneBounds,
                                                        appsByKey = appsByKey,
                                                        onDropOnGrid = onDropOnGrid,
                                                        onDropInDock = onDropInDock,
                                                        onRemoveHomeItem = onRemoveHomeItem,
                                                        onUninstallApp = onUninstallApp
                                                    )
                                                }
                                            },
                                            onDragCancel = { draggedItem = null }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                HomeItemView(
                                    item = item,
                                    appsByKey = appsByKey,
                                    state = state,
                                    iconLoader = iconLoader,
                                    widgetHost = widgetHost,
                                    cellWPx = cellWPx,
                                    cellHPx = cellHPx,
                                    onHomeSurface = true,
                                    onClick = {
                                        when (item) {
                                            is HomeItem.App -> {
                                                val app = appsByKey[item.componentKey]
                                                if (app != null) onLaunchApp(app, view, itemBounds)
                                            }
                                            is HomeItem.Folder -> onOpenFolder(item.id)
                                            is HomeItem.PinnedShortcut -> onLaunchShortcut(
                                                item.packageName, item.shortcutId, item.userSerial, view, itemBounds
                                            )
                                            is HomeItem.Widget -> Unit
                                        }
                                    },
                                    onLongClick = {
                                        HapticController.perform(view, LumenHaptic.PICKUP)
                                        when (item) {
                                            is HomeItem.App -> appsByKey[item.componentKey]?.let { onOpenShortcutPopup(it, item.id) }
                                            is HomeItem.Folder -> onToggleEditMode(true)
                                            is HomeItem.PinnedShortcut -> onToggleEditMode(true)
                                            is HomeItem.Widget -> onToggleEditMode(true)
                                        }
                                    },
                                    onResizeWidget = { sx, sy -> onResizeWidget(item.id, sx, sy) },
                                    onRemoveWidget = { onRemoveHomeItem(item.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Spring-morphing page indicator dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pagerState.pageCount) { idx ->
                    val active = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 18.dp else 6.dp,
                        animationSpec = LumenMotion.snappy(speed, reducedMotion),
                        label = "pageDotWidth_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(dotWidth, 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) colors.accent
                                else colors.homeTextColor.copy(alpha = 0.36f)
                            )
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                    )
                }
            }

            // Edit Mode floating bottom toolbar OR Persistent Frosted Dock
            if (state.isEditMode) {
                GlassCard(
                    shape = LumenShapes.Dock,
                    dense = true,
                    elevationLevel = LumenElevation.Dock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditToolAction("Widgets", onOpenWidgetPicker)
                        EditToolAction("Wallpaper", onOpenWallpaperPicker)
                        EditToolAction("Settings", onOpenSettings)
                        EditToolAction("Done", { onToggleEditMode(false) }, highlighted = true)
                    }
                }
            } else {
                val dockItems = remember(state.homeItems) {
                    state.homeItems.filter { it.inDock }.associateBy { it.dockIndex }
                }
                GlassCard(
                    shape = LumenShapes.Dock,
                    elevationLevel = LumenElevation.Dock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
                        .height(80.dp)
                        .onGloballyPositioned { dockBoundsPx = it.boundsInWindow() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (slot in 0 until state.preferences.dockCount) {
                            val item = dockItems[slot]
                            if (item != null) {
                                var slotBounds by remember { mutableStateOf<Rect?>(null) }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .onGloballyPositioned { coords ->
                                            val b = coords.boundsInWindow()
                                            slotBounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                        }
                                        .pointerInput(item.id) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { localOffset ->
                                                    HapticController.perform(view, LumenHaptic.PICKUP)
                                                    draggedItem = item
                                                    slotBounds?.let { b ->
                                                        dragPointerWindow = Offset(b.left + localOffset.x, b.top + localOffset.y)
                                                    }
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragPointerWindow += dragAmount
                                                },
                                                onDragEnd = {
                                                    val active = draggedItem
                                                    draggedItem = null
                                                    if (active != null) {
                                                        handleDrop(
                                                            item = active,
                                                            pointer = dragPointerWindow,
                                                            currentHomePage = (pagerState.currentPage - 1).coerceAtLeast(0),
                                                            cols = state.preferences.gridColumns,
                                                            rows = state.preferences.gridRows,
                                                            dockCount = state.preferences.dockCount,
                                                            gridBounds = gridBoundsPx,
                                                            dockBounds = dockBoundsPx,
                                                            removeBounds = removeZoneBounds,
                                                            uninstallBounds = uninstallZoneBounds,
                                                            appsByKey = appsByKey,
                                                            onDropOnGrid = onDropOnGrid,
                                                            onDropInDock = onDropInDock,
                                                            onRemoveHomeItem = onRemoveHomeItem,
                                                            onUninstallApp = onUninstallApp
                                                        )
                                                    }
                                                },
                                                onDragCancel = { draggedItem = null }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    HomeItemView(
                                        item = item,
                                        appsByKey = appsByKey,
                                        state = state,
                                        iconLoader = iconLoader,
                                        widgetHost = widgetHost,
                                        cellWPx = 120f,
                                        cellHPx = 120f,
                                        onHomeSurface = false,
                                        forceHideLabel = true,
                                        onClick = {
                                            when (item) {
                                                is HomeItem.App -> appsByKey[item.componentKey]?.let { onLaunchApp(it, view, slotBounds) }
                                                is HomeItem.Folder -> onOpenFolder(item.id)
                                                is HomeItem.PinnedShortcut -> onLaunchShortcut(item.packageName, item.shortcutId, item.userSerial, view, slotBounds)
                                                is HomeItem.Widget -> Unit
                                            }
                                        },
                                        onLongClick = {
                                            HapticController.perform(view, LumenHaptic.PICKUP)
                                            if (item is HomeItem.App) {
                                                appsByKey[item.componentKey]?.let { onOpenShortcutPopup(it, item.id) }
                                            }
                                        },
                                        onResizeWidget = { _, _ -> },
                                        onRemoveWidget = {}
                                    )
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }

                        // Drawer trigger button in dock styled as a luminous ring
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(colors.onSurface.copy(alpha = 0.06f))
                                .border(0.75.dp, colors.hairlineStroke, CircleShape)
                                .clickable {
                                    HapticController.perform(view, LumenHaptic.TAP)
                                    onOpenDrawer()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            LumenVectors.DrawerRing(
                                tint = colors.onSurface,
                                accentTint = colors.accent,
                                size = 22.dp
                            )
                        }
                    }
                }
            }
        }

        // Lifted floating drag overlay
        val activeDrag = draggedItem
        if (activeDrag != null) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragPointerWindow.x - 100f).roundToInt(),
                            (dragPointerWindow.y - 130f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                    }
            ) {
                HomeItemView(
                    item = activeDrag,
                    appsByKey = appsByKey,
                    state = state,
                    iconLoader = iconLoader,
                    widgetHost = widgetHost,
                    cellWPx = 120f,
                    cellHPx = 120f,
                    onHomeSurface = true,
                    forceHideLabel = true,
                    onClick = {},
                    onLongClick = {},
                    onResizeWidget = { _, _ -> },
                    onRemoveWidget = {}
                )
            }
        }
    }
}

@Composable
private fun HomeItemView(
    item: HomeItem,
    appsByKey: Map<String, AppEntry>,
    state: LauncherUiState,
    iconLoader: IconLoaderPipeline,
    widgetHost: LumenAppWidgetHost,
    cellWPx: Float,
    cellHPx: Float,
    onHomeSurface: Boolean,
    forceHideLabel: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onResizeWidget: (Int, Int) -> Unit,
    onRemoveWidget: () -> Unit
) {
    when (item) {
        is HomeItem.App -> {
            val app = appsByKey[item.componentKey]
            IconTile(
                label = app?.displayLabel ?: item.fallbackLabel,
                componentName = ComponentName(item.packageName, item.className),
                userSerial = item.userSerial,
                iconLoader = iconLoader,
                iconShape = state.preferences.iconShape,
                iconScale = state.preferences.iconScale,
                iconPackPackage = state.preferences.iconPackPackage,
                customIconUri = app?.customIconUri,
                isSuspended = app?.isSuspended ?: false,
                isWorkProfile = app?.isWorkProfile ?: false,
                showLabel = !forceHideLabel && state.preferences.showHomeLabels,
                notificationCount = app?.notificationCount ?: 0,
                showBadges = state.preferences.showNotificationBadges,
                showBadgeCount = state.preferences.showBadgeCounts,
                isPlaceholder = app == null,
                isEditMode = state.isEditMode,
                isDragged = false,
                onHomeSurface = onHomeSurface,
                themedMonochrome = state.preferences.themedMonochromeIcons,
                modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
            )
        }
        is HomeItem.Folder -> {
            FolderPreviewTile(
                title = item.title,
                children = item.children,
                iconLoader = iconLoader,
                iconShape = state.preferences.iconShape,
                iconScale = state.preferences.iconScale,
                iconPackPackage = state.preferences.iconPackPackage,
                showLabel = !forceHideLabel && state.preferences.showHomeLabels,
                isEditMode = state.isEditMode,
                onHomeSurface = onHomeSurface,
                themedMonochrome = state.preferences.themedMonochromeIcons,
                modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
            )
        }
        is HomeItem.PinnedShortcut -> {
            IconTile(
                label = item.label,
                componentName = ComponentName(item.packageName, item.packageName),
                userSerial = item.userSerial,
                iconLoader = iconLoader,
                iconShape = state.preferences.iconShape,
                iconScale = state.preferences.iconScale,
                iconPackPackage = state.preferences.iconPackPackage,
                customIconUri = null,
                isSuspended = false,
                isWorkProfile = false,
                showLabel = !forceHideLabel && state.preferences.showHomeLabels,
                notificationCount = 0,
                showBadges = false,
                showBadgeCount = false,
                isPlaceholder = false,
                isEditMode = state.isEditMode,
                isDragged = false,
                onHomeSurface = onHomeSurface,
                themedMonochrome = state.preferences.themedMonochromeIcons,
                modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
            )
        }
        is HomeItem.Widget -> {
            WidgetContainerView(
                widget = item,
                widgetHost = widgetHost,
                cellWidthPx = cellWPx,
                cellHeightPx = cellHPx,
                isEditMode = state.isEditMode,
                onResizeSpan = onResizeWidget,
                onRemoveWidget = onRemoveWidget,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            )
        }
    }
}

@Composable
private fun DropTargetPill(
    label: String,
    isActive: Boolean,
    isDanger: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LumenTheme.colors
    val bg = when {
        isActive && isDanger -> colors.danger
        isActive -> colors.accent
        else -> colors.glassSurfaceDense
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, colors.hairlineStroke, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isActive) Color.White else colors.onSurface,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EditToolAction(
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    val colors = LumenTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) colors.accent else colors.onSurface.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = if (highlighted) colors.onAccent else colors.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun handleDrop(
    item: HomeItem,
    pointer: Offset,
    currentHomePage: Int,
    cols: Int,
    rows: Int,
    dockCount: Int,
    gridBounds: androidx.compose.ui.geometry.Rect,
    dockBounds: androidx.compose.ui.geometry.Rect,
    removeBounds: androidx.compose.ui.geometry.Rect,
    uninstallBounds: androidx.compose.ui.geometry.Rect,
    appsByKey: Map<String, AppEntry>,
    onDropOnGrid: (String, Int, Int, Int) -> Unit,
    onDropInDock: (String, Int) -> Unit,
    onRemoveHomeItem: (String) -> Unit,
    onUninstallApp: (AppEntry) -> Unit
) {
    if (removeBounds.contains(pointer)) {
        onRemoveHomeItem(item.id)
        return
    }
    if (item is HomeItem.App && uninstallBounds.contains(pointer)) {
        appsByKey[item.componentKey]?.let(onUninstallApp)
        return
    }
    if (dockBounds.contains(pointer) && item !is HomeItem.Widget) {
        val relX = ((pointer.x - dockBounds.left) / dockBounds.width.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
        val slot = (relX * dockCount).toInt().coerceIn(0, dockCount - 1)
        onDropInDock(item.id, slot)
        return
    }
    if (gridBounds.contains(pointer) && currentHomePage >= 0) {
        val relX = ((pointer.x - gridBounds.left) / gridBounds.width.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
        val relY = ((pointer.y - gridBounds.top) / gridBounds.height.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
        val cellX = (relX * cols).toInt().coerceIn(0, cols - 1)
        val cellY = (relY * rows).toInt().coerceIn(0, rows - 1)
        onDropOnGrid(item.id, currentHomePage, cellX, cellY)
    }
}
