package com.lumen.launcher.ui.components

import android.content.ComponentName
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.domain.model.FolderChildItem
import com.lumen.launcher.domain.model.FolderTint
import com.lumen.launcher.domain.model.IconShape
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalBlurWallpaper
import com.lumen.launcher.ui.theme.LocalGrainBitmap
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMonoFamily
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme
import com.lumen.launcher.util.HapticController
import com.lumen.launcher.util.IconShapePath
import com.lumen.launcher.util.LumenHaptic

/**
 * Architectural frosted glass surface backed by cached downscaled StackBlur wallpaper:
 * (a) 1dp top-edge highlight gradient (25% white fading to transparent),
 * (b) 8-12% hairline border,
 * (c) two-layer shadow (wide soft ambient + tight key shadow),
 * (d) faint wallpaper-derived tint inside the glass,
 * (e) 2.5% film grain overlay preventing gradient banding.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = LumenShapes.Card,
    dense: Boolean = false,
    elevationLevel: LumenElevation = LumenElevation.Card,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LumenTheme.colors
    val blurBitmap = LocalBlurWallpaper.current
    val grainBitmap = LocalGrainBitmap.current
    val blurImage = remember(blurBitmap) { blurBitmap?.asImageBitmap() }
    val grainImage = remember(grainBitmap) { grainBitmap?.asImageBitmap() }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevationLevel.ambientShadow,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.26f),
                spotColor = Color.Black.copy(alpha = 0.14f)
            )
            .shadow(
                elevation = elevationLevel.keyShadow,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.18f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(shape)
            .drawBehind {
                if (blurImage != null && !colors.isAmoled) {
                    drawImage(
                        image = blurImage,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(blurImage.width, blurImage.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                        alpha = if (dense) 0.56f else 0.78f
                    )
                }
                drawRect(if (dense) colors.glassSurfaceDense else colors.glassSurface)
                // Wallpaper-derived atmospheric inner tint
                drawRect(colors.glassWallpaperTint)
                // 2.5% monochrome film grain overlay to prevent 8-bit banding
                if (grainImage != null) {
                    drawImage(
                        image = grainImage,
                        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
                        alpha = 0.025f
                    )
                }
            }
            // Hairline border + 1dp top-edge highlight gradient
            .border(
                width = 0.75.dp,
                color = colors.hairlineStroke,
                shape = shape
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    0f to colors.topHighlightStroke,
                    0.35f to Color.Transparent
                ),
                shape = shape
            ),
        content = content
    )
}

@Composable
fun GlassSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LumenTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.44f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        GlassCard(
            shape = LumenShapes.Sheet,
            dense = true,
            elevationLevel = LumenElevation.Sheet,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 6.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colors.onSurfaceMuted.copy(alpha = 0.35f))
                        .align(Alignment.CenterHorizontally)
                )
                Box(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
    }
}

@Composable
fun SpringButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true
) {
    val view = LocalView.current
    val colors = LumenTheme.colors
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = LumenMotion.snappy(speed, reducedMotion),
        label = "springButtonScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(LumenShapes.Control)
            .background(if (primary) colors.accent else colors.glassSurface)
            .then(
                if (!primary) Modifier.border(0.75.dp, colors.hairlineStroke, LumenShapes.Control)
                else Modifier
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button
            ) {
                HapticController.perform(view, LumenHaptic.TAP)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (primary) colors.onAccent else colors.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun AppIconImage(
    componentName: ComponentName,
    userSerial: Long,
    iconLoader: IconLoaderPipeline,
    iconShape: IconShape,
    iconPackPackage: String?,
    customIconUri: String?,
    isSuspended: Boolean,
    isWorkProfile: Boolean,
    themedMonochrome: Boolean = false,
    showIconFrames: Boolean = false,
    size: Dp,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val colors = LumenTheme.colors
    val accentArgb = colors.accent.toArgb()
    val surfaceTintArgb = colors.accentSoft.toArgb()

    var bitmap by remember(
        componentName, userSerial, iconShape, iconPackPackage, customIconUri,
        isSuspended, isWorkProfile, themedMonochrome, showIconFrames, accentArgb
    ) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(
        componentName, userSerial, iconShape, iconPackPackage, customIconUri,
        isSuspended, isWorkProfile, themedMonochrome, showIconFrames, accentArgb
    ) {
        bitmap = iconLoader.loadIcon(
            componentName = componentName,
            userSerial = userSerial,
            shape = iconShape,
            iconPackPackage = iconPackPackage,
            customIconUri = customIconUri,
            isSuspended = isSuspended,
            isWorkProfile = isWorkProfile,
            themedMonochrome = themedMonochrome,
            showIconFrames = showIconFrames,
            accentArgb = accentArgb,
            surfaceTintArgb = surfaceTintArgb
        ).asImageBitmap()
    }

    val shape = remember(iconShape) { IconShapePath.toComposeShape(iconShape) }

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 3.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(shape)
            .background(colors.glassSurface.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun IconTile(
    label: String,
    componentName: ComponentName,
    userSerial: Long,
    iconLoader: IconLoaderPipeline,
    iconShape: IconShape,
    iconScale: Float,
    iconPackPackage: String?,
    customIconUri: String?,
    isSuspended: Boolean,
    isWorkProfile: Boolean,
    showLabel: Boolean,
    notificationCount: Int,
    showBadges: Boolean,
    showBadgeCount: Boolean,
    isPlaceholder: Boolean,
    isEditMode: Boolean,
    isDragged: Boolean,
    onHomeSurface: Boolean,
    themedMonochrome: Boolean = false,
    showIconFrames: Boolean = false,
    isSelected: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    modifier: Modifier = Modifier
) {
    val colors = LumenTheme.colors
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = when {
            isDragged -> 1.10f
            pressed -> 0.92f
            isEditMode -> 0.95f
            else -> 1f
        },
        animationSpec = LumenMotion.snappy(speed, reducedMotion),
        label = "iconPressScale"
    )
    val iconSize = (50.dp * iconScale).coerceIn(38.dp, 64.dp)

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .alpha(if (isPlaceholder || isSuspended) 0.5f else 1f)
            .semantics { this.contentDescription = label }
            .then(
                if (isSelected) {
                    Modifier
                        .clip(LumenShapes.Control)
                        .background(colors.accent.copy(alpha = 0.14f))
                        .border(1.5.dp, colors.accent, LumenShapes.Control)
                        .padding(vertical = 3.dp)
                } else Modifier
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            AppIconImage(
                componentName = componentName,
                userSerial = userSerial,
                iconLoader = iconLoader,
                iconShape = iconShape,
                iconPackPackage = iconPackPackage,
                customIconUri = customIconUri,
                isSuspended = isSuspended,
                isWorkProfile = isWorkProfile,
                themedMonochrome = themedMonochrome,
                showIconFrames = showIconFrames,
                size = iconSize,
                contentDescription = label
            )

            this@Column.AnimatedVisibility(
                visible = showBadges && notificationCount > 0 && !isSelected,
                enter = scaleIn(LumenMotion.snappy(speed, reducedMotion)) + fadeIn(LumenMotion.snappy(speed, reducedMotion)),
                exit = scaleOut(LumenMotion.snappy(speed, reducedMotion)) + fadeOut(LumenMotion.snappy(speed, reducedMotion))
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = 3.dp, y = (-3).dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .border(1.5.dp, colors.surfaceElevated, CircleShape)
                        .padding(
                            horizontal = if (showBadgeCount) 4.5.dp else 0.dp,
                            vertical = if (showBadgeCount) 0.5.dp else 0.dp
                        )
                        .then(if (!showBadgeCount) Modifier.size(9.dp) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    if (showBadgeCount) {
                        Text(
                            text = if (notificationCount > 99) "99+" else notificationCount.toString(),
                            color = Color.White,
                            fontFamily = LumenMonoFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                color = if (onHomeSurface) colors.homeLabelColor else colors.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = if (onHomeSurface) {
                    TextStyle(
                        shadow = Shadow(
                            color = colors.homeLabelShadow,
                            offset = Offset(0f, 1.dp.value),
                            blurRadius = 4f
                        )
                    )
                } else TextStyle.Default,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

/**
 * One UI 9 Folder preview tile with rounded translucent backing, chosen FolderTint,
 * and a crisp 3x3 mini-icon preview grid (up to 9 apps).
 */
@Composable
fun FolderPreviewTile(
    title: String,
    children: List<FolderChildItem>,
    folderTint: FolderTint = FolderTint.WHITE,
    iconLoader: IconLoaderPipeline,
    iconShape: IconShape,
    iconScale: Float,
    iconPackPackage: String?,
    showLabel: Boolean,
    isEditMode: Boolean,
    onHomeSurface: Boolean,
    themedMonochrome: Boolean = false,
    showIconFrames: Boolean = false,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LumenTheme.colors
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val boxSize = (50.dp * iconScale).coerceIn(38.dp, 64.dp)
    val miniSize = boxSize * 0.24f
    val previewApps = children.take(9)
    val shape = remember(iconShape) { IconShapePath.toComposeShape(iconShape) }
    val scale by animateFloatAsState(
        targetValue = if (isEditMode) 0.95f else 1f,
        animationSpec = LumenMotion.snappy(speed, reducedMotion),
        label = "folderEditScale"
    )
    val tintColor = remember(folderTint, colors.isDark) {
        if (colors.isDark && folderTint == FolderTint.WHITE) Color(0xCC2C2C30)
        else Color(folderTint.swatchArgb).copy(alpha = if (colors.isDark) 0.28f else 0.78f)
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = "Folder $title" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(boxSize)
                .shadow(
                    elevation = 3.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.10f)
                )
                .clip(shape)
                .background(tintColor)
                .then(
                    when {
                        isSelected -> Modifier.border(2.dp, colors.accent, shape)
                        isEditMode -> Modifier.border(1.dp, colors.accent.copy(alpha = 0.65f), shape)
                        else -> Modifier
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (row in 0..2) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (col in 0..2) {
                            val idx = row * 3 + col
                            val child = previewApps.getOrNull(idx)
                            if (child != null) {
                                AppIconImage(
                                    componentName = ComponentName(child.packageName, child.className),
                                    userSerial = child.userSerial,
                                    iconLoader = iconLoader,
                                    iconShape = iconShape,
                                    iconPackPackage = iconPackPackage,
                                    customIconUri = null,
                                    isSuspended = false,
                                    isWorkProfile = false,
                                    themedMonochrome = themedMonochrome,
                                    showIconFrames = showIconFrames,
                                    size = miniSize,
                                    contentDescription = child.label
                                )
                            } else {
                                Spacer(Modifier.width(miniSize).height(miniSize))
                            }
                        }
                    }
                }
            }
        }

        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = title,
                color = if (onHomeSurface) colors.homeLabelColor else colors.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = if (onHomeSurface) {
                    TextStyle(
                        shadow = Shadow(
                            color = colors.homeLabelShadow,
                            offset = Offset(0f, 1f),
                            blurRadius = 4f
                        )
                    )
                } else TextStyle.Default,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
