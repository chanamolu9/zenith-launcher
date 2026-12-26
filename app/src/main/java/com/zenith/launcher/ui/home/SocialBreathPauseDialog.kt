package com.zenith.launcher.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import kotlinx.coroutines.delay

/**
 * Calm 5-second "Take a Breath" pause modal shown before launching monitored social apps
 * when Mindful Pause is enabled in Social Wellbeing.
 */
@Composable
fun SocialBreathPauseDialog(
    app: AppInfo,
    dailyUsageMinutes: Int,
    dailyCapMinutes: Int,
    liquidGlassEnabled: Boolean,
    onContinueToApp: () -> Unit,
    onCancel: () -> Unit,
) {
    var secondsLeft by remember(app.componentKey) { mutableIntStateOf(5) }
    val ringScale by animateFloatAsState(
        targetValue = if (secondsLeft % 2 == 1) 1.0f else 0.78f,
        animationSpec = tween(durationMillis = 950, easing = LinearEasing),
        label = "breathScale",
    )

    LaunchedEffect(app.componentKey) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
    }

    val capInfo = if (dailyCapMinutes > 0) {
        "Today: ${dailyUsageMinutes}m of ${dailyCapMinutes}m social cap"
    } else if (dailyUsageMinutes > 0) {
        "Today: ${dailyUsageMinutes}m spent on social apps"
    } else {
        "Mindful check before opening ${app.displayLabel}"
    }

    LiquidGlassDialog(
        title = "Take a Breath",
        subtitle = capInfo,
        icon = Icons.Rounded.SelfImprovement,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onCancel,
        actions = {
            LiquidGlassDialogButton(
                label = "Stay on Home",
                primary = secondsLeft > 0,
                onClick = onCancel,
            )
            LiquidGlassDialogButton(
                label = if (secondsLeft > 0) "Wait (${secondsLeft}s)" else "Open ${app.displayLabel}",
                primary = secondsLeft == 0,
                enabled = secondsLeft == 0,
                onClick = onContinueToApp,
            )
        },
    ) {
        val primaryColor = MaterialTheme.colorScheme.primary
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(124.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxR = size.minDimension * 0.46f
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.14f),
                        radius = maxR * ringScale,
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.55f),
                        radius = maxR * ringScale,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
                Text(
                    text = if (secondsLeft > 0) "$secondsLeft" else "✓",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Light,
                    color = primaryColor,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (secondsLeft > 0) {
                    "Inhale slowly… Is opening ${app.displayLabel} intentional right now?"
                } else {
                    "Ready whenever you are."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Calm Liquid Glass lockout shield shown whenever a limited app has reached its daily cap.
 * Blocks launch directly from Home, Drawer, Folders, Recent Apps, or notification taps,
 * matching the notification suppression active until midnight.
 */
@Composable
fun TimeLimitReachedDialog(
    app: AppInfo,
    dailyUsageMinutes: Int,
    dailyCapMinutes: Int,
    liquidGlassEnabled: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    LiquidGlassDialog(
        title = "Time Limit Reached",
        subtitle = "Daily limit: ${dailyUsageMinutes}m of ${dailyCapMinutes}m used",
        icon = Icons.Rounded.HourglassBottom,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            LiquidGlassDialogButton(
                label = "Adjust Limit",
                onClick = onOpenSettings,
            )
            LiquidGlassDialogButton(
                label = "OK",
                primary = true,
                onClick = onDismiss,
            )
        },
    ) {
        Text(
            text = "${app.displayLabel} is locked until midnight. Notifications from limited apps are paused so you can stay focused.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
