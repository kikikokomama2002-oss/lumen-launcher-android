package com.lumen.launcher.ui.smartfeed

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.data.repo.DeviceTelemetry
import com.lumen.launcher.domain.model.ActiveMediaState
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.CalendarPreviewEvent
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.model.SmartFeedCardState
import com.lumen.launcher.domain.model.SmartFeedCardType
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.system.LumenNotificationListenerService
import com.lumen.launcher.ui.components.AppIconImage
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMonoFamily
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.LumenHaptic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SmartFeedPage(
    cards: List<SmartFeedCardState>,
    calendarEvents: List<CalendarPreviewEvent>,
    hasCalendarPermission: Boolean,
    telemetry: DeviceTelemetry,
    activeMedia: ActiveMediaState?,
    recentApps: List<AppEntry>,
    preferences: LauncherPreferences,
    iconLoader: IconLoaderPipeline,
    onRequestCalendarPermission: () -> Unit,
    onToggleCollapse: (SmartFeedCardType) -> Unit,
    onMoveCard: (SmartFeedCardType, Int) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LumenTheme.colors
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val dateFormat = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    var isEditMode by remember { mutableStateOf(false) }
    var draggingCardType by remember { mutableStateOf<SmartFeedCardType?>(null) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    var activeToggle by remember { mutableStateOf("wifi") }

    val orderedCards = remember(cards) {
        cards.filter { it.isEnabled }.sortedBy { it.orderIndex }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = dateFormat.format(Date()),
                        color = colors.homeTextColor,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.7).sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isEditMode) "Drag cards to reorder" else "Now Brief · Daily overview",
                        color = colors.homeTextColor.copy(alpha = 0.74f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(LumenShapes.Chip)
                        .background(if (isEditMode) colors.accent else colors.glassSurface)
                        .border(0.75.dp, colors.hairlineStroke, LumenShapes.Chip)
                        .clickable {
                            HapticController.perform(view, LumenHaptic.TAP)
                            isEditMode = !isEditMode
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (isEditMode) "Done" else "Edit",
                        color = if (isEditMode) colors.onAccent else colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        itemsIndexed(orderedCards, key = { _, card -> card.type.name }) { _, card ->
            val isDragging = draggingCardType == card.type
            val cardScale by animateFloatAsState(
                targetValue = if (isDragging) 1.03f else 1f,
                animationSpec = LumenMotion.snappy(speed, reducedMotion),
                label = "feedCardScale"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItemPlacement(
                        animationSpec = LumenMotion.fluid(speed, reducedMotion)
                    )
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                        if (isDragging) translationY = dragAccumulatedY * 0.22f
                    }
                    .shadow(
                        elevation = if (isDragging) 12.dp else 4.dp,
                        shape = LumenShapes.Card,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.06f)
                    )
                    .clip(LumenShapes.Card)
                    .background(if (colors.isDark) colors.surfaceElevated else Color.White)
                    .pointerInput(card.type, orderedCards.size) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                HapticController.perform(view, LumenHaptic.PICKUP)
                                isEditMode = true
                                draggingCardType = card.type
                                dragAccumulatedY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumulatedY += dragAmount.y
                                if (dragAccumulatedY > 110f) {
                                    HapticController.perform(view, LumenHaptic.TICK)
                                    onMoveCard(card.type, 1)
                                    dragAccumulatedY = 0f
                                } else if (dragAccumulatedY < -110f) {
                                    HapticController.perform(view, LumenHaptic.TICK)
                                    onMoveCard(card.type, -1)
                                    dragAccumulatedY = 0f
                                }
                            },
                            onDragEnd = {
                                draggingCardType = null
                                dragAccumulatedY = 0f
                            },
                            onDragCancel = {
                                draggingCardType = null
                                dragAccumulatedY = 0f
                            }
                        )
                    }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = card.type.title,
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        // Collapse/expand control appears ONLY in edit mode (no visible up/down/minus clutter)
                        AnimatedVisibility(visible = isEditMode) {
                            Box(
                                modifier = Modifier
                                    .clip(LumenShapes.Chip)
                                    .background(colors.onSurface.copy(alpha = 0.08f))
                                    .clickable {
                                        HapticController.perform(view, LumenHaptic.TAP)
                                        onToggleCollapse(card.type)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (card.isCollapsed) "Expand" else "Collapse",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = !card.isCollapsed) {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            when (card.type) {
                                SmartFeedCardType.CALENDAR -> {
                                    if (!hasCalendarPermission) {
                                        Text(
                                            text = "Allow Calendar access to preview today's agenda directly here.",
                                            color = colors.onSurfaceMuted,
                                            fontSize = 13.sp
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        SpringButton(
                                            text = "Enable Calendar Preview",
                                            onClick = onRequestCalendarPermission,
                                            primary = false
                                        )
                                    } else if (calendarEvents.isEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(LumenShapes.Control)
                                                .background(colors.onSurface.copy(alpha = 0.04f))
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = "All clear · No remaining events today",
                                                color = colors.onSurfaceMuted,
                                                fontSize = 12.5.sp
                                            )
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            calendarEvents.forEachIndexed { idx, ev ->
                                                if (idx > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(0.75.dp)
                                                            .background(colors.hairlineStroke)
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                                        Text(
                                                            text = ev.title,
                                                            color = colors.onSurface,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (!ev.location.isNullOrBlank()) {
                                                            Text(
                                                                text = ev.location,
                                                                color = colors.onSurfaceMuted,
                                                                fontSize = 12.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = timeFormat.format(Date(ev.startEpochMs)),
                                                        color = colors.accent,
                                                        fontFamily = LumenMonoFamily,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SmartFeedCardType.MEDIA -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Prominent album artwork tile
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(LumenShapes.Control)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            colors.accent.copy(alpha = 0.85f),
                                                            colors.accentSoft
                                                        )
                                                    )
                                                )
                                                .border(0.75.dp, colors.hairlineStroke, LumenShapes.Control),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val artBitmap = activeMedia?.albumArt
                                            if (artBitmap != null && !artBitmap.isRecycled) {
                                                Image(
                                                    bitmap = artBitmap.asImageBitmap(),
                                                    contentDescription = activeMedia.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                LumenVectors.PlayPause(
                                                    isPlaying = activeMedia?.isPlaying == true,
                                                    tint = colors.onAccent,
                                                    size = 20.dp
                                                )
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = activeMedia?.title ?: "No active media",
                                                color = colors.onSurface,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = activeMedia?.artist?.ifBlank { activeMedia.packageName }
                                                    ?: "Play music or podcasts to control here",
                                                color = colors.onSurfaceMuted,
                                                fontSize = 12.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            MediaControlBtn("‹‹") { LumenNotificationListenerService.controlPrev() }
                                            Box(
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accent)
                                                    .clickable {
                                                        HapticController.perform(view, LumenHaptic.TAP)
                                                        LumenNotificationListenerService.controlPlayPause()
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                LumenVectors.PlayPause(activeMedia?.isPlaying == true, colors.onAccent, 18.dp)
                                            }
                                            MediaControlBtn("››") { LumenNotificationListenerService.controlNext() }
                                        }
                                    }
                                }

                                SmartFeedCardType.BATTERY_TOGGLES -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${telemetry.batteryPercent}%",
                                                color = colors.accent,
                                                fontFamily = LumenMonoFamily,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = if (telemetry.isCharging) "Charging" else "Battery level",
                                                color = colors.onSurfaceMuted,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            QuickPanelChip(
                                                label = "Wi-Fi",
                                                active = activeToggle == "wifi",
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                activeToggle = "wifi"
                                                runCatching { context.startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                            }
                                            QuickPanelChip(
                                                label = "Audio",
                                                active = activeToggle == "audio",
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                activeToggle = "audio"
                                                runCatching { context.startActivity(Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                            }
                                            QuickPanelChip(
                                                label = "Bluetooth",
                                                active = activeToggle == "bt",
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                activeToggle = "bt"
                                                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                            }
                                        }
                                    }
                                }

                                SmartFeedCardType.RECENT_APPS -> {
                                    if (recentApps.isEmpty()) {
                                        Text(
                                            text = "Launch apps from Home or Drawer to populate recents.",
                                            color = colors.onSurfaceMuted,
                                            fontSize = 13.sp
                                        )
                                    } else {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            itemsIndexed(recentApps.take(8), key = { _, app -> app.componentKey }) { _, app ->
                                                Column(
                                                    modifier = Modifier
                                                        .clip(LumenShapes.Control)
                                                        .clickable { onLaunchApp(app) }
                                                        .padding(4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    AppIconImage(
                                                        componentName = ComponentName(app.packageName, app.className),
                                                        userSerial = app.userSerial,
                                                        iconLoader = iconLoader,
                                                        iconShape = preferences.iconShape,
                                                        iconPackPackage = preferences.iconPackPackage,
                                                        customIconUri = app.customIconUri,
                                                        isSuspended = app.isSuspended,
                                                        isWorkProfile = app.isWorkProfile,
                                                        themedMonochrome = preferences.themedMonochromeIcons,
                                                        size = 46.dp,
                                                        contentDescription = app.displayLabel
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = app.displayLabel,
                                                        color = colors.onSurface,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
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
            }
        }
    }
}

@Composable
private fun MediaControlBtn(symbol: String, onClick: () -> Unit) {
    val colors = LumenTheme.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.onSurface.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = colors.onSurface, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QuickPanelChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LumenTheme.colors
    Box(
        modifier = modifier
            .clip(LumenShapes.Chip)
            .background(if (active) colors.accent else colors.onSurface.copy(alpha = 0.07f))
            .border(0.75.dp, colors.hairlineStroke, LumenShapes.Chip)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) colors.onAccent else colors.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
