package com.zenith.launcher.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.service.ScheduledRebootManager
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.util.BirthdayEngine
import com.zenith.launcher.util.ContactBirthday
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class BalloonSeed(
    val xFrac: Float,
    val startPhase: Float,
    val speed: Float,
    val radiusDp: Float,
    val swayAmp: Float,
    val color: Color,
)

private data class ConfettiSeed(
    val xFrac: Float,
    val startPhase: Float,
    val speed: Float,
    val widthDp: Float,
    val heightDp: Float,
    val spinSpeed: Float,
    val driftAmp: Float,
    val color: Color,
)

/**
 * Full-screen Liquid Glass Birthday Celebration animation triggered the first time
 * the phone owner unlocks their device on or after 00:00 AM on their birthday.
 */
@Composable
fun OwnerBirthdayCelebrationOverlay(
    ownerName: String,
    liquidGlassEnabled: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.82f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "birthdayCardScale",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "birthdayCelebration")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "celebrationCycle",
    )
    val sparklePulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sparklePulse",
    )

    val palette = remember {
        listOf(
            Color(0xFFFFD166), // Gold
            Color(0xFFFF6B8B), // Coral Rose
            Color(0xFF64B5F6), // Sky Blue
            Color(0xFFB388FF), // Soft Violet
            Color(0xFF4DD0E1), // Aqua Mint
            Color(0xFFFFA726), // Warm Amber
        )
    }

    val balloons = remember(palette) {
        List(14) { i ->
            BalloonSeed(
                xFrac = ((i * 0.173f + 0.06f) % 0.88f) + 0.06f,
                startPhase = (i * 0.21f) % 1f,
                speed = 0.85f + (i % 4) * 0.22f,
                radiusDp = 20f + (i % 4) * 5f,
                swayAmp = 14f + (i % 3) * 8f,
                color = palette[i % palette.size],
            )
        }
    }

    val confetti = remember(palette) {
        List(56) { i ->
            ConfettiSeed(
                xFrac = ((i * 0.117f + 0.03f) % 0.94f) + 0.03f,
                startPhase = (i * 0.137f) % 1f,
                speed = 1.0f + (i % 5) * 0.35f,
                widthDp = 5f + (i % 3) * 2.5f,
                heightDp = 9f + (i % 4) * 3f,
                spinSpeed = (if (i % 2 == 0) 1f else -1f) * (240f + (i % 4) * 120f),
                driftAmp = 18f + (i % 4) * 10f,
                color = palette[(i * 2) % palette.size],
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xD9090D1C),
                        Color(0xCC12162E),
                        Color(0xDF090B14),
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        // Animated celebration canvas: fireworks starbursts, rising balloons & tumbling confetti
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Subtle golden starburst fireworks in upper sky
            val burstCenters = listOf(
                Offset(w * 0.22f, h * 0.18f),
                Offset(w * 0.78f, h * 0.22f),
                Offset(w * 0.50f, h * 0.12f),
                Offset(w * 0.16f, h * 0.78f),
                Offset(w * 0.84f, h * 0.76f),
            )
            burstCenters.forEachIndexed { idx, center ->
                val phase = (sparklePulse + idx * 0.22f) % 1f
                val burstAlpha = (sin(phase * PI).toFloat()).coerceIn(0f, 1f) * 0.65f
                val maxR = (44f + (idx % 3) * 18f) * density
                val currentR = maxR * (0.25f + phase * 0.75f)
                val rayColor = palette[idx % palette.size].copy(alpha = burstAlpha)
                val rays = 12
                for (r in 0 until rays) {
                    val angle = (r.toFloat() / rays) * 2f * PI.toFloat() + idx * 0.3f
                    val inner = Offset(
                        center.x + cos(angle) * (currentR * 0.38f),
                        center.y + sin(angle) * (currentR * 0.38f),
                    )
                    val outer = Offset(
                        center.x + cos(angle) * currentR,
                        center.y + sin(angle) * currentR,
                    )
                    drawLine(
                        color = rayColor,
                        start = inner,
                        end = outer,
                        strokeWidth = 2.2f * density,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = burstAlpha * 0.9f),
                        radius = 2.4f * density,
                        center = outer,
                    )
                }
            }

            // 2. Translucent glossy Liquid Glass balloons floating upward
            balloons.forEach { b ->
                val t = (b.startPhase + progress * b.speed) % 1f
                val rx = b.radiusDp * density
                val ry = rx * 1.22f
                val cx = w * b.xFrac + sin((t * 4f + b.startPhase * 6f) * PI).toFloat() * b.swayAmp * density
                val cy = (h + ry * 2f) - t * (h + ry * 4.5f)

                // Curly string below balloon
                val stringPath = Path().apply {
                    moveTo(cx, cy + ry)
                    cubicTo(
                        cx - 10f * density,
                        cy + ry + 20f * density,
                        cx + 10f * density,
                        cy + ry + 42f * density,
                        cx - 4f * density,
                        cy + ry + 62f * density,
                    )
                }
                drawPath(
                    path = stringPath,
                    color = Color.White.copy(alpha = 0.38f),
                    style = Stroke(width = 1.4f * density),
                )

                // Balloon body with soft radial glass sheen
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.65f),
                            b.color.copy(alpha = 0.72f),
                            b.color.copy(alpha = 0.42f),
                        ),
                        center = Offset(cx - rx * 0.28f, cy - ry * 0.30f),
                        radius = ry * 1.35f,
                    ),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.48f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.1f * density),
                )
            }

            // 3. Cascading metallic confetti ribbons
            confetti.forEach { c ->
                val t = (c.startPhase + progress * c.speed) % 1f
                val x = w * c.xFrac + sin((t * 6f + c.startPhase * 8f) * PI).toFloat() * c.driftAmp * density
                val y = -24f * density + t * (h + 48f * density)
                val angle = t * c.spinSpeed + c.startPhase * 360f
                val cw = c.widthDp * density
                val ch = c.heightDp * density * (0.45f + 0.55f * kotlin.math.abs(cos(angle * PI / 180.0).toFloat()))
                rotate(degrees = angle, pivot = Offset(x, y)) {
                    drawRect(
                        color = c.color.copy(alpha = 0.88f),
                        topLeft = Offset(x - cw / 2f, y - ch / 2f),
                        size = Size(cw, ch),
                    )
                }
            }
        }

        // Centerpiece Liquid Glass Birthday Card
        LiquidGlassSurface(
            shape = RoundedCornerShape(30.dp),
            prominence = LiquidGlassProminence.PROMINENT,
            tint = Color(0xFFFFD166),
            enabled = liquidGlassEnabled,
            modifier = Modifier
                .padding(horizontal = 26.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD166).copy(alpha = 0.22f)),
                ) {
                    Text(
                        text = "\uD83C\uDF82",
                        fontSize = 38.sp,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                val heading = if (ownerName.isNotBlank()) {
                    "Happy Birthday, ${ownerName.trim()}!"
                } else {
                    "Happy Birthday!"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Wishing you a joyful day and an unforgettable year ahead filled with health, happiness, and great moments!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(22.dp))

                LiquidGlassDialogButton(
                    label = "\uD83C\uDF89 Celebrate & Continue",
                    primary = true,
                    onClick = onDismiss,
                )
            }
        }
    }
}

/**
 * Compact Home Screen Liquid Glass banner shown when one or more contacts have an unsent
 * Birthday today. Automatically disappears once all wishes for today are sent (or dismissed).
 */
@Composable
fun HomeBirthdayBannerPill(
    todaysBirthdays: List<ContactBirthday>,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    autoSendSms: Boolean = true,
    hasSmsPermission: Boolean = false,
    defaultWishHour: Int = 9,
    defaultWishMinute: Int = 0,
    use24HourClock: Boolean = false,
    onDismissBanner: (() -> Unit)? = null,
) {
    val thisYear = BirthdayEngine.currentYear()
    val pending = todaysBirthdays.filter { !it.isSentInYear(thisYear) }
    if (pending.isEmpty()) return

    val interactionSource = remember { MutableInteractionSource() }
    val firstUnsent = pending.first()

    val label = when {
        pending.size == 1 && autoSendSms && hasSmsPermission && !firstUnsent.phoneNumber.isNullOrBlank() -> {
            val h = firstUnsent.customWishHour ?: defaultWishHour
            val m = firstUnsent.customWishMinute ?: defaultWishMinute
            val timeStr = ScheduledRebootManager.formatScheduleTime(h, m, use24HourClock)
            "\uD83C\uDF82 ${firstUnsent.displayName}'s Birthday · Auto-sends $timeStr"
        }
        pending.size == 1 ->
            "\uD83C\uDF82 ${firstUnsent.displayName}'s Birthday today · Send Wish"
        else ->
            "\uD83C\uDF82 ${pending.size} Birthdays today (${firstUnsent.displayName} & more)"
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = LiquidGlassProminence.REGULAR,
        tint = Color(0xFFFFB74D),
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = interactionSource,
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                start = 14.dp,
                end = if (onDismissBanner != null) 8.dp else 12.dp,
                top = 6.dp,
                bottom = 6.dp,
            ),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                modifier = Modifier.size(16.dp),
            )
            if (onDismissBanner != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss birthday banner",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismissBanner)
                        .padding(2.dp),
                )
            }
        }
    }
}

/**
 * Cohesive Liquid Glass submenu for automatic Birthday SMS scheduling, custom messages,
 * multi-birthday switching, and 1-tap instant sending without leaving Zenith.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SendBirthdayWishDialog(
    contact: ContactBirthday,
    defaultWishHour: Int,
    defaultWishMinute: Int,
    use24HourClock: Boolean,
    liquidGlassEnabled: Boolean,
    onSendSms: (String) -> Unit,
    onSendWhatsApp: (String) -> Unit,
    onShareWish: (String) -> Unit,
    onCallContact: () -> Unit,
    onScheduleWishTime: (hour: Int, minute: Int) -> Unit,
    onClearCustomWishTime: () -> Unit,
    onDismiss: () -> Unit,
    todaysBirthdays: List<ContactBirthday> = emptyList(),
    onSelectBirthdayContact: (ContactBirthday) -> Unit = {},
    autoSendSms: Boolean = true,
    hasSmsPermission: Boolean = false,
    canScheduleExactAlarms: Boolean = true,
    onToggleAutoSendSms: (Boolean) -> Unit = {},
    onRequestSmsPermission: () -> Unit = {},
    onOpenExactAlarmSettings: () -> Unit = {},
    onSaveCustomMessage: (String) -> Unit = {},
) {
    val firstName = contact.displayName.trim().substringBefore(" ").ifEmpty { "friend" }
    val initialMessage = remember(contact.contactId, contact.customWishMessage) {
        BirthdayEngine.resolveWishMessage(contact.displayName, contact.customWishMessage)
    }
    var message by remember(contact.contactId, contact.customWishMessage) {
        mutableStateOf(initialMessage)
    }
    var showTimePicker by remember { mutableStateOf(false) }

    val effectiveHour = contact.customWishHour ?: defaultWishHour
    val effectiveMinute = contact.customWishMinute ?: defaultWishMinute
    val isCustomTime = contact.customWishHour != null && contact.customWishMinute != null
    val formattedTime = ScheduledRebootManager.formatScheduleTime(effectiveHour, effectiveMinute, use24HourClock)
    val sentThisYear = contact.isSentInYear()
    val hasPhone = !contact.phoneNumber.isNullOrBlank()
    val messageModified = message.trim() != initialMessage.trim() && message.isNotBlank()

    val dateSummary = "${BirthdayEngine.formatCountdownBadge(contact.daysUntil)} · ${
        BirthdayEngine.formatMonthDay(contact.month, contact.day)
    }"

    LiquidGlassDialog(
        title = contact.displayName,
        subtitle = "Birthday: $dateSummary",
        icon = Icons.Rounded.Cake,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            if (messageModified) {
                LiquidGlassDialogButton(
                    label = "Save Message",
                    primary = true,
                    onClick = { onSaveCustomMessage(message.trim()) },
                )
            }
            LiquidGlassDialogButton(
                label = "Close",
                onClick = onDismiss,
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Multi-birthday switcher strip when 2+ contacts celebrate today
            if (todaysBirthdays.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    todaysBirthdays.forEach { b ->
                        val isCurrent = b.contactId == contact.contactId
                        val bFirst = b.displayName.trim().substringBefore(" ")
                        val label = if (b.isSentInYear()) "$bFirst ✓" else bFirst
                        FilterChip(
                            selected = isCurrent,
                            onClick = { onSelectBirthdayContact(b) },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }

            // Sent Confirmation Pill
            if (sentThisYear) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF10B981).copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Birthday SMS sent to $firstName this year",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6EE7B7),
                    )
                }
            }

            // Editable Birthday Wish Message (persisted for auto-send!)
            LiquidGlassTextField(
                value = message,
                onValueChange = { message = it },
                label = "Birthday wish message",
                singleLine = false,
            )

            // Quick Tone Presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = { message = BirthdayEngine.defaultBirthdayWishMessage(contact.displayName) },
                    label = { Text("Warm") },
                )
                FilterChip(
                    selected = false,
                    onClick = { message = "Happy Birthday $firstName! \uD83C\uDF82 Hope you have a wonderful day!" },
                    label = { Text("Short") },
                )
                FilterChip(
                    selected = false,
                    onClick = { message = "Happy Birthday $firstName!! \uD83C\uDF89\uD83C\uDF88\uD83C\uDF82 Cheers to an awesome year ahead!" },
                    label = { Text("Festive") },
                )
            }

            // Auto-Send SMS Switch & Permission Guidance
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Send SMS Automatically",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = when {
                                !hasPhone -> "No phone number saved for $firstName"
                                !autoSendSms -> "Off — reminder notification only"
                                !hasSmsPermission -> "Tap below to allow automatic SMS"
                                else -> "Texts $firstName automatically at $formattedTime"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = autoSendSms,
                        onCheckedChange = { enabled ->
                            onToggleAutoSendSms(enabled)
                            if (enabled && !hasSmsPermission) {
                                onRequestSmsPermission()
                            }
                        },
                    )
                }

                if (autoSendSms && hasPhone && !hasSmsPermission) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            .clickable(onClick = onRequestSmsPermission)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = "Grant SMS Permission to Auto-Send",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else if (autoSendSms && hasPhone && hasSmsPermission && !canScheduleExactAlarms) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF59E0B).copy(alpha = 0.18f))
                            .clickable(onClick = onOpenExactAlarmSettings)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Allow Exact Alarms so $formattedTime sends on the dot",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFBBF24),
                        )
                    }
                }
            }

            // Selectable Time to Auto-Send Birthday Wishes (with clean spacing before time badge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f))
                    .clickable { showTimePicker = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (autoSendSms && hasPhone) "Auto-Send Time" else "Wish Reminder Time",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (isCustomTime) "Custom for $firstName (tap to edit)" else "Default schedule (tap to customize)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Balanced 2x2 Instant Action Grid (no orphan buttons!)
            Text(
                text = if (hasSmsPermission && hasPhone) "Send Instant Wish" else "Send Wish Now",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (hasPhone) {
                        BirthdayActionTile(
                            label = if (hasSmsPermission) {
                                if (sentThisYear) "Resend SMS" else "Send SMS Now"
                            } else {
                                "Text / SMS"
                            },
                            icon = if (hasSmsPermission) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Sms,
                            primary = true,
                            onClick = {
                                if (messageModified) onSaveCustomMessage(message.trim())
                                onSendSms(message.trim())
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    BirthdayActionTile(
                        label = "WhatsApp",
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        primary = !hasPhone,
                        onClick = { onSendWhatsApp(message.trim()) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (hasPhone) {
                        BirthdayActionTile(
                            label = "Call",
                            icon = Icons.Rounded.Call,
                            primary = false,
                            onClick = onCallContact,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    BirthdayActionTile(
                        label = "Share",
                        icon = Icons.Rounded.Share,
                        primary = false,
                        onClick = { onShareWish(message.trim()) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = effectiveHour,
            initialMinute = effectiveMinute,
            is24Hour = use24HourClock,
        )
        LiquidGlassDialog(
            title = "Wish Time for $firstName",
            subtitle = if (autoSendSms && hasPhone) {
                "Pick when Zenith should automatically text $firstName"
            } else {
                "Pick when Zenith should remind you to send Birthday wishes"
            },
            icon = Icons.Rounded.Schedule,
            liquidGlassEnabled = liquidGlassEnabled,
            onDismissRequest = { showTimePicker = false },
            actions = {
                if (isCustomTime) {
                    LiquidGlassDialogButton(
                        label = "Use Default",
                        onClick = {
                            onClearCustomWishTime()
                            showTimePicker = false
                        },
                    )
                }
                LiquidGlassDialogButton(
                    label = "Cancel",
                    onClick = { showTimePicker = false },
                )
                LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    onClick = {
                        if (messageModified) onSaveCustomMessage(message.trim())
                        onScheduleWishTime(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    },
                )
            },
        ) {
            TimePicker(
                state = timePickerState,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun BirthdayActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (primary) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                } else {
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Cohesive Liquid Glass Month & Day picker for setting the phone owner's own Birthday.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerBirthdayPickerDialog(
    initialMonth: Int,
    initialDay: Int,
    initialOwnerName: String,
    liquidGlassEnabled: Boolean,
    onSave: (month: Int, day: Int, ownerName: String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedMonth by remember { mutableIntStateOf(if (initialMonth in 1..12) initialMonth else 1) }
    val maxDay = BirthdayEngine.maxDaysInMonth(selectedMonth)
    var selectedDay by remember { mutableIntStateOf(if (initialDay in 1..31) initialDay.coerceAtMost(maxDay) else 1) }
    var ownerName by remember { mutableStateOf(initialOwnerName) }

    LaunchedEffect(selectedMonth) {
        val cap = BirthdayEngine.maxDaysInMonth(selectedMonth)
        if (selectedDay > cap) selectedDay = cap
    }

    LiquidGlassDialog(
        title = "Your Birthday",
        subtitle = "Zenith plays a celebration animation on your first phone unlock after 12:00 AM",
        icon = Icons.Rounded.Cake,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            if (initialMonth in 1..12) {
                LiquidGlassDialogButton(
                    label = "Clear",
                    destructive = true,
                    onClick = onClear,
                )
            }
            LiquidGlassDialogButton(
                label = "Cancel",
                onClick = onDismiss,
            )
            LiquidGlassDialogButton(
                label = "Save",
                primary = true,
                onClick = { onSave(selectedMonth, selectedDay, ownerName.trim()) },
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LiquidGlassTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                label = "Your first name (optional)",
                placeholder = "Shown in Happy Birthday greeting",
            )

            Text(
                text = "Month",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                (1..12).forEach { m ->
                    FilterChip(
                        selected = selectedMonth == m,
                        onClick = { selectedMonth = m },
                        label = { Text(BirthdayEngine.monthName(m)) },
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column {
                    Text(
                        text = "Day of Month",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = BirthdayEngine.formatMonthDay(selectedMonth, selectedDay),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidGlassDialogButton(
                        label = "−",
                        onClick = {
                            selectedDay = if (selectedDay <= 1) maxDay else selectedDay - 1
                        },
                    )
                    Text(
                        text = selectedDay.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.width(28.dp),
                        textAlign = TextAlign.Center,
                    )
                    LiquidGlassDialogButton(
                        label = "+",
                        onClick = {
                            selectedDay = if (selectedDay >= maxDay) 1 else selectedDay + 1
                        },
                    )
                }
            }
        }
    }
}
