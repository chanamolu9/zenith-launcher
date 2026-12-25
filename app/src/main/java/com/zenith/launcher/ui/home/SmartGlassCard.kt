package com.zenith.launcher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.data.BluetoothDeviceBattery
import com.zenith.launcher.data.NextCalendarEvent
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.util.SocialMediaTimerEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SmartCardEntry(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

/**
 * Compact Native Liquid Glass Smart Widget Strip beneath the Clock:
 * Automatically surfaces relevant live context (Next Calendar Event, Bluetooth Earbuds/Watch
 * Battery, and Today's Social Screen-Time Summary) and lets the user tap to act or cycle cards.
 */
@Composable
fun SmartGlassWidgetStrip(
    nextEvent: NextCalendarEvent?,
    bluetoothBattery: BluetoothDeviceBattery?,
    socialTimerEnabled: Boolean,
    socialDailyUsageSeconds: Long,
    socialDailyCapMinutes: Int,
    use24HourClock: Boolean,
    liquidGlassEnabled: Boolean,
    onOpenCalendar: () -> Unit,
    onOpenSocialSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val primary = MaterialTheme.colorScheme.primary
    val locale = Locale.getDefault()
    val timeFormatter = remember(use24HourClock, locale) {
        SimpleDateFormat(if (use24HourClock) "HH:mm" else "h:mm a", locale)
    }

    val cards = buildList {
        if (nextEvent != null) {
            val timeLabel = if (nextEvent.allDay) {
                "All day"
            } else {
                timeFormatter.format(Date(nextEvent.startMillis))
            }
            val sub = if (nextEvent.location.isNotEmpty()) {
                "$timeLabel · ${nextEvent.location}"
            } else {
                timeLabel
            }
            add(
                SmartCardEntry(
                    icon = Icons.Rounded.CalendarMonth,
                    tint = primary,
                    title = nextEvent.title,
                    subtitle = sub,
                    onClick = onOpenCalendar,
                )
            )
        }
        if (bluetoothBattery != null) {
            add(
                SmartCardEntry(
                    icon = Icons.Rounded.Bluetooth,
                    tint = if (isDark) Color(0xFF60B5FF) else Color(0xFF1D62B8),
                    title = "${bluetoothBattery.name} · ${bluetoothBattery.batteryPercent}%",
                    subtitle = "Connected Bluetooth battery",
                    onClick = onOpenCalendar,
                )
            )
        }
        if (socialTimerEnabled || socialDailyUsageSeconds >= 60L) {
            val usedLabel = SocialMediaTimerEngine.formatUsageDuration(socialDailyUsageSeconds)
            val capPart = if (socialDailyCapMinutes > 0) {
                " / ${SocialMediaTimerEngine.formatLimitLabel(socialDailyCapMinutes)} daily cap"
            } else {
                " social today"
            }
            add(
                SmartCardEntry(
                    icon = Icons.Rounded.HourglassBottom,
                    tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                    title = "Social Time · $usedLabel",
                    subtitle = "$usedLabel$capPart",
                    onClick = onOpenSocialSettings,
                )
            )
        }
    }

    if (cards.isEmpty()) return

    var activeIndex by remember(cards.size) { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, cards.lastIndex)
    val card = cards[safeIndex]
    val shape = RoundedCornerShape(16.dp)

    LiquidGlassSurface(
        shape = shape,
        prominence = LiquidGlassProminence.CLEAR,
        tint = card.tint,
        enabled = liquidGlassEnabled,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .reactiveGlassTouch(pressedScale = 0.98f, glowColor = card.tint, glowAlpha = 0.18f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = card.onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = card.icon,
                contentDescription = null,
                tint = card.tint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = card.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = "· ${card.subtitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (cards.size > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { activeIndex = (safeIndex + 1) % cards.size }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${safeIndex + 1}/${cards.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    )
                    Spacer(modifier = Modifier.width(1.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Next smart card",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}
