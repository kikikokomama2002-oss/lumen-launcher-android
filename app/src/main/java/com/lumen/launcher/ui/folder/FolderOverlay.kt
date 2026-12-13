package com.lumen.launcher.ui.folder

import android.content.ComponentName
import android.graphics.Rect
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.domain.model.AppEntry
import com.lumen.launcher.domain.model.FolderChildItem
import com.lumen.launcher.domain.model.FolderTint
import com.lumen.launcher.domain.model.HomeItem
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.ui.components.IconTile
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenSansFamily
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.LumenHaptic

@Composable
fun FolderOverlay(
    folder: HomeItem.Folder?,
    appsByKey: Map<String, AppEntry>,
    preferences: LauncherPreferences,
    iconLoader: IconLoaderPipeline,
    isEditMode: Boolean,
    onRenameFolder: (String, String) -> Unit,
    onSetFolderTint: (String, FolderTint) -> Unit,
    onLaunchChild: (FolderChildItem, View?, Rect?) -> Unit,
    onRemoveChild: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current

    AnimatedVisibility(
        visible = folder != null,
        enter = fadeIn(LumenMotion.fluid(speed, reducedMotion)) +
            scaleIn(LumenMotion.fluid(speed, reducedMotion), initialScale = 0.84f),
        exit = fadeOut(LumenMotion.snappy(speed, reducedMotion)) +
            scaleOut(LumenMotion.snappy(speed, reducedMotion), targetScale = 0.88f)
    ) {
        val currentFolder = folder ?: return@AnimatedVisibility
        val colors = LumenTheme.colors
        val view = LocalView.current
        var titleText by remember(currentFolder.id, currentFolder.title) { mutableStateOf(currentFolder.title) }
        val pages = remember(currentFolder.children) { currentFolder.children.chunked(9).ifEmpty { listOf(emptyList()) } }
        val pagerState = rememberPagerState(pageCount = { pages.size })
        val surfaceTint = remember(currentFolder.folderTint, colors.isDark) {
            if (colors.isDark && currentFolder.folderTint == FolderTint.WHITE) Color(0xEC1C1C1E)
            else Color(currentFolder.folderTint.swatchArgb).copy(alpha = if (colors.isDark) 0.24f else 0.94f)
        }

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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .shadow(16.dp, LumenShapes.Sheet, clip = false, ambientColor = Color.Black.copy(alpha = 0.16f))
                    .clip(LumenShapes.Sheet)
                    .background(if (colors.isDark) Color(0xF01C1C1E) else Color.White)
                    .background(surfaceTint)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = titleText,
                            onValueChange = {
                                titleText = it
                                onRenameFolder(currentFolder.id, it)
                            },
                            singleLine = true,
                            cursorBrush = SolidColor(colors.accent),
                            textStyle = TextStyle(
                                color = colors.onSurface,
                                fontFamily = LumenSansFamily,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Start
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FolderTint.entries.forEach { tint ->
                                val selected = currentFolder.folderTint == tint
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(tint.swatchArgb))
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) colors.accent else Color.Black.copy(alpha = 0.14f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            HapticController.perform(view, LumenHaptic.TICK)
                                            onSetFolderTint(currentFolder.id, tint)
                                        }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth().height(292.dp)
                    ) { pageIdx ->
                        val itemsOnPage = pages[pageIdx]
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (row in 0..2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    for (col in 0..2) {
                                        val child = itemsOnPage.getOrNull(row * 3 + col)
                                        if (child != null) {
                                            val appEntry = appsByKey[child.componentKey]
                                            var bounds by remember { mutableStateOf<Rect?>(null) }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .onGloballyPositioned { coords ->
                                                        val b = coords.boundsInWindow()
                                                        bounds = Rect(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
                                                    }
                                                    .clickable {
                                                        onDismiss()
                                                        onLaunchChild(child, view, bounds)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                IconTile(
                                                    label = appEntry?.displayLabel ?: child.label,
                                                    componentName = ComponentName(child.packageName, child.className),
                                                    userSerial = child.userSerial,
                                                    iconLoader = iconLoader,
                                                    iconShape = preferences.iconShape,
                                                    iconScale = preferences.iconScale * 0.96f,
                                                    iconPackPackage = preferences.iconPackPackage,
                                                    customIconUri = appEntry?.customIconUri,
                                                    isSuspended = appEntry?.isSuspended ?: false,
                                                    isWorkProfile = appEntry?.isWorkProfile ?: false,
                                                    showLabel = preferences.showHomeLabels,
                                                    notificationCount = appEntry?.notificationCount ?: 0,
                                                    showBadges = preferences.showNotificationBadges,
                                                    showBadgeCount = preferences.showBadgeCounts,
                                                    isPlaceholder = appEntry == null,
                                                    isEditMode = isEditMode,
                                                    isDragged = false,
                                                    onHomeSurface = false,
                                                    themedMonochrome = preferences.themedMonochromeIcons,
                                                    showIconFrames = preferences.showIconFrames
                                                )
                                                if (isEditMode) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.danger)
                                                            .clickable { onRemoveChild(currentFolder.id, child.id) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("−", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (pages.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(pages.size) { idx ->
                                val dotW by animateDpAsState(
                                    targetValue = if (idx == pagerState.currentPage) 16.dp else 6.dp,
                                    animationSpec = LumenMotion.snappy(speed, reducedMotion),
                                    label = "folderDot_$idx"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(dotW, 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (idx == pagerState.currentPage) colors.accent
                                            else colors.onSurfaceMuted.copy(alpha = 0.35f)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
