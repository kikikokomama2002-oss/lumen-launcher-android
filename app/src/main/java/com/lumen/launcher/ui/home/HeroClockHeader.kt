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
        Shadow(color = colors.homeTextShadow, offset = Offset(0f, 1.5f), blurRadius = 5f)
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
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = dateFormat.format(nowDate),
            color = colors.homeTextColor.copy(alpha = 0.88f),
            fontFamily = LumenSansFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.1).sp,
            style = TextStyle(shadow = textShadow)
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = timeFormat.format(nowDate),
                color = colors.homeTextColor,
                fontFamily = LumenDisplayFamily,
                fontSize = 54.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-2.0).sp,
                style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow)
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${telemetry.batteryPercent}%${if (telemetry.isCharging) " · Charging" else ""}",
                    color = colors.homeTextColor.copy(alpha = 0.84f),
                    fontFamily = LumenMonoFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow)
                )
                telemetry.nextAlarmEpochMs?.let { alarmMs ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Alarm ${alarmFormat.format(Date(alarmMs))}",
                        color = colors.homeTextColor.copy(alpha = 0.78f),
                        fontFamily = LumenMonoFamily,
                        fontSize = 11.sp,
                        style = TextStyle(fontFeatureSettings = "tnum", shadow = textShadow)
                    )
                }
            }
        }
    }
}
