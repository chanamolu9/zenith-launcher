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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.service.ScheduledRebootManager
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.springPressScale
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

    val shimmerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "glassRimShimmer",
    )

    val palette = remember {
        listOf(
            Color(0xFFFFD875), // Champagne Gold
            Color(0xFFFF85A8), // Rose Quartz
            Color(0xFF7CC6FF), // Sky Crystal
            Color(0xFFC4A0FF), // Iridescent Lavender
            Color(0xFF66E6F2), // Glass Aqua
            Color(0xFFFFB86C), // Soft Amber
        )
    }

    val bokehOrbs = remember(palette) {
        List(16) { i ->
            BalloonSeed(
                xFrac = ((i * 0.167f + 0.05f) % 0.90f) + 0.05f,
                startPhase = (i * 0.19f) % 1f,
                speed = 0.55f + (i % 4) * 0.16f,
                radiusDp = 18f + (i % 5) * 8f,
                swayAmp = 14f + (i % 3) * 9f,
                color = palette[i % palette.size],
            )
        }
    }

    val confetti = remember(palette) {
        List(64) { i ->
            ConfettiSeed(
                xFrac = ((i * 0.113f + 0.03f) % 0.94f) + 0.03f,
                startPhase = (i * 0.137f) % 1f,
                speed = 0.85f + (i % 5) * 0.30f,
                widthDp = 4.5f + (i % 3) * 2.2f,
                heightDp = 9f + (i % 4) * 2.8f,
                spinSpeed = (if (i % 2 == 0) 1f else -1f) * (220f + (i % 4) * 110f),
                driftAmp = 18f + (i % 4) * 10f,
                color = palette[(i * 2) % palette.size],
            )
        }
    }

    val burstFracs = remember {
        listOf(
            Offset(0.20f, 0.17f),
            Offset(0.80f, 0.21f),
            Offset(0.50f, 0.11f),
            Offset(0.15f, 0.78f),
            Offset(0.85f, 0.76f),
        )
    }

    // Pre-baked radial glow bitmap -> 0 Skia shader allocations per frame at 120Hz!
    val glowBitmap = remember {
        val sz = 128
        val bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val half = sz / 2f
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                half, half, half,
                intArrayOf(
                    android.graphics.Color.argb(255, 255, 255, 255),
                    android.graphics.Color.argb(120, 255, 255, 255),
                    android.graphics.Color.argb(0, 255, 255, 255),
                ),
                floatArrayOf(0f, 0.45f, 1f),
                android.graphics.Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(half, half, half, p)
        bmp.asImageBitmap()
    }
    val glowFilters = remember(palette) { palette.map { androidx.compose.ui.graphics.ColorFilter.tint(it) } }
    val backdropBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xD6080E20),
                Color(0xCC111936),
                Color(0xDE070A16),
            ),
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(backdropBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        // High-quality 120Hz celebration Canvas: zero per-frame Brush/Path allocations!
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Soft aurora atmospheric glows behind the glass card
            val auroraR = (size.minDimension * 0.65f).toInt().coerceAtLeast(1)
            val a1x = (w * 0.25f + sin(progress * 2f * PI).toFloat() * w * 0.08f).toInt()
            val a1y = (h * 0.28f).toInt()
            drawImage(
                image = glowBitmap,
                dstOffset = androidx.compose.ui.unit.IntOffset(a1x - auroraR, a1y - auroraR),
                dstSize = androidx.compose.ui.unit.IntSize(auroraR * 2, auroraR * 2),
                alpha = 0.24f,
                colorFilter = glowFilters[2],
            )
            val a2x = (w * 0.76f - sin(progress * 2f * PI).toFloat() * w * 0.08f).toInt()
            val a2y = (h * 0.68f).toInt()
            drawImage(
                image = glowBitmap,
                dstOffset = androidx.compose.ui.unit.IntOffset(a2x - auroraR, a2y - auroraR),
                dstSize = androidx.compose.ui.unit.IntSize(auroraR * 2, auroraR * 2),
                alpha = 0.22f,
                colorFilter = glowFilters[0],
            )

            // 2. Silky multi-burst fireworks with trailing embers & soft halo
            burstFracs.forEachIndexed { idx, frac ->
                val cx = w * frac.x
                val cy = h * frac.y
                val phase = (sparklePulse + idx * 0.21f) % 1f
                val burstAlpha = (sin(phase * PI).toFloat()).coerceIn(0f, 1f) * 0.78f
                val maxR = (52f + (idx % 3) * 20f) * density
                val easeOut = 1f - (1f - phase) * (1f - phase)
                val currentR = maxR * (0.20f + easeOut * 0.80f)
                val gravityDrop = phase * phase * 18f * density
                val haloR = (currentR * 0.85f).toInt().coerceAtLeast(1)

                drawImage(
                    image = glowBitmap,
                    dstOffset = androidx.compose.ui.unit.IntOffset((cx - haloR).toInt(), (cy + gravityDrop - haloR).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(haloR * 2, haloR * 2),
                    alpha = (burstAlpha * 0.30f).coerceIn(0f, 1f),
                    colorFilter = glowFilters[idx % glowFilters.size],
                )

                val rayColor = palette[idx % palette.size].copy(alpha = burstAlpha)
                val rays = 14
                for (r in 0 until rays) {
                    val angle = (r.toFloat() / rays) * 2f * PI.toFloat() + idx * 0.35f
                    val inner = Offset(
                        cx + cos(angle) * (currentR * 0.42f),
                        cy + sin(angle) * (currentR * 0.42f) + gravityDrop * 0.4f,
                    )
                    val outer = Offset(
                        cx + cos(angle) * currentR,
                        cy + sin(angle) * currentR + gravityDrop,
                    )
                    drawLine(
                        color = rayColor,
                        start = inner,
                        end = outer,
                        strokeWidth = 2.0f * density,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = burstAlpha * 0.95f),
                        radius = 2.3f * density,
                        center = outer,
                    )
                }
            }

            // 3. Floating translucent Liquid Glass bokeh bubbles with crisp specular crescent
            bokehOrbs.forEachIndexed { idx, b ->
                val t = (b.startPhase + progress * b.speed) % 1f
                val r = b.radiusDp * density
                val cx = w * b.xFrac + sin((t * 3.5f + b.startPhase * 6f) * PI).toFloat() * b.swayAmp * density
                val cy = (h + r * 2f) - t * (h + r * 4f)
                val rInt = r.toInt().coerceAtLeast(2)

                // Soft glass body glow
                drawImage(
                    image = glowBitmap,
                    dstOffset = androidx.compose.ui.unit.IntOffset((cx - rInt).toInt(), (cy - rInt).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(rInt * 2, rInt * 2),
                    alpha = 0.34f,
                    colorFilter = glowFilters[idx % glowFilters.size],
                )
                // Optical glass rim ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.36f),
                    radius = r * 0.78f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.15f * density),
                )
                // Upper-left specular meniscus glint
                drawCircle(
                    color = Color.White.copy(alpha = 0.62f),
                    radius = r * 0.16f,
                    center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                )
            }

            // 4. 3D-tumbling pearlescent & metallic confetti ribbons
            confetti.forEach { c ->
                val t = (c.startPhase + progress * c.speed) % 1f
                val x = w * c.xFrac + sin((t * 6f + c.startPhase * 8f) * PI).toFloat() * c.driftAmp * density
                val y = -24f * density + t * (h + 48f * density)
                val angle = t * c.spinSpeed + c.startPhase * 360f
                val flip = kotlin.math.abs(cos(angle * PI / 180.0).toFloat())
                val cw = c.widthDp * density
                val ch = c.heightDp * density * (0.28f + 0.72f * flip)
                val glint = if (flip > 0.88f) Color.White.copy(alpha = 0.92f) else c.color.copy(alpha = 0.88f)
                rotate(degrees = angle, pivot = Offset(x, y)) {
                    drawRoundRect(
                        color = glint,
                        topLeft = Offset(x - cw / 2f, y - ch / 2f),
                        size = Size(cw, ch),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cw * 0.35f, cw * 0.35f),
                    )
                }
            }
        }

        // Ultra-Glassy Iridescent Liquid Glass Centerpiece Card
        val cardShape = remember { RoundedCornerShape(34.dp) }
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
        val titleColor = if (isDark) Color.White else Color(0xFF0E1629)
        val bodyColor = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF28344A)

        LiquidGlassSurface(
            shape = cardShape,
            prominence = LiquidGlassProminence.REGULAR,
            tint = Color(0xFF9AC5FF),
            enabled = liquidGlassEnabled,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                }
                .clip(cardShape)
                .drawWithCache {
                    val outline = cardShape.createOutline(size, layoutDirection, this)
                    val rimStroke = Stroke(width = 1.8.dp.toPx())
                    val iridescentRim = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFFFFE082).copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.92f),
                            Color(0xFF7CC6FF).copy(alpha = 0.80f),
                            Color(0xFFD6B4FF).copy(alpha = 0.82f),
                            Color(0xFFFF9EBB).copy(alpha = 0.78f),
                            Color(0xFFFFE082).copy(alpha = 0.85f),
                        ),
                    )
                    val topGlassSheen = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.24f else 0.46f),
                            Color.White.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.45f,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawOutline(outline = outline, brush = topGlassSheen)
                        rotate(degrees = shimmerAngle, pivot = center) {
                            drawOutline(outline = outline, brush = iridescentRim, style = rimStroke)
                        }
                    }
                },
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
            ) {
                // Shimmering Glass Pill Badge
                LiquidGlassSurface(
                    shape = RoundedCornerShape(999.dp),
                    prominence = LiquidGlassProminence.CLEAR,
                    tint = Color(0xFFFFD875),
                    enabled = liquidGlassEnabled,
                ) {
                    Text(
                        text = "✨ IT'S YOUR SPECIAL DAY ✨",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = if (isDark) Color(0xFFFFE49C) else Color(0xFF8A5A00),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Floating Liquid Glass Crystal Orb Emblem
                LiquidGlassSurface(
                    shape = CircleShape,
                    prominence = LiquidGlassProminence.SUBTLE,
                    tint = Color(0xFFFFD166),
                    enabled = liquidGlassEnabled,
                    modifier = Modifier.size(84.dp),
                ) {
                    Text(
                        text = "\uD83C\uDF82",
                        fontSize = 42.sp,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                val heading = if (ownerName.isNotBlank()) {
                    "Happy Birthday,\n${ownerName.trim()}!"
                } else {
                    "Happy Birthday!"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 29.sp,
                        lineHeight = 35.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = titleColor,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Wishing you a radiant day and an unforgettable year ahead filled with health, joy, and bright moments!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = bodyColor,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(24.dp))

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
    val pending = remember(todaysBirthdays) {
        val thisYear = BirthdayEngine.currentYear()
        todaysBirthdays.filter { !it.isSentInYear(thisYear) }
    }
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
                end = if (onDismissBanner != null) 4.dp else 12.dp,
                top = 4.dp,
                bottom = 4.dp,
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
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismissBanner),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss birthday banner",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.70f),
                        modifier = Modifier.size(15.dp),
                    )
                }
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
    availableMessagingApps: List<com.zenith.launcher.data.BirthdayMessagingApp> = emptyList(),
    defaultChannel: String = BirthdayEngine.CHANNEL_SMS_AUTO,
    onSelectChannel: (String) -> Unit = {},
    onSendViaChannel: (message: String, channelId: String) -> Unit = { msg, ch ->
        if (ch == BirthdayEngine.CHANNEL_SMS_AUTO) onSendSms(msg)
        else if (ch == "com.whatsapp") onSendWhatsApp(msg)
        else onShareWish(msg)
    },
    autoSendSms: Boolean = true,
    hasSmsPermission: Boolean = false,
    canScheduleExactAlarms: Boolean = true,
    onToggleAutoSendSms: (Boolean) -> Unit = {},
    onRequestSmsPermission: () -> Unit = {},
    onOpenExactAlarmSettings: () -> Unit = {},
    onSaveCustomMessage: (String) -> Unit = {},
    onResetSentStatus: () -> Unit = {},
    onMarkSentManually: () -> Unit = {},
) {
    val firstName = contact.displayName.trim().substringBefore(" ").ifEmpty { "friend" }
    val initialMessage = remember(contact.contactId, contact.customWishMessage) {
        BirthdayEngine.resolveWishMessage(
            contactName = contact.displayName,
            customMessage = contact.customWishMessage,
            contactKey = contact.contactId,
        )
    }
    var draftVariantOffset by remember(contact.contactId) { mutableIntStateOf(0) }
    var message by remember(contact.contactId, contact.customWishMessage) {
        mutableStateOf(initialMessage)
    }
    var showTimePicker by remember { mutableStateOf(false) }

    val messagingOptions = remember(availableMessagingApps) {
        if (availableMessagingApps.isNotEmpty()) {
            availableMessagingApps
        } else {
            listOf(
                com.zenith.launcher.data.BirthdayMessagingApp(
                    id = BirthdayEngine.CHANNEL_SMS_AUTO,
                    label = "Messages (SMS)",
                    packageName = null,
                    supportsAutoSend = false,
                ),
                com.zenith.launcher.data.BirthdayMessagingApp(
                    id = "com.whatsapp",
                    label = "WhatsApp",
                    packageName = "com.whatsapp",
                    supportsAutoSend = false,
                ),
            )
        }
    }
    val initialChannel = (contact.preferredChannel ?: defaultChannel).ifBlank { BirthdayEngine.CHANNEL_SMS_AUTO }
    var selectedChannel by remember(contact.contactId, contact.preferredChannel, defaultChannel) {
        mutableStateOf(initialChannel)
    }
    val selectedApp = messagingOptions.firstOrNull { it.id == selectedChannel }
        ?: messagingOptions.first()
    val isSmsAutoSelected = selectedApp.id == BirthdayEngine.CHANNEL_SMS_AUTO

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
            if (!sentThisYear && !isSmsAutoSelected) {
                LiquidGlassDialogButton(
                    label = "Mark Sent",
                    onClick = onMarkSentManually,
                )
            }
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

            // Sent Confirmation Pill with Reset option (lets user re-arm/resend anytime)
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
                    val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Wish marked sent this year",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkSurface) Color(0xFF6EE7B7) else Color(0xFF047857),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val resetInteraction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .springPressScale(resetInteraction, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(
                                interactionSource = resetInteraction,
                                indication = null,
                                onClick = onResetSentStatus,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Editable Birthday Wish Message (persisted for auto-send!)
            LiquidGlassTextField(
                value = message,
                onValueChange = { message = it },
                label = "Birthday wish message",
                singleLine = false,
            )

            // Quick Tone Presets & Fresh Yearly Draft Shuffle
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = {
                        draftVariantOffset += 1
                        message = BirthdayEngine.defaultBirthdayWishMessage(
                            contactName = contact.displayName,
                            contactKey = contact.contactId,
                            variantOffset = draftVariantOffset,
                        )
                    },
                    label = { Text("Fresh Draft ↻") },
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

            // Selectable Messaging App Picker (dynamically populated from installed apps)
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Messaging App",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    messagingOptions.forEach { app ->
                        val isSelected = app.id == selectedApp.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedChannel = app.id
                                onSelectChannel(app.id)
                            },
                            label = { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
                Text(
                    text = if (isSmsAutoSelected) {
                        "SMS (Auto) sends silently via your carrier at $formattedTime and only marks Sent ✓ after carrier confirmation."
                    } else {
                        "Android restricts silent sending in ${selectedApp.label}: at $formattedTime Zenith alerts you to open ${selectedApp.label} pre-filled for 1-tap Send."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Auto-Send SMS Switch & Permission Guidance (shown when SMS Auto is selected)
            if (isSmsAutoSelected) {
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
                        val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF59E0B).copy(alpha = if (isDarkSurface) 0.18f else 0.14f))
                                .clickable(onClick = onOpenExactAlarmSettings)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "Allow Exact Alarms so $formattedTime sends on the dot",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkSurface) Color(0xFFFBBF24) else Color(0xFFB45309),
                            )
                        }
                    }
                }
            }

            // Selectable Time to Auto-Send / Remind Birthday Wishes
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
                        text = if (isSmsAutoSelected && autoSendSms && hasPhone) "Auto-Send Time" else "Wish Reminder Time",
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

            // Primary Send button using the selected messaging app + quick Call & Other Apps
            Text(
                text = "Send Wish Now",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val primaryLabel = when {
                    isSmsAutoSelected && hasPhone && hasSmsPermission ->
                        if (sentThisYear) "Resend SMS" else "Send SMS Now"
                    isSmsAutoSelected -> "Send via SMS"
                    else -> "Send via ${selectedApp.label}"
                }
                BirthdayActionTile(
                    label = primaryLabel,
                    icon = if (isSmsAutoSelected) Icons.AutoMirrored.Rounded.Send else Icons.AutoMirrored.Rounded.Chat,
                    primary = true,
                    onClick = {
                        if (messageModified) onSaveCustomMessage(message.trim())
                        onSendViaChannel(message.trim(), selectedApp.id)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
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
                        label = "Other Apps…",
                        icon = Icons.Rounded.Share,
                        primary = false,
                        onClick = {
                            if (messageModified) onSaveCustomMessage(message.trim())
                            onShareWish(message.trim())
                        },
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
    var selectedMonth by remember(initialMonth) { mutableIntStateOf(if (initialMonth in 1..12) initialMonth else 1) }
    val maxDay = BirthdayEngine.maxDaysInMonth(selectedMonth)
    var selectedDay by remember(initialMonth, initialDay) {
        mutableIntStateOf(if (initialDay in 1..31) initialDay.coerceAtMost(maxDay) else 1)
    }
    var ownerName by remember(initialOwnerName) { mutableStateOf(initialOwnerName) }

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

/**
 * Compact Liquid Glass snooze duration picker launched from the Birthday notification's
 * "Snooze" button, letting the user pick 10, 20, 30, 45, or 60 minutes in 1 tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BirthdaySnoozePickerDialog(
    contactName: String,
    liquidGlassEnabled: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onOpenWishNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    LiquidGlassDialog(
        title = "Snooze Birthday Reminder",
        subtitle = "Remind me again to wish $contactName in:",
        icon = Icons.Rounded.Cake,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            LiquidGlassDialogButton(
                label = "Send Now",
                onClick = onOpenWishNow,
            )
            LiquidGlassDialogButton(
                label = "Cancel",
                onClick = onDismiss,
            )
        },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            com.zenith.launcher.service.BirthdayReminderManager.SNOOZE_PRESET_MINUTES.forEach { mins ->
                val label = if (mins == 60) "60 min (1 hr)" else "$mins min"
                LiquidGlassDialogButton(
                    label = label,
                    primary = mins == 30,
                    onClick = { onSelectMinutes(mins) },
                )
            }
        }
    }
}
