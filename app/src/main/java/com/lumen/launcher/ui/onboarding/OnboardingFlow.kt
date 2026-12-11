package com.lumen.launcher.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.ui.components.GlassCard
import com.lumen.launcher.ui.components.SpringButton
import com.lumen.launcher.ui.theme.LocalAnimSpeed
import com.lumen.launcher.ui.theme.LocalReducedMotion
import com.lumen.launcher.ui.theme.LumenElevation
import com.lumen.launcher.ui.theme.LumenMotion
import com.lumen.launcher.ui.theme.LumenShapes
import com.lumen.launcher.ui.theme.LumenTheme

@Composable
fun OnboardingFlow(
    hasNotificationListener: Boolean,
    hasAccessibilityEnabled: Boolean,
    isDefaultLauncher: Boolean,
    onRequestNotificationListener: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onComplete: () -> Unit
) {
    val colors = LumenTheme.colors
    val speed = LocalAnimSpeed.current
    val reducedMotion = LocalReducedMotion.current
    var step by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            shape = LumenShapes.Sheet,
            dense = true,
            elevationLevel = LumenElevation.Dialog,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Spring-morphing progress dots
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { idx ->
                        val dotW by animateDpAsState(
                            targetValue = if (idx == step) 22.dp else 6.dp,
                            animationSpec = LumenMotion.snappy(speed, reducedMotion),
                            label = "onboardingDot_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(dotW, 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == step) colors.accent
                                    else colors.onSurfaceMuted.copy(alpha = 0.35f)
                                )
                        )
                    }
                }

                AnimatedContent(targetState = step, label = "onboardingStep") { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (current) {
                            0 -> {
                                Text(
                                    text = "Welcome to Lumen",
                                    color = colors.onSurface,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.7).sp
                                )
                                Text(
                                    "A calm, frosted-glass home screen crafted around your wallpaper, tactile spring physics, and zero visual clutter.",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 14.5.sp,
                                    lineHeight = 21.sp
                                )
                            }
                            1 -> {
                                Text(
                                    text = "Badges & Media Controls",
                                    color = colors.onSurface,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.6).sp
                                )
                                Text(
                                    "Optional Notification Access enables unread dots and live Now Playing controls on your Smart Feed. Nothing is stored or sent anywhere.",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                                SpringButton(
                                    text = if (hasNotificationListener) "Notification access enabled" else "Grant notification access",
                                    onClick = onRequestNotificationListener,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            2 -> {
                                Text(
                                    text = "Optional Gesture Helper",
                                    color = colors.onSurface,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.6).sp
                                )
                                Text(
                                    "Optional Accessibility helper enables double-tap screen lock on Android 10 and shade fallback. Reads zero screen content.",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                                SpringButton(
                                    text = if (hasAccessibilityEnabled) "Gesture helper enabled" else "Enable gesture helper",
                                    onClick = onRequestAccessibility,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            else -> {
                                Text(
                                    text = "Set Lumen as Home",
                                    color = colors.onSurface,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.6).sp
                                )
                                Text(
                                    "Make Lumen your default home app so pressing Home returns cleanly to page 1 and app shortcuts work seamlessly.",
                                    color = colors.onSurfaceMuted,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                                SpringButton(
                                    text = if (isDefaultLauncher) "Default home active" else "Set as default home",
                                    onClick = onRequestDefaultLauncher,
                                    primary = !isDefaultLauncher,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (step > 0) {
                        SpringButton(
                            text = "Back",
                            onClick = { step-- },
                            primary = false
                        )
                    } else {
                        SpringButton(
                            text = "Skip",
                            onClick = onComplete,
                            primary = false
                        )
                    }
                    SpringButton(
                        text = if (step < 3) "Continue" else "Enter Lumen",
                        onClick = {
                            if (step < 3) step++ else onComplete()
                        },
                        primary = true
                    )
                }
            }
        }
    }
}
