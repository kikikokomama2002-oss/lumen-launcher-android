package com.lumen.launcher.ui.drawer

import android.content.ComponentName
import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.domain.model.AppCategory
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.AppShortcutItem
import com.lumen.launcher.domain.model.DrawerLayoutMode
import com.lumen.launcher.domain.model.DrawerSortMode
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.usecase.GroupedSearchResults
import com.lumen.launcher.domain.usecase.SettingSearchResult
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.ui.components.AppIconImage
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.IconTile
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenSansFamily
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.LumenHaptic
import kotlinx.coroutines.launch

private val ALPHABET = listOf("#") + ('A'..'Z').map { it.toString() }
private val DRAWER_CHIPS = listOf(
    AppCategory.ALL,
    AppCategory.COMMUNICATION,
    AppCategory.MEDIA,
    AppCategory.PRODUCTIVITY,
    AppCategory.UTILITIES
)

@Composable
fun AppDrawerSheet(
    openFraction: Float,
    apps: List<AppEntry>,
    searchQuery: String,
    selectedCategory: AppCategory,
    searchResults: GroupedSearchResults,
    preferences: LauncherPreferences,
    iconLoader: IconLoaderPipeline,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (AppCategory) -> Unit,
    onToggleSortMode: () -> Unit,
    onLaunchApp: (AppEntry, View?, Rect?) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onAddAppToHome: (AppEntry) -> Unit,
    onLaunchShortcut: (AppShortcutItem, View?, Rect?) -> Unit,
    onOpenSettingResult: (SettingSearchResult) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (openFraction <= 0.01f) return

    val colors = LumenTheme.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val gridState = rememberLazyGridState()
    var activeLetter by remember { mutableStateOf<String?>(null) }
    var scrubberBounds by remember { mutableStateOf<Rect?>(null) }
    var swipeDownOffset by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(openFraction, scrubberBounds) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rect = scrubberBounds
            view.systemGestureExclusionRects = if (openFraction > 0.85f && rect != null) {
                listOf(rect)
            } else emptyList()
        }
    }

    val visibleApps = remember(searchQuery, selectedCategory, searchResults, preferences.drawerSortMode) {
        val base = if (searchQuery.isNotBlank() || selectedCategory == AppCategory.ALL) {
            searchResults.apps
        } else {
            searchResults.apps.filter { it.category == selectedCategory }
        }
        if (searchQuery.isNotBlank()) {
            base
        } else {
            when (preferences.drawerSortMode) {
                DrawerSortMode.ALPHABETICAL -> base.sortedBy { it.displayLabel.lowercase() }
                DrawerSortMode.MOST_USED -> base.sortedWith(
                    compareByDescending<AppEntry> { it.lastUsedEpochMs }
                        .thenBy { it.displayLabel.lowercase() }
                )
            }
        }
    }

    val isPagedMode = preferences.drawerLayoutMode == DrawerLayoutMode.HORIZONTAL_PAGES && searchQuery.isBlank()
    val showScrubber = !isPagedMode &&
        searchQuery.isBlank() &&
        preferences.drawerSortMode == DrawerSortMode.ALPHABETICAL &&
        visibleApps.isNotEmpty()

    val recentApps = remember(apps) {
        apps.filter { !it.isHidden }.sortedByDescending { it.lastUsedEpochMs }.take(5)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (openFraction * 1.15f).coerceIn(0f, 1f)
                translationY = ((1f - openFraction) * size.height * 0.14f) + swipeDownOffset
            }
            .background(
                if (colors.isAmoled) Color.Black.copy(alpha = 0.96f * openFraction)
                else colors.surfaceElevated.copy(alpha = 0.92f * openFraction)
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Slim drag handle at top of sheet (swipe-down to close)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { swipeDownOffset = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                swipeDownOffset = (swipeDownOffset + dragAmount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (swipeDownOffset > 90f) {
                                    swipeDownOffset = 0f
                                    onClose()
                                } else {
                                    swipeDownOffset = 0f
                                }
                            },
                            onDragCancel = { swipeDownOffset = 0f }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colors.onSurfaceMuted.copy(alpha = 0.36f))
                )
            }

            // One UI Finder search pill
            GlassCard(
                shape = LumenShapes.Dock,
                dense = true,
                elevationLevel = LumenElevation.Dock,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(50.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LumenVectors.Search(tint = colors.onSurfaceMuted, size = 18.dp)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Finder · Search apps, shortcuts, settings",
                                color = colors.onSurfaceMuted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            cursorBrush = SolidColor(colors.accent),
                            textStyle = TextStyle(
                                color = colors.onSurface,
                                fontFamily = LumenSansFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            color = colors.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(LumenShapes.Chip)
                                .clickable { onSearchQueryChange("") }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(LumenShapes.Chip)
                                .background(colors.onSurface.copy(alpha = 0.06f))
                                .clickable {
                                    HapticController.perform(view, LumenHaptic.TAP)
                                    onToggleSortMode()
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = preferences.drawerSortMode.label,
                                color = colors.onSurface,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Evenly sized category chips
            if (searchQuery.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DRAWER_CHIPS.forEach { cat ->
                        val selected = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(LumenShapes.Chip)
                                .background(if (selected) colors.accent else colors.glassSurface)
                                .clickable {
                                    HapticController.perform(view, LumenHaptic.TAP)
                                    onSelectCategory(cat)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.label,
                                color = if (selected) colors.onAccent else colors.onSurface,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (isPagedMode) {
                val cols = preferences.drawerGridColumns.coerceIn(4, 5)
                val rows = preferences.drawerGridRows.coerceIn(5, 6)
                val pageCapacity = cols * rows
                val pages = remember(visibleApps, pageCapacity) {
                    visibleApps.chunked(pageCapacity).ifEmpty { listOf(emptyList()) }
                }
                val pagerState = rememberPagerState(pageCount = { pages.size })

                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { pageIdx ->
                        val pageApps = pages[pageIdx]
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (r in 0 until rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    for (c in 0 until cols) {
                                        val app = pageApps.getOrNull(r * cols + c)
                                        if (app != null) {
                                            var bounds by remember { mutableStateOf<Rect?>(null) }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .onGloballyPositioned { coords ->
                                                        val b = coords.boundsInWindow()
                                                        bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                                    }
                                                    .combinedClickable(
                                                        onClick = { onLaunchApp(app, view, bounds) },
                                                        onLongClick = {
                                                            HapticController.perform(view, LumenHaptic.PICKUP)
                                                            onLongPressApp(app)
                                                        },
                                                        onDoubleClick = { onAddAppToHome(app) }
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                IconTile(
                                                    label = app.displayLabel,
                                                    componentName = ComponentName(app.packageName, app.className),
                                                    userSerial = app.userSerial,
                                                    iconLoader = iconLoader,
                                                    iconShape = preferences.iconShape,
                                                    iconScale = preferences.iconScale,
                                                    iconPackPackage = preferences.iconPackPackage,
                                                    customIconUri = app.customIconUri,
                                                    isSuspended = app.isSuspended,
                                                    isWorkProfile = app.isWorkProfile,
                                                    showLabel = preferences.showDrawerLabels,
                                                    notificationCount = app.notificationCount,
                                                    showBadges = preferences.showNotificationBadges,
                                                    showBadgeCount = preferences.showBadgeCounts,
                                                    isPlaceholder = false,
                                                    isEditMode = false,
                                                    isDragged = false,
                                                    onHomeSurface = false,
                                                    themedMonochrome = preferences.themedMonochromeIcons,
                                                    showIconFrames = preferences.showIconFrames
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(pages.size) { idx ->
                            val active = idx == pagerState.currentPage
                            val dotW by animateDpAsState(
                                targetValue = if (active) 18.dp else 6.dp,
                                animationSpec = LumenMotion.snappy(speed, reducedMotion),
                                label = "drawerDot_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(dotW, 6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) colors.accent else colors.onSurfaceMuted.copy(alpha = 0.3f))
                            )
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(preferences.drawerGridColumns.coerceIn(4, 5)),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (showScrubber) 34.dp else 16.dp,
                            top = 8.dp,
                            bottom = 36.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (searchQuery.isBlank() && recentApps.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                                    Text(
                                        text = "Recent apps",
                                        color = colors.onSurfaceMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    )
                                    GlassCard(
                                        shape = LumenShapes.Card,
                                        elevationLevel = LumenElevation.Card,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp, horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            recentApps.forEach { app ->
                                                var bounds by remember { mutableStateOf<Rect?>(null) }
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .onGloballyPositioned { coords ->
                                                            val b = coords.boundsInWindow()
                                                            bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                                        }
                                                        .combinedClickable(
                                                            onClick = { onLaunchApp(app, view, bounds) },
                                                            onLongClick = {
                                                                HapticController.perform(view, LumenHaptic.PICKUP)
                                                                onLongPressApp(app)
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    IconTile(
                                                        label = app.displayLabel,
                                                        componentName = ComponentName(app.packageName, app.className),
                                                        userSerial = app.userSerial,
                                                        iconLoader = iconLoader,
                                                        iconShape = preferences.iconShape,
                                                        iconScale = preferences.iconScale * 0.88f,
                                                        iconPackPackage = preferences.iconPackPackage,
                                                        customIconUri = app.customIconUri,
                                                        isSuspended = app.isSuspended,
                                                        isWorkProfile = app.isWorkProfile,
                                                        showLabel = preferences.showDrawerLabels,
                                                        notificationCount = app.notificationCount,
                                                        showBadges = preferences.showNotificationBadges,
                                                        showBadgeCount = preferences.showBadgeCounts,
                                                        isPlaceholder = false,
                                                        isEditMode = false,
                                                        isDragged = false,
                                                        onHomeSurface = false,
                                                        themedMonochrome = preferences.themedMonochromeIcons,
                                                        showIconFrames = preferences.showIconFrames
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (searchQuery.isNotBlank() && searchResults.shortcuts.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Shortcuts",
                                        color = colors.onSurfaceMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    searchResults.shortcuts.forEach { (owner, sc) ->
                                        GlassCard(
                                            shape = LumenShapes.Control,
                                            elevationLevel = LumenElevation.Card,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onLaunchShortcut(sc, view, null) }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                AppIconImage(
                                                    componentName = ComponentName(owner.packageName, owner.className),
                                                    userSerial = owner.userSerial,
                                                    iconLoader = iconLoader,
                                                    iconShape = preferences.iconShape,
                                                    iconPackPackage = preferences.iconPackPackage,
                                                    customIconUri = owner.customIconUri,
                                                    isSuspended = owner.isSuspended,
                                                    isWorkProfile = owner.isWorkProfile,
                                                    themedMonochrome = preferences.themedMonochromeIcons,
                                                    showIconFrames = preferences.showIconFrames,
                                                    size = 32.dp,
                                                    contentDescription = owner.displayLabel
                                                )
                                                Column {
                                                    Text(sc.shortLabel, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                    Text(owner.displayLabel, color = colors.onSurfaceMuted, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (searchQuery.isNotBlank() && searchResults.settings.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Home screen settings",
                                        color = colors.onSurfaceMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    searchResults.settings.forEach { setting ->
                                        GlassCard(
                                            shape = LumenShapes.Control,
                                            elevationLevel = LumenElevation.Card,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenSettingResult(setting) }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(setting.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                                    Text(setting.subtitle, color = colors.onSurfaceMuted, fontSize = 12.sp)
                                                }
                                                LumenVectors.ChevronRight(colors.onSurfaceMuted, 16.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (visibleApps.isEmpty() && searchResults.shortcuts.isEmpty() && searchResults.settings.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                GlassCard(
                                    shape = LumenShapes.Card,
                                    elevationLevel = LumenElevation.Card,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("No matching apps or shortcuts", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Try another name or Pinyin initials", color = colors.onSurfaceMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        itemsIndexed(visibleApps, key = { _, it -> it.componentKey }) { idx, app ->
                            var bounds by remember { mutableStateOf<Rect?>(null) }
                            val staggerOffset = ((1f - openFraction) * (idx % 10) * 6f)
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationY = staggerOffset
                                    }
                                    .onGloballyPositioned { coords ->
                                        val b = coords.boundsInWindow()
                                        bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                    }
                                    .combinedClickable(
                                        onClick = { onLaunchApp(app, view, bounds) },
                                        onLongClick = {
                                            HapticController.perform(view, LumenHaptic.PICKUP)
                                            onLongPressApp(app)
                                        },
                                        onDoubleClick = { onAddAppToHome(app) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                IconTile(
                                    label = app.displayLabel,
                                    componentName = ComponentName(app.packageName, app.className),
                                    userSerial = app.userSerial,
                                    iconLoader = iconLoader,
                                    iconShape = preferences.iconShape,
                                    iconScale = preferences.iconScale,
                                    iconPackPackage = preferences.iconPackPackage,
                                    customIconUri = app.customIconUri,
                                    isSuspended = app.isSuspended,
                                    isWorkProfile = app.isWorkProfile,
                                    showLabel = preferences.showDrawerLabels,
                                    notificationCount = app.notificationCount,
                                    showBadges = preferences.showNotificationBadges,
                                    showBadgeCount = preferences.showBadgeCounts,
                                    isPlaceholder = false,
                                    isEditMode = false,
                                    isDragged = false,
                                    onHomeSurface = false,
                                    themedMonochrome = preferences.themedMonochromeIcons,
                                    showIconFrames = preferences.showIconFrames
                                )
                            }
                        }
                    }

                    if (showScrubber) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 4.dp, top = 8.dp, bottom = 24.dp)
                                .width(24.dp)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    val b = coords.boundsInWindow()
                                    scrubberBounds = Rect(b.left.toInt() - 12, b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                }
                                .pointerInput(visibleApps) {
                                    detectVerticalDragGestures(
                                        onDragStart = { offset ->
                                            val idx = ((offset.y / size.height) * ALPHABET.size).toInt().coerceIn(0, ALPHABET.lastIndex)
                                            val letter = ALPHABET[idx]
                                            if (letter != activeLetter) {
                                                activeLetter = letter
                                                HapticController.perform(view, LumenHaptic.TICK)
                                                val target = findAppIndexForLetter(visibleApps, letter)
                                                if (target >= 0) scope.launch { gridState.scrollToItem(target) }
                                            }
                                        },
                                        onVerticalDrag = { change, _ ->
                                            change.consume()
                                            val idx = ((change.position.y / size.height) * ALPHABET.size).toInt().coerceIn(0, ALPHABET.lastIndex)
                                            val letter = ALPHABET[idx]
                                            if (letter != activeLetter) {
                                                activeLetter = letter
                                                HapticController.perform(view, LumenHaptic.TICK)
                                                val target = findAppIndexForLetter(visibleApps, letter)
                                                if (target >= 0) scope.launch { gridState.scrollToItem(target) }
                                            }
                                        },
                                        onDragEnd = { activeLetter = null },
                                        onDragCancel = { activeLetter = null }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceEvenly,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ALPHABET.forEach { letter ->
                                    val isActive = activeLetter == letter
                                    val letterScale by animateFloatAsState(
                                        targetValue = if (isActive) 1.38f else 1f,
                                        animationSpec = LumenMotion.snappy(speed, reducedMotion),
                                        label = "scrubberLetterScale"
                                    )
                                    Text(
                                        text = letter,
                                        color = if (isActive) colors.accent else colors.onSurfaceMuted.copy(alpha = 0.72f),
                                        fontSize = 9.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = letterScale
                                                scaleY = letterScale
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                activeLetter = letter
                                                HapticController.perform(view, LumenHaptic.TICK)
                                                val target = findAppIndexForLetter(visibleApps, letter)
                                                if (target >= 0) scope.launch { gridState.scrollToItem(target) }
                                            }
                                    )
                                }
                            }
                        }

                        this@Column.AnimatedVisibility(
                            visible = activeLetter != null,
                            enter = scaleIn(LumenMotion.snappy(speed, reducedMotion), initialScale = 0.7f) +
                                fadeIn(LumenMotion.snappy(speed, reducedMotion)),
                            exit = scaleOut(LumenMotion.snappy(speed, reducedMotion), targetScale = 0.75f) +
                                fadeOut(LumenMotion.snappy(speed, reducedMotion)),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 42.dp)
                        ) {
                            GlassCard(
                                shape = CircleShape,
                                dense = true,
                                elevationLevel = LumenElevation.Dialog,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = activeLetter.orEmpty(),
                                        color = colors.accent,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun findAppIndexForLetter(apps: List<AppEntry>, letter: String): Int {
    if (letter == "#") return 0
    val targetChar = letter.first()
    return apps.indexOfFirst {
        val ch = it.displayLabel.trim().firstOrNull()?.uppercaseChar() ?: '#'
        ch >= targetChar
    }
}
