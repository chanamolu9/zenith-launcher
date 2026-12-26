package com.zenith.launcher.ui.setup

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.theme.ZenithShapes
import com.zenith.launcher.util.BirthdayEngine
import kotlinx.coroutines.launch

/** Visual palette matching Zenith's isometric glass setup aesthetic with AA contrast in both Dark & Light. */
enum class SetupAccent(
    val start: Color,
    val end: Color,
    val lightStart: Color,
    val lightEnd: Color,
) {
    CYAN_BLUE(
        start = Color(0xFF7BE0FF),
        end = Color(0xFF3E8BFF),
        lightStart = Color(0xFF0369A1),
        lightEnd = Color(0xFF1D4ED8),
    ),
    LAVENDER_BLUE(
        start = Color(0xFFD5B8FF),
        end = Color(0xFF6B8EFF),
        lightStart = Color(0xFF5B21B6),
        lightEnd = Color(0xFF1D4ED8),
    ),
    ELECTRIC_BLUE(
        start = Color(0xFF5FA8FF),
        end = Color(0xFF3B66FF),
        lightStart = Color(0xFF1E40AF),
        lightEnd = Color(0xFF1D4ED8),
    );

    fun headlineColors(isDark: Boolean): List<Color> =
        if (isDark) listOf(start, end) else listOf(lightStart, lightEnd)
}

data class SetupStepSpec(
    val id: String,
    val title: String,
    val description: String,
    val accent: SetupAccent,
    @DrawableRes val heroResId: Int? = null,
    val isEnabled: Boolean = false,
    val primaryLabel: String = "Continue",
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val isProfileStep: Boolean = false,
)

/**
 * Full-screen swipeable setup walkthrough matching the AMOLED + isometric frosted-glass
 * hero design with gradient headline, concise description, Enabled ✓ upgrade state, and
 * glowing pill CTA button anchored at the bottom. Never resets existing user preferences.
 */
@Composable
fun SetupWalkthroughOverlay(
    steps: List<SetupStepSpec>,
    initialName: String = "",
    initialMonth: Int = 1,
    initialDay: Int = 1,
    initialBirthYear: Int = 0,
    isUpgradeWalkthrough: Boolean = false,
    onSaveProfile: (name: String, month: Int, day: Int, birthYear: Int) -> Unit,
    onComplete: () -> Unit,
    onSkip: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { steps.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val canvasBg = if (isDark) Color.Black else MaterialTheme.colorScheme.background
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val focusManager = LocalFocusManager.current

    val nameParts = remember(initialName) {
        val trimmed = initialName.trim()
        if (trimmed.isEmpty()) "" to "" else {
            val idx = trimmed.indexOf(' ')
            if (idx < 0) trimmed to "" else trimmed.substring(0, idx).trim() to trimmed.substring(idx + 1).trim()
        }
    }
    var firstName by remember(initialName) { mutableStateOf(nameParts.first) }
    var lastName by remember(initialName) { mutableStateOf(nameParts.second) }
    var selectedMonth by remember(initialMonth) { mutableIntStateOf(initialMonth.takeIf { it in 1..12 } ?: 1) }
    var selectedDay by remember(initialDay) { mutableIntStateOf(initialDay.takeIf { it in 1..31 } ?: 1) }
    var birthYearInput by remember(initialBirthYear) {
        mutableStateOf(if (initialBirthYear in 1905..2025) initialBirthYear.toString() else "")
    }
    var dobEdited by remember { mutableStateOf(false) }
    LaunchedEffect(selectedMonth) {
        val cap = BirthdayEngine.maxDaysInMonth(selectedMonth)
        if (selectedDay > cap) selectedDay = cap
    }

    fun persistProfileDraft() {
        val fullName = listOf(firstName.trim(), lastName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val parsedYear = birthYearInput.trim().toIntOrNull()?.takeIf { it in 1905..2025 } ?: 0
        if (fullName.isNotBlank() || parsedYear > 0 || dobEdited) {
            onSaveProfile(fullName, selectedMonth, selectedDay, parsedYear)
        }
    }

    Surface(
        color = canvasBg,
        contentColor = if (isDark) Color.White else MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Top bar: status hint + Done (when typing) + Skip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                if (isUpgradeWalkthrough) {
                    Text(
                        text = "Your settings are preserved",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) Color.White.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (imeVisible) {
                        TextButton(onClick = { focusManager.clearFocus() }) {
                            Text(
                                text = "Done",
                                fontWeight = FontWeight.SemiBold,
                                color = steps[pagerState.currentPage].accent.start,
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            persistProfileDraft()
                            onSkip()
                        },
                    ) {
                        Text(
                            text = "Skip",
                            color = if (isDark) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !imeVisible,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                val step = steps[page]
                IsometricSetupPage(
                    step = step,
                    isDark = isDark,
                    imeVisible = imeVisible,
                    firstName = firstName,
                    lastName = lastName,
                    selectedMonth = selectedMonth,
                    selectedDay = selectedDay,
                    birthYearInput = birthYearInput,
                    onFirstNameChange = { firstName = it },
                    onLastNameChange = { lastName = it },
                    onMonthChange = {
                        dobEdited = true
                        selectedMonth = it
                    },
                    onDayChange = {
                        dobEdited = true
                        selectedDay = it
                    },
                    onBirthYearChange = {
                        dobEdited = true
                        birthYearInput = it
                    },
                    onClearFocus = { focusManager.clearFocus() },
                )
            }

            // Hide page dots & bottom CTA while typing so every input stays completely visible above the keyboard.
            AnimatedVisibility(
                visible = !imeVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Page Dots
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                    ) {
                        repeat(steps.size) { idx ->
                            val active = pagerState.currentPage == idx
                            val dotColor by animateColorAsState(
                                targetValue = when {
                                    active -> steps[idx].accent.start
                                    isDark -> Color.White.copy(alpha = 0.24f)
                                    else -> Color.Black.copy(alpha = 0.18f)
                                },
                                label = "setupDot_$idx",
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .height(6.dp)
                                    .width(if (active) 20.dp else 6.dp)
                                    .clip(ZenithShapes.Pill)
                                    .background(dotColor),
                            )
                        }
                    }

                    val currentStep = steps[pagerState.currentPage]
                    val isLastPage = pagerState.currentPage == steps.lastIndex

                    // Minimal Glowing Pill CTA anchored at the bottom
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                    ) {
                        if (currentStep.actionLabel != null && currentStep.onAction != null && !currentStep.isEnabled) {
                            GlowingPillButton(
                                label = currentStep.actionLabel,
                                accent = currentStep.accent,
                                isDark = isDark,
                                onClick = currentStep.onAction,
                            )
                            TextButton(
                                onClick = {
                                    if (currentStep.isProfileStep) persistProfileDraft()
                                    if (isLastPage) {
                                        persistProfileDraft()
                                        onComplete()
                                    } else {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                },
                            ) {
                                Text(
                                    text = if (isLastPage) "Finish" else "Next",
                                    color = if (isDark) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            GlowingPillButton(
                                label = if (isLastPage) "Done" else currentStep.primaryLabel,
                                accent = currentStep.accent,
                                isDark = isDark,
                                onClick = {
                                    if (currentStep.isProfileStep) persistProfileDraft()
                                    if (isLastPage) {
                                        persistProfileDraft()
                                        onComplete()
                                    } else {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IsometricSetupPage(
    step: SetupStepSpec,
    isDark: Boolean,
    imeVisible: Boolean,
    firstName: String,
    lastName: String,
    selectedMonth: Int,
    selectedDay: Int,
    birthYearInput: String,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onMonthChange: (Int) -> Unit,
    onDayChange: (Int) -> Unit,
    onBirthYearChange: (String) -> Unit,
    onClearFocus: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp),
    ) {
        // Collapse hero illustration while typing on the profile step so text fields stay right above the keyboard.
        AnimatedVisibility(
            visible = !(step.isProfileStep && imeVisible),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (step.isProfileStep) {
                            Modifier.height(190.dp)
                        } else {
                            Modifier.aspectRatio(1.08f)
                        },
                    )
                    .padding(vertical = 4.dp),
            ) {
            if (step.heroResId != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (isDark) Color.Transparent else Color.Black)
                        .then(
                            if (!isDark) {
                                Modifier.border(
                                    width = 1.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(step.accent.start.copy(alpha = 0.45f), Color.White.copy(alpha = 0.14f)),
                                    ),
                                    shape = RoundedCornerShape(28.dp),
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Image(
                        painter = painterResource(id = step.heroResId),
                        contentDescription = step.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                IsometricGlassFallbackArt(
                    accent = step.accent,
                    modifier = Modifier.fillMaxSize(0.88f),
                )
            }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (step.isEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .clip(ZenithShapes.Pill)
                    .background(Color(0xFF10B981).copy(alpha = if (isDark) 0.18f else 0.14f))
                    .border(1.dp, Color(0xFF34D399).copy(alpha = 0.50f), ZenithShapes.Pill)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Already Enabled",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                )
            }
        }

        // Gradient Headline matching the reference image (AA contrast in both Dark & Light themes)
        Text(
            text = step.title,
            style = TextStyle(
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.6).sp,
                brush = Brush.horizontalGradient(step.accent.headlineColors(isDark)),
            ),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = step.description,
            style = MaterialTheme.typography.bodyLarge.copy(
                lineHeight = 24.sp,
            ),
            color = if (isDark) Color.White.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (step.isProfileStep) {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LiquidGlassTextField(
                    value = firstName,
                    onValueChange = onFirstNameChange,
                    label = "First name",
                    placeholder = "Alex",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassTextField(
                    value = lastName,
                    onValueChange = onLastNameChange,
                    label = "Last name",
                    placeholder = "Optional",
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onClearFocus() }),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                months.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedMonth == idx + 1,
                        onClick = { onMonthChange(idx + 1) },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LiquidGlassTextField(
                    value = selectedDay.toString(),
                    onValueChange = { raw ->
                        val v = raw.filter { it.isDigit() }.toIntOrNull()
                        if (v != null && v in 1..BirthdayEngine.maxDaysInMonth(selectedMonth)) {
                            onDayChange(v)
                        }
                    },
                    label = "Day",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassTextField(
                    value = birthYearInput,
                    onValueChange = { onBirthYearChange(it.filter { ch -> ch.isDigit() }.take(4)) },
                    label = "Year (optional)",
                    placeholder = "1995",
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onClearFocus() }),
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Reusable just-in-time feature setup dialog shown when enabling a feature that needs
 * permission or configuration, reusing the exact isometric AMOLED aesthetic.
 */
@Composable
fun FeatureSetupDialog(
    spec: SetupStepSpec,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            color = if (isDark) Color(0xFF05070C) else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(spec.accent.start.copy(alpha = 0.55f), Color.White.copy(alpha = 0.10f)),
                    ),
                    shape = RoundedCornerShape(28.dp),
                ),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(180.dp),
                ) {
                    if (spec.heroResId != null) {
                        Image(
                            painter = painterResource(id = spec.heroResId),
                            contentDescription = spec.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        IsometricGlassFallbackArt(accent = spec.accent, modifier = Modifier.fillMaxSize())
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = spec.title,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        brush = Brush.horizontalGradient(spec.accent.headlineColors(isDark)),
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = spec.description,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDark) Color.White.copy(alpha = 0.84f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(20.dp))
                GlowingPillButton(
                    label = spec.actionLabel ?: spec.primaryLabel,
                    accent = spec.accent,
                    isDark = isDark,
                    onClick = onConfirm,
                )
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Not Now",
                        color = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlowingPillButton(
    label: String,
    accent: SetupAccent,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .widthIn(min = 168.dp)
            .height(48.dp)
            .springPressScale(interaction, pressedScale = 0.95f)
            .clip(ZenithShapes.Pill)
            .background(if (isDark) Color.White.copy(alpha = 0.04f) else accent.end.copy(alpha = 0.10f))
            .border(
                width = 1.2.dp,
                brush = Brush.horizontalGradient(
                    listOf(accent.start.copy(alpha = 0.85f), accent.end.copy(alpha = 0.72f)),
                ),
                shape = ZenithShapes.Pill,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 28.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = if (isDark) Color.White else MaterialTheme.colorScheme.onBackground,
        )
    }
}

/** Crisp geometric isometric glass fallback used whenever a hero bitmap isn't supplied. */
@Composable
private fun IsometricGlassFallbackArt(
    accent: SetupAccent,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        val r = size.minDimension * 0.34f

        // Base translucent isometric platform
        val base = Path().apply {
            moveTo(cx, cy + r * 0.25f)
            lineTo(cx + r * 1.05f, cy + r * 0.70f)
            lineTo(cx, cy + r * 1.15f)
            lineTo(cx - r * 1.05f, cy + r * 0.70f)
            close()
        }
        drawPath(
            path = base,
            brush = Brush.verticalGradient(
                listOf(accent.end.copy(alpha = 0.26f), accent.start.copy(alpha = 0.08f)),
            ),
        )
        drawPath(
            path = base,
            color = Color.White.copy(alpha = 0.48f),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
        )

        // Floating glass sparkle prism above the platform
        val prism = Path().apply {
            moveTo(cx, cy - r * 0.92f)
            lineTo(cx + r * 0.58f, cy - r * 0.12f)
            lineTo(cx, cy + r * 0.46f)
            lineTo(cx - r * 0.58f, cy - r * 0.12f)
            close()
        }
        drawPath(
            path = prism,
            brush = Brush.linearGradient(
                colors = listOf(accent.start.copy(alpha = 0.85f), accent.end.copy(alpha = 0.55f), Color.White.copy(alpha = 0.35f)),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r * 0.5f),
            ),
        )
        drawPath(
            path = prism,
            color = Color.White.copy(alpha = 0.78f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = r * 0.10f,
            center = Offset(cx, cy - r * 0.18f),
        )
    }
}
