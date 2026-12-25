package com.zenith.launcher.health.hydration

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import kotlin.math.roundToInt

/**
 * Compact Liquid Glass Home Screen Hydration Widget:
 * - Animated progress ring showing Consumed / Target
 * - Next sleep-safe reminder time (or bedtime taper status)
 * - Direct 1-tap `+250 mL` & `+500 mL` (or oz) quick-log buttons
 */
@Composable
fun HydrationHomeCard(
    snapshot: HydrationUiSnapshot,
    use24HourClock: Boolean,
    liquidGlassEnabled: Boolean,
    onQuickLog: (Int) -> Unit,
    onOpenCheckIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = snapshot.profile
    if (!profile.enabled) return

    val haptics = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val aquaAccent = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val plan = snapshot.plan
    val progress by animateFloatAsState(
        targetValue = plan.progressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "hydrationRing",
    )
    val cardInteraction = remember { MutableInteractionSource() }

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        tint = aquaAccent,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = cardInteraction,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onOpenCheckIn,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Compact circular progress ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 3.6.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = aquaAccent.copy(alpha = 0.20f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = aquaAccent,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.WaterDrop,
                    contentDescription = "Hydration progress",
                    tint = aquaAccent,
                    modifier = Modifier.size(16.dp),
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${HydrationCalculator.formatVolumeCompact(plan.consumedMl, profile.unit)} / ${HydrationCalculator.formatVolumeCompact(plan.breakdown.totalTargetMl, profile.unit)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val nextLabel = when {
                    plan.remainingMl <= 0 -> "Goal reached!"
                    plan.nextReminderMinute != null && plan.nextSuggestedMl != null ->
                        "Next: ${HydrationCalculator.formatVolumeCompact(plan.nextSuggestedMl!!, profile.unit)} at ${HydrationCalculator.formatMinuteOfDay(plan.nextReminderMinute, use24HourClock)}"
                    plan.nextReminderMinute != null ->
                        "Next sip ${HydrationCalculator.formatMinuteOfDay(plan.nextReminderMinute, use24HourClock)}"
                    else -> "Sleep taper · sips only"
                }
                Text(
                    text = nextLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                HydrationQuickLogPill(
                    label = "+${HydrationCalculator.formatVolumeCompact(profile.vesselSmallMl, profile.unit)}",
                    accent = aquaAccent,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onQuickLog(profile.vesselSmallMl)
                    },
                )
                HydrationQuickLogPill(
                    label = "+${HydrationCalculator.formatVolumeCompact(profile.vesselMediumMl, profile.unit)}",
                    accent = aquaAccent,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onQuickLog(profile.vesselMediumMl)
                    },
                )
            }
        }
    }
}

@Composable
private fun HydrationQuickLogPill(
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
        )
    }
}

/**
 * Interactive Daily Check-In Bottom Sheet / Liquid Glass Dialog:
 * 1. "When did you last drink water?" (Just now / 30m / 1h / 2h+)
 * 2. "How much water have you already consumed today?" (0 / None yet + slider + quick buttons)
 * 3. Live sleep-safe recalculated pace & calm advisory against late-day chugging
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrationCheckInDialog(
    snapshot: HydrationUiSnapshot,
    use24HourClock: Boolean,
    liquidGlassEnabled: Boolean,
    onSubmitCheckIn: (totalMl: Int, lastDrinkMinutesAgo: Int) -> Unit,
    onToggleModifier: (LifestyleModifier) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val profile = snapshot.profile
    val targetMl = snapshot.plan.breakdown.totalTargetMl
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var lastDrinkAgoMin by remember { mutableIntStateOf(30) }
    var reportedTotalMl by remember(snapshot.plan.consumedMl) {
        mutableFloatStateOf(snapshot.plan.consumedMl.toFloat())
    }

    val previewPlan = remember(profile, reportedTotalMl, lastDrinkAgoMin, use24HourClock) {
        val cal = java.util.Calendar.getInstance()
        val nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = reportedTotalMl.roundToInt(),
            nowMinuteOfDay = nowMin,
            lastDrinkMinutesAgo = lastDrinkAgoMin,
            use24HourClock = use24HourClock,
            skippedCountToday = snapshot.skippedCountToday,
            baselineCheckInCompletedToday = true,
        )
    }

    LiquidGlassDialog(
        title = "Hydration Check-In",
        subtitle = previewPlan.breakdown.summaryText,
        icon = Icons.Rounded.LocalDrink,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            LiquidGlassDialogButton(label = "Insights", onClick = {
                onDismiss()
                onOpenSettings()
            })
            LiquidGlassDialogButton(
                label = "Update Plan",
                primary = true,
                onClick = {
                    onSubmitCheckIn(reportedTotalMl.roundToInt(), lastDrinkAgoMin)
                    onDismiss()
                },
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Question 1: When did you last drink water?
            Text(
                text = "1. When did you last drink water?",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    0 to "Just now",
                    30 to "30m ago",
                    60 to "1h ago",
                    120 to "2h+ ago",
                ).forEach { (mins, label) ->
                    FilterChip(
                        selected = lastDrinkAgoMin == mins,
                        onClick = { lastDrinkAgoMin = mins },
                        label = { Text(label) },
                    )
                }
            }

            // Question 2: How much water have you already consumed today?
            val maxSlider = (targetMl * 1.25f).coerceAtLeast(3000f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "2. Already consumed today",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (reportedTotalMl.roundToInt() == 0) {
                        "0 (None yet)"
                    } else {
                        HydrationCalculator.formatVolume(reportedTotalMl.roundToInt(), profile.unit)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Slider(
                value = reportedTotalMl.coerceIn(0f, maxSlider),
                onValueChange = { reportedTotalMl = (((it + 25f) / 50f).toInt() * 50).toFloat() },
                valueRange = 0f..maxSlider,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilterChip(
                    selected = reportedTotalMl.roundToInt() == 0,
                    onClick = { reportedTotalMl = 0f },
                    label = { Text("0 / None yet") },
                )
                listOf(profile.vesselSmallMl, profile.vesselMediumMl, profile.vesselLargeMl).distinct().forEach { v ->
                    FilterChip(
                        selected = false,
                        onClick = { reportedTotalMl = (reportedTotalMl + v).coerceAtMost(maxSlider) },
                        label = { Text("+${HydrationCalculator.formatVolumeCompact(v, profile.unit)}") },
                    )
                }
            }

            // Quick lifestyle modifier tags
            Text(
                text = "Today's Context Modifiers",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LifestyleModifier.entries.forEach { mod ->
                    FilterChip(
                        selected = mod in profile.activeModifiers,
                        onClick = { onToggleModifier(mod) },
                        label = { Text(mod.label) },
                    )
                }
            }

            // Live Sleep-Safe Pacing Preview & Calm Advisory
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                    .padding(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NightlightRound,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Sleep-Safe Cutoff: ${HydrationCalculator.formatMinuteOfDay(previewPlan.bedtimeCutoffMin, use24HourClock)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (previewPlan.advisoryMessage != null) {
                    Text(
                        text = previewPlan.advisoryMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isDark) Color(0xFFFDE68A) else Color(0xFFB45309),
                    )
                } else if (previewPlan.slots.isNotEmpty()) {
                    val previewTimes = previewPlan.slots.take(4).joinToString(" · ") { slot ->
                        "${HydrationCalculator.formatMinuteOfDay(slot.minuteOfDay, use24HourClock)} (${HydrationCalculator.formatVolumeCompact(slot.suggestedMl, profile.unit)})"
                    }
                    Text(
                        text = "Upcoming pace: $previewTimes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
