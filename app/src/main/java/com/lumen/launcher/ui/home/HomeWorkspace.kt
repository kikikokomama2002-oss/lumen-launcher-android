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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.GestureAction
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.model.SmartFeedCardType
import com.lumen.launcher.domain.model.TopSearchBarMode
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.ui.LauncherUiState
import com.lumen.launcher.ui.components.FolderPreviewTile
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.IconTile
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.smartfeed.SmartFeedPage
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalBlurWallpaper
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
    onAddHomePage: () -> Int,
    onReorderHomePage: (Int, Int) -> Unit,
    onDeleteHomePage: (Int) -> Unit,
    onToggleSelectItem: (String) -> Unit,
    onClearSelection: () -> Unit,
    onGroupSelectedIntoFolder: () -> Unit,
    onRemoveSelectedItems: () -> Unit,
    onLaunchGoogleSearch: () -> Unit,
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
    val blurBitmap = LocalBlurWallpaper.current
    val blurImage = remember(blurBitmap) { blurBitmap?.asImageBitmap() }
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

    val editDimAlpha by animateFloatAsState(
        targetValue = if (state.isEditMode) 0.24f else 0f,
        animationSpec = LumenMotion.fluid(speed, reducedMotion),
        label = "editWallpaperDim"
    )

    // Edge-drag auto page switch (and create new page on last page) on Android 10+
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
        } else if (dragPointerWindow.x > screenWidth - edgePx && pagerState.currentPage >= 1) {
            delay(550)
            if (draggedItem?.id == item.id) {
                HapticController.perform(view, LumenHaptic.TICK)
                if (pagerState.currentPage < pagerState.pageCount - 1) {
                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                } else {
                    val newHomeIdx = onAddHomePage()
                    pagerState.animateScrollToPage(newHomeIdx + 1)
                }
            }
        }
    }

    val activeHoverGridCell = remember(
        draggedItem,
        dragPointerWindow,
        gridBoundsPx,
        pagerState.currentPage,
        state.preferences.gridColumns,
        state.preferences.gridRows
    ) {
        val active = draggedItem
        val currentHome = pagerState.currentPage - 1
        if (active == null || currentHome < 0 ||
            removeZoneBounds.contains(dragPointerWindow) ||
            uninstallZoneBounds.contains(dragPointerWindow) ||
            dockBoundsPx.contains(dragPointerWindow) ||
            !gridBoundsPx.contains(dragPointerWindow)
        ) {
            null
        } else {
            val relX = ((dragPointerWindow.x - gridBoundsPx.left) / gridBoundsPx.width.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
            val relY = ((dragPointerWindow.y - gridBoundsPx.top) / gridBoundsPx.height.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
            val cx = (relX * state.preferences.gridColumns).toInt().coerceIn(0, state.preferences.gridColumns - 1)
            val cy = (relY * state.preferences.gridRows).toInt().coerceIn(0, state.preferences.gridRows - 1)
            cx to cy
        }
    }

    val activeHoverDockSlot = remember(
        draggedItem,
        dragPointerWindow,
        dockBoundsPx,
        state.preferences.dockCount
    ) {
        val active = draggedItem
        if (active == null || active is HomeItem.Widget || !dockBoundsPx.contains(dragPointerWindow)) {
            null
        } else {
            val relX = ((dragPointerWindow.x - dockBoundsPx.left) / dockBoundsPx.width.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
            (relX * state.preferences.dockCount).toInt().coerceIn(0, state.preferences.dockCount - 1)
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
            .background(Color.Black.copy(alpha = editDimAlpha))
            .pointerInput(state.preferences.pinchGesture) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom < 0.86f) {
                        onExecuteGesture(state.preferences.pinchGesture)
                    }
                }
            }
            .pointerInput(state.preferences.twoFingerSwipeUpGesture) {
                if (state.preferences.twoFingerSwipeUpGesture != GestureAction.NONE) {
                    val thresholdPx = with(density) { 72.dp.toPx() }
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var trackingTwo = false
                        var startAvgY = 0f
                        var startSpread = 0f
                        var triggered = false
                        while (!triggered) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size == 2) {
                                val avgY = (pressed[0].position.y + pressed[1].position.y) * 0.5f
                                val spread = (pressed[0].position - pressed[1].position).getDistance()
                                if (!trackingTwo) {
                                    trackingTwo = true
                                    startAvgY = avgY
                                    startSpread = spread
                                } else {
                                    val dy = avgY - startAvgY
                                    val spreadDelta = abs(spread - startSpread)
                                    if (dy < -thresholdPx && spreadDelta < thresholdPx * 0.65f) {
                                        triggered = true
                                        pressed.forEach { it.consume() }
                                        onExecuteGesture(state.preferences.twoFingerSwipeUpGesture)
                                    }
                                }
                            } else {
                                trackingTwo = false
                            }
                        }
                    }
                }
            }
            .pointerInput(state.preferences.doubleTapGesture) {
                detectTapGestures(
                    onDoubleTap = { onExecuteGesture(state.preferences.doubleTapGesture) },
                    onLongPress = {
                        HapticController.perform(view, LumenHaptic.PICKUP)
                        onToggleEditMode(!state.isEditMode)
                    }
                )
            }
            .pointerInput(
                state.preferences.swipeUpGesture,
                state.preferences.swipeDownForNotifications,
                state.preferences.swipeDownGesture
            ) {
                var totalDy = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDy = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (draggedItem == null) {
                            totalDy += dragAmount
                            if (totalDy < -12f) {
                                change.consume()
                                if (state.preferences.swipeUpGesture == GestureAction.OPEN_DRAWER) {
                                    onDrawerDragDelta(-dragAmount)
                                }
                            }
                        }
                    },
                    onDragEnd = {
                        if (totalDy < -70f) {
                            if (state.preferences.swipeUpGesture == GestureAction.OPEN_DRAWER) {
                                onDrawerDragEnd(-totalDy)
                            } else {
                                onExecuteGesture(state.preferences.swipeUpGesture)
                            }
                        } else if (totalDy > 90f) {
                            if (state.preferences.swipeDownForNotifications) {
                                onExecuteGesture(GestureAction.OPEN_NOTIFICATIONS)
                            } else {
                                onOpenDrawer()
                            }
                        } else if (state.preferences.swipeUpGesture == GestureAction.OPEN_DRAWER) {
                            onDrawerDragEnd(0f)
                        }
                    },
                    onDragCancel = {
                        if (state.preferences.swipeUpGesture == GestureAction.OPEN_DRAWER) {
                            onDrawerDragEnd(0f)
                        }
                    }
                )
            }
    ) {
        // Subtle directional top & bottom scrims over live wallpaper
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(Brush.verticalGradient(listOf(colors.topScrimColor, Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.bottomScrimColor)))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Multi-select contextual action bar
            AnimatedVisibility(
                visible = state.selectedItemIds.isNotEmpty(),
                enter = fadeIn(LumenMotion.snappy(speed, reducedMotion)),
                exit = fadeOut(LumenMotion.snappy(speed, reducedMotion))
            ) {
                GlassCard(
                    shape = LumenShapes.Dock,
                    dense = true,
                    elevationLevel = LumenElevation.Dock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${state.selectedItemIds.size} selected",
                            color = colors.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.selectedItemIds.size >= 2) {
                                EditToolAction("Create folder", onGroupSelectedIntoFolder, highlighted = true)
                            }
                            EditToolAction("Remove", onRemoveSelectedItems)
                            EditToolAction("Cancel", onClearSelection)
                        }
                    }
                }
            }

            // One UI Edit Mode Page Cards preview & reorder/delete/+ strip
            AnimatedVisibility(
                visible = state.isEditMode && draggedItem == null,
                enter = fadeIn(LumenMotion.snappy(speed, reducedMotion)),
                exit = fadeOut(LumenMotion.snappy(speed, reducedMotion))
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items((0 until state.pageCount).toList()) { pageIdx ->
                        val active = (pagerState.currentPage - 1) == pageIdx
                        val count = state.homeItems.count { !it.inDock && it.pageIndex == pageIdx }
                        Box(
                            modifier = Modifier
                                .width(104.dp)
                                .height(62.dp)
                                .clip(LumenShapes.Control)
                                .background(
                                    if (active) colors.glassSurfaceDense else colors.glassSurface
                                )
                                .border(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) colors.accent else Color.White.copy(alpha = 0.25f),
                                    shape = LumenShapes.Control
                                )
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(pageIdx + 1) }
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Page ${pageIdx + 1}",
                                        color = colors.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (state.pageCount > 1) {
                                        Text(
                                            text = "×",
                                            color = colors.danger,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable { onDeleteHomePage(pageIdx) }
                                                .padding(horizontal = 4.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$count items",
                                        color = colors.onSurfaceMuted,
                                        fontSize = 10.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (pageIdx > 0) {
                                            Text(
                                                text = "‹",
                                                color = colors.accent,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        onReorderHomePage(pageIdx, pageIdx - 1)
                                                        scope.launch { pagerState.animateScrollToPage(pageIdx) }
                                                    }
                                                    .padding(horizontal = 4.dp)
                                            )
                                        }
                                        if (pageIdx < state.pageCount - 1) {
                                            Text(
                                                text = "›",
                                                color = colors.accent,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        onReorderHomePage(pageIdx, pageIdx + 1)
                                                        scope.launch { pagerState.animateScrollToPage(pageIdx + 2) }
                                                    }
                                                    .padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 62.dp)
                                .clip(LumenShapes.Control)
                                .background(colors.glassSurface)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), LumenShapes.Control)
                                .clickable {
                                    val newIdx = onAddHomePage()
                                    scope.launch { pagerState.animateScrollToPage(newIdx + 1) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = colors.accent, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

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

            // Optional Top Google / Finder Search Bar on Home Page 1
            AnimatedVisibility(
                visible = !state.isEditMode &&
                    state.selectedItemIds.isEmpty() &&
                    draggedItem == null &&
                    pagerState.currentPage == 1 &&
                    state.preferences.topSearchBarMode != TopSearchBarMode.NONE
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.preferences.topSearchBarMode == TopSearchBarMode.GOOGLE ||
                        state.preferences.topSearchBarMode == TopSearchBarMode.BOTH
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .shadow(2.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.08f))
                                .clip(CircleShape)
                                .background(colors.glassSurface)
                                .clickable {
                                    HapticController.perform(view, LumenHaptic.TAP)
                                    onLaunchGoogleSearch()
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LumenVectors.Search(tint = colors.accent, size = 16.dp)
                                Text("Google", color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (state.preferences.topSearchBarMode == TopSearchBarMode.FINDER ||
                        state.preferences.topSearchBarMode == TopSearchBarMode.BOTH
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .shadow(2.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.08f))
                                .clip(CircleShape)
                                .background(colors.glassSurface)
                                .clickable {
                                    HapticController.perform(view, LumenHaptic.TAP)
                                    onExecuteGesture(GestureAction.OPEN_SEARCH)
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LumenVectors.Search(tint = colors.onSurfaceMuted, size = 16.dp)
                                Text("Finder", color = colors.onSurfaceMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // Main Pager: Page 0 = Now Brief Feed, Pages 1..N = Home Grid Pages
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
                            .then(
                                if (state.isEditMode) {
                                    Modifier
                                        .clip(LumenShapes.Card)
                                        .border(1.dp, Color.White.copy(alpha = 0.24f), LumenShapes.Card)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .padding(4.dp)
                                } else Modifier
                            )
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

                        // Drop target / Folder merge preview halo while dragging
                        val hoverCell = activeHoverGridCell
                        val activeDragged = draggedItem
                        if (hoverCell != null && activeDragged != null && pagerState.currentPage - 1 == homePageIndex) {
                            val (hx, hy) = hoverCell
                            val occupiedTarget = pageItems.find {
                                it.id != activeDragged.id &&
                                    hx >= it.cellX && hx < it.cellX + it.spanX &&
                                    hy >= it.cellY && hy < it.cellY + it.spanY
                            }
                            val isFolderMergePreview = activeDragged !is HomeItem.Widget &&
                                (occupiedTarget is HomeItem.App || occupiedTarget is HomeItem.Folder)

                            Box(
                                modifier = Modifier
                                    .offset(x = cellW * hx, y = cellH * hy)
                                    .size(
                                        width = cellW * (if (isFolderMergePreview) 1 else activeDragged.spanX.coerceAtMost(cols - hx)),
                                        height = cellH * (if (isFolderMergePreview) 1 else activeDragged.spanY.coerceAtMost(rows - hy))
                                    )
                                    .padding(4.dp)
                                    .clip(LumenShapes.Card)
                                    .background(
                                        if (isFolderMergePreview) colors.accent.copy(alpha = 0.22f)
                                        else colors.accent.copy(alpha = 0.12f)
                                    )
                                    .border(
                                        width = if (isFolderMergePreview) 2.dp else 1.25.dp,
                                        color = colors.accent.copy(alpha = if (isFolderMergePreview) 0.9f else 0.58f),
                                        shape = LumenShapes.Card
                                    ),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                if (isFolderMergePreview) {
                                    Text(
                                        text = if (occupiedTarget is HomeItem.Folder) "+ Folder" else "New Folder",
                                        color = colors.onAccent,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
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
                            val isSelected = item.id in state.selectedItemIds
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
                                    .pointerInput(item.id, cols, rows, cellWPx, cellHPx, state.preferences.lockHomeLayout) {
                                        if (!state.preferences.lockHomeLayout) {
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
                                        }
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
                                    isSelected = isSelected,
                                    onClick = {
                                        if (state.selectedItemIds.isNotEmpty()) {
                                            onToggleSelectItem(item.id)
                                            return@HomeItemView
                                        }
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
                                else colors.homeTextColor.copy(alpha = 0.34f)
                            )
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                    )
                }
            }

            // Edit Mode floating bottom toolbar OR One UI Frosted Translucent Rounded Dock Bar (no hard border)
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
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditToolAction("Wallpaper", onOpenWallpaperPicker)
                        EditToolAction("Widgets", onOpenWidgetPicker)
                        EditToolAction("Settings", onOpenSettings)
                        EditToolAction("Done", { onToggleEditMode(false) }, highlighted = true)
                    }
                }
            } else {
                val dockItems = remember(state.homeItems) {
                    state.homeItems.filter { it.inDock }.associateBy { it.dockIndex }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = LumenShapes.Dock,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.10f),
                            spotColor = Color.Black.copy(alpha = 0.08f)
                        )
                        .clip(LumenShapes.Dock)
                        .drawBehind {
                            if (blurImage != null && !colors.isAmoled) {
                                drawImage(
                                    image = blurImage,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(blurImage.width, blurImage.height),
                                    dstOffset = IntOffset.Zero,
                                    dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                                    alpha = 0.65f
                                )
                            }
                            drawRect(colors.glassSurface)
                        }
                        .onGloballyPositioned { dockBoundsPx = it.boundsInWindow() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (slot in 0 until state.preferences.dockCount) {
                            val item = dockItems[slot]
                            val isSlotHovered = activeHoverDockSlot == slot
                            if (item != null) {
                                var slotBounds by remember { mutableStateOf<Rect?>(null) }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (isSlotHovered) {
                                                Modifier
                                                    .clip(LumenShapes.Control)
                                                    .background(colors.accent.copy(alpha = 0.18f))
                                            } else Modifier
                                        )
                                        .onGloballyPositioned { coords ->
                                            val b = coords.boundsInWindow()
                                            slotBounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                        }
                                        .pointerInput(item.id, state.preferences.lockHomeLayout) {
                                            if (!state.preferences.lockHomeLayout) {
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
                                            }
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
                                        isSelected = item.id in state.selectedItemIds,
                                        onClick = {
                                            if (state.selectedItemIds.isNotEmpty()) {
                                                onToggleSelectItem(item.id)
                                                return@HomeItemView
                                            }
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
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .then(
                                            if (isSlotHovered) {
                                                Modifier
                                                    .padding(4.dp)
                                                    .clip(LumenShapes.Control)
                                                    .background(colors.accent.copy(alpha = 0.16f))
                                            } else Modifier
                                        )
                                )
                            }
                        }

                        if (state.preferences.showAppsButton) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.accentSoft)
                                    .clickable {
                                        HapticController.perform(view, LumenHaptic.TAP)
                                        onOpenDrawer()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                LumenVectors.GridApps(tint = colors.accent, size = 19.dp)
                            }
                        }
                    }
                }
            }
        }

        // Lifted floating drag overlay
        val activeDrag = draggedItem
        if (activeDrag != null) {
            val dragOffsetX = with(density) { 36.dp.toPx() }
            val dragOffsetY = with(density) { 44.dp.toPx() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (dragPointerWindow.x - dragOffsetX).roundToInt(),
                            (dragPointerWindow.y - dragOffsetY).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.10f
                        scaleY = 1.10f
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
    isSelected: Boolean = false,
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
                showIconFrames = state.preferences.showIconFrames,
                isSelected = isSelected,
                modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
            )
        }
        is HomeItem.Folder -> {
            FolderPreviewTile(
                title = item.title,
                children = item.children,
                folderTint = item.folderTint,
                iconLoader = iconLoader,
                iconShape = state.preferences.iconShape,
                iconScale = state.preferences.iconScale,
                iconPackPackage = state.preferences.iconPackPackage,
                showLabel = !forceHideLabel && state.preferences.showHomeLabels,
                isEditMode = state.isEditMode,
                onHomeSurface = onHomeSurface,
                themedMonochrome = state.preferences.themedMonochromeIcons,
                showIconFrames = state.preferences.showIconFrames,
                isSelected = isSelected,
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
                showIconFrames = state.preferences.showIconFrames,
                isSelected = isSelected,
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
