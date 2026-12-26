package com.zenith.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.util.BirthdayEngine

/**
 * First-install / post-upgrade welcome dialog capturing the phone owner's
 * First Name, Last Name, and Date of Birth once during setup without spoiling
 * the Birthday Celebration surprise (and pre-filling Hydration DOB/age).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeOnboardingDialog(
    liquidGlassEnabled: Boolean,
    onComplete: (name: String, month: Int, day: Int, birthYear: Int) -> Unit,
    onSkip: () -> Unit,
    initialName: String = "",
    initialMonth: Int = 1,
    initialDay: Int = 1,
    initialBirthYear: Int = 0,
) {
    val nameParts = remember(initialName) {
        val trimmed = initialName.trim()
        if (trimmed.isEmpty()) {
            "" to ""
        } else {
            val idx = trimmed.indexOf(' ')
            if (idx < 0) trimmed to "" else trimmed.substring(0, idx).trim() to trimmed.substring(idx + 1).trim()
        }
    }
    var firstName by remember(initialName) { mutableStateOf(nameParts.first) }
    var lastName by remember(initialName) { mutableStateOf(nameParts.second) }
    var selectedMonth by remember(initialMonth) {
        mutableIntStateOf(initialMonth.takeIf { it in 1..12 } ?: 1)
    }
    val maxDay = BirthdayEngine.maxDaysInMonth(selectedMonth)
    var selectedDay by remember(initialDay) {
        mutableIntStateOf(initialDay.takeIf { it in 1..31 } ?: 1)
    }
    var birthYearInput by remember(initialBirthYear) {
        mutableStateOf(if (initialBirthYear in 1905..2025) initialBirthYear.toString() else "")
    }

    LaunchedEffect(selectedMonth) {
        val cap = BirthdayEngine.maxDaysInMonth(selectedMonth)
        if (selectedDay > cap) selectedDay = cap
    }

    LiquidGlassDialog(
        title = "Welcome to Zenith",
        subtitle = "Enter your name and date of birth to personalize your Zenith experience and smart health insights.",
        icon = Icons.Rounded.AutoAwesome,
        liquidGlassEnabled = liquidGlassEnabled,
        showCloseButton = false,
        onDismissRequest = onSkip,
        actions = {
            LiquidGlassDialogButton(
                label = "Skip for now",
                onClick = onSkip,
            )
            LiquidGlassDialogButton(
                label = "Get Started",
                primary = true,
                onClick = {
                    val fullName = listOf(firstName.trim(), lastName.trim())
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                    val parsedYear = birthYearInput.trim().toIntOrNull()?.takeIf { it in 1905..2025 } ?: 0
                    onComplete(fullName, selectedMonth, selectedDay, parsedYear)
                },
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LiquidGlassTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = "First Name",
                    placeholder = "e.g. Alex",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.weight(1f),
                )
                LiquidGlassTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = "Last Name",
                    placeholder = "e.g. Morgan",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = "Date of Birth — Month",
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
                        text = "Date of Birth — Day",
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

            LiquidGlassTextField(
                value = birthYearInput,
                onValueChange = { next -> birthYearInput = next.filter { it.isDigit() }.take(4) },
                label = "Birth Year",
                placeholder = "e.g. 1995",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            Text(
                text = "Stored 100% locally on your phone — never uploaded anywhere.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
