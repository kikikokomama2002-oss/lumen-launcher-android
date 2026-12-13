package com.lumen.launcher.ui.shortcuts

import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.AppShortcutItem
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenSansFamily
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme

@Composable
fun ShortcutPopupOverlay(
    app: AppEntry?,
    shortcuts: List<AppShortcutItem>,
    homeItemId: String?,
    onLaunchShortcut: (AppShortcutItem, View?, Rect?) -> Unit,
    onAddToHome: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onUninstall: (AppEntry) -> Unit,
    onToggleHide: (AppEntry) -> Unit,
    onToggleLock: (AppEntry) -> Unit,
    onRenameApp: (AppEntry, String) -> Unit,
    onPickCustomIcon: (AppEntry) -> Unit,
    onResetCustomIcon: (AppEntry) -> Unit,
    onRemoveFromHome: (String) -> Unit,
    onSelectItem: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    var showEditDialog by remember(app?.componentKey) { mutableStateOf(false) }

    AnimatedVisibility(
        visible = app != null,
        enter = fadeIn(LumenMotion.snappy(speed, reducedMotion)) +
            scaleIn(LumenMotion.snappy(speed, reducedMotion), initialScale = 0.88f),
        exit = fadeOut(LumenMotion.snappy(speed, reducedMotion)) +
            scaleOut(LumenMotion.snappy(speed, reducedMotion), targetScale = 0.92f)
    ) {
        val currentApp = app ?: return@AnimatedVisibility
        val colors = LumenTheme.colors
        val view = LocalView.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                shape = LumenShapes.Card,
                dense = true,
                elevationLevel = LumenElevation.Dialog,
                modifier = Modifier
                    .widthIn(min = 256.dp, max = 320.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        text = currentApp.displayLabel,
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )

                    if (shortcuts.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.75.dp)
                                .background(colors.hairlineStroke)
                        )
                        shortcuts.forEach { sc ->
                            PopupRow(
                                label = sc.shortLabel,
                                onClick = { onLaunchShortcut(sc, view, null) }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.75.dp)
                            .background(colors.hairlineStroke)
                    )

                    if (homeItemId == null) {
                        PopupRow("Add to Home") {
                            onDismiss()
                            onAddToHome(currentApp)
                        }
                    } else {
                        PopupRow("Select") {
                            onDismiss()
                            onSelectItem(homeItemId)
                        }
                    }
                    PopupRow("App info") {
                        onDismiss()
                        onAppInfo(currentApp)
                    }
                    PopupRow("Edit label") {
                        showEditDialog = true
                    }
                    PopupRow("Edit icon") {
                        onDismiss()
                        onPickCustomIcon(currentApp)
                    }
                    if (!currentApp.customIconUri.isNullOrBlank()) {
                        PopupRow("Reset custom icon") {
                            onDismiss()
                            onResetCustomIcon(currentApp)
                        }
                    }
                    PopupRow(if (currentApp.isHidden) "Unhide app" else "Hide from drawer") {
                        onToggleHide(currentApp)
                    }
                    PopupRow(if (currentApp.isLocked) "Unlock app" else "Lock with biometric") {
                        onToggleLock(currentApp)
                    }
                    if (homeItemId != null) {
                        PopupRow("Remove from Home") {
                            onDismiss()
                            onRemoveFromHome(homeItemId)
                        }
                    }
                    PopupRow("Uninstall", isDestructive = true) {
                        onDismiss()
                        onUninstall(currentApp)
                    }
                }
            }
        }

        if (showEditDialog) {
            var draft by remember { mutableStateOf(currentApp.displayLabel) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.44f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showEditDialog = false }
                    ),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    shape = LumenShapes.Sheet,
                    dense = true,
                    elevationLevel = LumenElevation.Dialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(colors.onSurfaceMuted.copy(alpha = 0.35f))
                                .align(Alignment.CenterHorizontally)
                        )
                        Text(
                            text = "Edit app label",
                            color = colors.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(LumenShapes.Control)
                                .background(colors.onSurface.copy(alpha = 0.06f))
                                .border(0.75.dp, colors.hairlineStroke, LumenShapes.Control)
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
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
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpringButton(
                                text = "Cancel",
                                onClick = { showEditDialog = false },
                                primary = false,
                                modifier = Modifier.weight(1f)
                            )
                            SpringButton(
                                text = "Save",
                                onClick = {
                                    onRenameApp(currentApp, draft)
                                    showEditDialog = false
                                    onDismiss()
                                },
                                primary = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopupRow(
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LumenTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LumenShapes.Control)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (isDestructive) colors.danger else colors.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
