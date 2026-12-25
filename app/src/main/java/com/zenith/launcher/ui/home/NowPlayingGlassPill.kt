package com.zenith.launcher.ui.home

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.service.ZenithNotificationListenerService
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.util.ZenithUxMath
import kotlinx.coroutines.delay

/**
 * One UI 7 / Dynamic Island-inspired Live Now Playing Liquid Glass Pill:
 * - Compact mode: Album art orb, title/artist, live animated equalizer bars, Play/Pause, progress hairline
 * - Tap pill to morph smoothly into Expanded mode with scrubber slider, Prev/Play/Next & Open App button
 */
@Composable
fun NowPlayingGlassPill(
    media: MediaPlaybackState,
    liquidGlassEnabled: Boolean,
    onOpenMediaApp: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var progress by remember(media.title, media.positionMs, media.durationMs, media.isPlaying) {
        mutableFloatStateOf(
            ZenithUxMath.computePlaybackProgress(
                positionMs = media.positionMs,
                durationMs = media.durationMs,
                updatedAtMs = media.positionUpdatedAtMs,
                nowMs = SystemClock.elapsedRealtime(),
                isPlaying = media.isPlaying,
            )
        )
    }

    LaunchedEffect(media.isPlaying, media.durationMs, media.positionMs, media.positionUpdatedAtMs) {
        if (!media.isPlaying || media.durationMs <= 0L) return@LaunchedEffect
        while (true) {
            progress = ZenithUxMath.computePlaybackProgress(
                positionMs = media.positionMs,
                durationMs = media.durationMs,
                updatedAtMs = media.positionUpdatedAtMs,
                nowMs = SystemClock.elapsedRealtime(),
                isPlaying = true,
            )
            delay(500L)
        }
    }

    val shape = RoundedCornerShape(if (expanded) 26.dp else 999.dp)
    val interactionSource = remember { MutableInteractionSource() }

    LiquidGlassSurface(
        shape = shape,
        prominence = LiquidGlassProminence.REGULAR,
        tint = if (media.isPlaying) MaterialTheme.colorScheme.primary else null,
        enabled = liquidGlassEnabled,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            .clip(shape)
            .reactiveGlassTouch(
                pressedScale = 0.98f,
                glowColor = MaterialTheme.colorScheme.primary,
                glowAlpha = 0.20f,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { expanded = !expanded },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = if (expanded) 10.dp else 5.dp, bottom = if (expanded) 6.dp else 5.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (expanded) 42.dp else 32.dp)
                        .clip(if (expanded) RoundedCornerShape(12.dp) else CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                ) {
                    if (media.albumArt != null) {
                        Image(
                            bitmap = media.albumArt,
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = "Now Playing",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (expanded) 22.dp else 17.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.96f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (media.artist.isNotEmpty()) {
                        Text(
                            text = media.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (media.isPlaying) {
                    LiveEqualizerBars(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }

                if (!expanded) {
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (media.isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse player" else "Expand player",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Expanded Dynamic Pill Controls (scrubber + full transport + open app)
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    if (media.durationMs > 0L) {
                        Slider(
                            value = progress,
                            onValueChange = { progress = it },
                            onValueChangeFinished = {
                                ZenithNotificationListenerService.seekTo((progress * media.durationMs).toLong())
                            },
                            modifier = Modifier.height(26.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    ) {
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .reactiveGlassTouch(pressedScale = 0.90f, glowColor = Color.White)
                                .clickable(onClick = onTogglePlayPause),
                        ) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (media.isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(onClick = onNext) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
                        }
                        IconButton(onClick = onOpenMediaApp) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open media app")
                        }
                    }
                }
            }

            // Hairline progress bar in compact mode when duration is known
            if (!expanded && media.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveEqualizerBars(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eqBars")
    val h1 by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq1",
    )
    val h2 by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq2",
    )
    val h3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
        label = "eq3",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.height(14.dp),
    ) {
        listOf(h1, h2, h3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * frac).dp.coerceAtLeast(3.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}
