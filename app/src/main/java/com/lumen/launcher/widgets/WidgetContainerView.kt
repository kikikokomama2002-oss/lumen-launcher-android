package com.lumen.launcher.widgets

import android.appwidget.AppWidgetHostView
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.LumenHaptic
import kotlin.math.roundToInt

@Composable
fun WidgetContainerView(
    widget: HomeItem.Widget,
    widgetHost: LumenAppWidgetHost,
    cellWidthPx: Float,
    cellHeightPx: Float,
    isEditMode: Boolean,
    onResizeSpan: (newSpanX: Int, newSpanY: Int) -> Unit,
    onRemoveWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = LumenTheme.colors
    val density = LocalDensity.current
    val cornerRadiusPx = with(density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                context.resources.getDimension(android.R.dimen.system_app_widget_background_radius)
            }.getOrElse { 24.dp.toPx() }
        } else {
            24.dp.toPx()
        }
    }

    val hostView: AppWidgetHostView? = remember(widget.appWidgetId) {
        widgetHost.safeCreateView(widget.appWidgetId)
    }

    DisposableEffect(hostView, widget.spanX, widget.spanY, cellWidthPx, cellHeightPx) {
        if (hostView != null && cellWidthPx > 0f && cellHeightPx > 0f) {
            val wDp = ((widget.spanX * cellWidthPx) / density.density).toInt().coerceAtLeast(60)
            val hDp = ((widget.spanY * cellHeightPx) / density.density).toInt().coerceAtLeast(60)
            val options = Bundle().apply {
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
                putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
            }
            runCatching { hostView.updateAppWidgetOptions(options) }
        }
        onDispose { }
    }

    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .clip(LumenShapes.Card)
            .then(
                if (isEditMode) {
                    Modifier.border(1.5.dp, colors.accent.copy(alpha = 0.8f), LumenShapes.Card)
                } else Modifier
            )
    ) {
        if (hostView != null) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        clipToOutline = true
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, outline: Outline) {
                                outline.setRoundRect(0, 0, v.width, v.height, cornerRadiusPx)
                            }
                        }
                        (hostView.parent as? ViewGroup)?.removeView(hostView)
                        addView(
                            hostView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                update = { container ->
                    if (hostView.parent !== container) {
                        (hostView.parent as? ViewGroup)?.removeView(hostView)
                        container.removeAllViews()
                        container.addView(
                            hostView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                    container.invalidateOutline()
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Safe fallback if widget provider was uninstalled or host failed
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.glassSurface)
                    .clickable { onRemoveWidget() }
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Widget unavailable",
                    color = colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Tap to remove",
                    color = colors.onSurfaceMuted,
                    fontSize = 11.sp
                )
            }
        }

        if (isEditMode) {
            // Right edge resize handle
            ResizeHandleDot(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .pointerInput(widget.spanX, widget.spanY, cellWidthPx) {
                        detectDragGestures(
                            onDragStart = { dragAccumX = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumX += dragAmount.x
                                if (cellWidthPx > 20f) {
                                    val deltaCols = (dragAccumX / cellWidthPx).roundToInt()
                                    if (deltaCols != 0) {
                                        dragAccumX = 0f
                                        HapticController.perform(view, LumenHaptic.TICK)
                                        onResizeSpan((widget.spanX + deltaCols).coerceAtLeast(1), widget.spanY)
                                    }
                                }
                            }
                        )
                    },
                accent = colors.accent
            )

            // Bottom edge resize handle
            ResizeHandleDot(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .pointerInput(widget.spanX, widget.spanY, cellHeightPx) {
                        detectDragGestures(
                            onDragStart = { dragAccumY = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumY += dragAmount.y
                                if (cellHeightPx > 20f) {
                                    val deltaRows = (dragAccumY / cellHeightPx).roundToInt()
                                    if (deltaRows != 0) {
                                        dragAccumY = 0f
                                        HapticController.perform(view, LumenHaptic.TICK)
                                        onResizeSpan(widget.spanX, (widget.spanY + deltaRows).coerceAtLeast(1))
                                    }
                                }
                            }
                        )
                    },
                accent = colors.accent
            )

            // Quick remove chip in top-end corner during Edit Mode
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable {
                        HapticController.perform(view, LumenHaptic.CONFIRM)
                        onRemoveWidget()
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("Remove", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ResizeHandleDot(
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .border(2.5.dp, accent, CircleShape)
    )
}
