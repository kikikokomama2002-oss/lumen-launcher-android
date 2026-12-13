package com.lumen.launcher.ui.wallpaper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.R
import com.lumen.launcher.ui.components.GlassSheet
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme

private data class BundledWallpaperChoice(
    val title: String,
    val subtitle: String,
    val resId: Int
)

private val BUNDLED_WALLPAPERS = listOf(
    BundledWallpaperChoice("Sky Bloom", "Airy alabaster light", R.drawable.wallpaper_sky_bloom),
    BundledWallpaperChoice("Mint Breeze", "Soft sage light", R.drawable.wallpaper_mint_breeze),
    BundledWallpaperChoice("Midnight Silk", "Charcoal AMOLED", R.drawable.wallpaper_midnight_silk)
)

@Composable
fun WallpaperPickerSheet(
    onApplyBundled: (Int) -> Unit,
    onOpenSystemPicker: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LumenTheme.colors

    GlassSheet(
        onDismiss = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Lumen Wallpapers",
                        color = colors.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Applies to home & updates dynamic glass palette",
                        color = colors.onSurfaceMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BUNDLED_WALLPAPERS.forEach { wp ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(152.dp)
                            .clip(LumenShapes.Card)
                            .border(0.75.dp, colors.hairlineStroke, LumenShapes.Card)
                            .clickable {
                                onApplyBundled(wp.resId)
                                onDismiss()
                            }
                    ) {
                        Image(
                            painter = painterResource(wp.resId),
                            contentDescription = wp.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.45f to Color.Transparent,
                                        1f to Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(wp.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(wp.subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 10.5.sp)
                        }
                    }
                }
            }

            SpringButton(
                text = "Choose from System Gallery",
                onClick = {
                    onDismiss()
                    onOpenSystemPicker()
                },
                primary = false,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
