package com.lumen.launcher.ui.home

import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.launcher.data.repo.DeviceTelemetry
import com.lumen.launcher.ui.theme.LumenDisplayFamily
import com.lumen.launcher.ui.theme.LumenMonoFamily
import com.lumen.launcher.ui.theme.LumenSansFamily
import com.lumen.launcher.ui.theme.LumenTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HeroClockHeader(
    telemetry: DeviceTelemetry,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LumenTheme.colors
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            val nextMinuteDelay = (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
            delay(nextMinuteDelay)
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()) }
    val alarmFormat = remember { SimpleDateFormat("EEE HH:mm", Locale.getDefault()) }
    val nowDate = remember(nowMs / 60_000L) { Date(nowMs) }

    val textShadow = remember(colors.homeTextShadow) {
        Shadow(color = colors.homeTextShadow, offset = Offset(0f, 2f), blurRadius = 8f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                runCatching {
                    context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            // Aligned with 16dp outer grid margin (grid box already adds 16dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = timeFormat.format(nowDate),
            color = colors.homeTextColor,
            fontFamily = LumenDisplayFamily,
            fontSize = 64.sp,
            lineHeight = 66.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-2.6).sp,
            style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow)
        )
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateFormat.format(nowDate),
                color = colors.homeTextColor.copy(alpha = 0.86f),
                fontFamily = LumenSansFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(shadow = textShadow)
            )
            Text(
                text = "·",
                color = colors.homeTextColor.copy(alpha = 0.50f),
                fontSize = 13.5.sp
            )
            Text(
                text = "${telemetry.batteryPercent}%${if (telemetry.isCharging) " +" else ""}",
                color = colors.homeTextColor.copy(alpha = 0.78f),
                fontFamily = LumenMonoFamily,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow)
            )
            telemetry.nextAlarmEpochMs?.let { alarmMs ->
                Text(
                    text = "·",
                    color = colors.homeTextColor.copy(alpha = 0.50f),
                    fontSize = 13.5.sp
                )
                Text(
                    text = "Alarm ${alarmFormat.format(Date(alarmMs))}",
                    color = colors.homeTextColor.copy(alpha = 0.78f),
                    fontFamily = LumenMonoFamily,
                    fontSize = 11.5.sp,
                    style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow)
                )
            }
        }
    }
}
