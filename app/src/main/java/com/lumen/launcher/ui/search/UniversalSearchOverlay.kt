package com.lumen.launcher.ui.search

import android.content.ComponentName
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.lumen.launcher.domain.model.LauncherPreferences
import com.lumen.launcher.domain.usecase.GroupedSearchResults
import com.lumen.launcher.domain.usecase.SettingSearchResult
import com.lumen.launcher.system.IconLoaderPipeline
import com.lumen.launcher.ui.components.AppIconImage
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.LumenVectors
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenSansFamily
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme

/**
 * Spotlight-style universal search overlay triggered by GestureAction.OPEN_SEARCH
 * (e.g. swipe down or two-finger swipe up), searching apps (fuzzy + Pinyin), shortcuts, and settings.
 */
@Composable
fun UniversalSearchOverlay(
    visible: Boolean,
    query: String,
    searchResults: GroupedSearchResults,
    preferences: LauncherPreferences,
    iconLoader: IconLoaderPipeline,
    onQueryChange: (String) -> Unit,
    onLaunchApp: (AppEntry, View?, Rect?) -> Unit,
    onLaunchShortcut: (AppShortcutItem, View?, Rect?) -> Unit,
    onOpenSettingResult: (SettingSearchResult) -> Unit,
    onDismiss: () -> Unit
) {
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    val colors = LumenTheme.colors
    val view = LocalView.current
    val focusRequester = remember { FocusRequester() }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(LumenMotion.snappy(speed, reducedMotion)) +
            scaleIn(LumenMotion.snappy(speed, reducedMotion), initialScale = 0.94f),
        exit = fadeOut(LumenMotion.snappy(speed, reducedMotion)) +
            scaleOut(LumenMotion.snappy(speed, reducedMotion), targetScale = 0.96f)
    ) {
        LaunchedEffect(visible) {
            if (visible) runCatching { focusRequester.requestFocus() }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(
                    shape = LumenShapes.Dock,
                    dense = true,
                    elevationLevel = LumenElevation.Dialog,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LumenVectors.Search(tint = colors.accent, size = 19.dp)
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search apps, Pinyin (wx), shortcuts, settings…",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                cursorBrush = SolidColor(colors.accent),
                                textStyle = TextStyle(
                                    color = colors.onSurface,
                                    fontFamily = LumenSansFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                            )
                        }
                        Text(
                            text = if (query.isEmpty()) "Close" else "Clear",
                            color = colors.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(LumenShapes.Chip)
                                .clickable {
                                    if (query.isEmpty()) onDismiss() else onQueryChange("")
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (searchResults.apps.isNotEmpty()) {
                        item {
                            Text(
                                text = if (query.isBlank()) "Suggested Apps" else "Apps",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(searchResults.apps.take(8), key = { it.componentKey }) { app ->
                            GlassCard(
                                shape = LumenShapes.Control,
                                dense = true,
                                elevationLevel = LumenElevation.Card,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        onLaunchApp(app, view, null)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                                        size = 38.dp,
                                        contentDescription = app.displayLabel
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.displayLabel, color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                        Text(app.category.label, color = colors.onSurfaceMuted, fontSize = 11.5.sp)
                                    }
                                    LumenVectors.ChevronRight(colors.onSurfaceMuted, 15.dp)
                                }
                            }
                        }
                    }

                    if (query.isNotBlank() && searchResults.shortcuts.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Shortcuts",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        items(searchResults.shortcuts, key = { "${it.first.componentKey}_${it.second.id}" }) { (owner, sc) ->
                            GlassCard(
                                shape = LumenShapes.Control,
                                dense = true,
                                elevationLevel = LumenElevation.Card,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        onLaunchShortcut(sc, view, null)
                                    }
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
                                        size = 32.dp,
                                        contentDescription = owner.displayLabel
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sc.shortLabel, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(owner.displayLabel, color = colors.onSurfaceMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (query.isNotBlank() && searchResults.settings.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Home screen settings",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        items(searchResults.settings, key = { it.id }) { setting ->
                            GlassCard(
                                shape = LumenShapes.Control,
                                dense = true,
                                elevationLevel = LumenElevation.Card,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        onOpenSettingResult(setting)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(setting.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        Text(setting.subtitle, color = colors.onSurfaceMuted, fontSize = 12.sp)
                                    }
                                    LumenVectors.ChevronRight(colors.onSurfaceMuted, 16.dp)
                                }
                            }
                        }
                    }

                    if (searchResults.isEmpty) {
                        item {
                            GlassCard(
                                shape = LumenShapes.Card,
                                dense = true,
                                elevationLevel = LumenElevation.Card,
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("No results for \"$query\"", color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Try an app name, acronym, or Pinyin initials", color = colors.onSurfaceMuted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
