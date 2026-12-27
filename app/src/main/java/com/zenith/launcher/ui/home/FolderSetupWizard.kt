package com.zenith.launcher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FolderAppearance
import com.zenith.launcher.model.FolderGlassTier
import com.zenith.launcher.model.FolderShape
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.ui.setup.SetupAccent
import com.zenith.launcher.ui.theme.ZenithShapes
import com.zenith.launcher.util.HomeGridPlacementEngine
import com.zenith.launcher.util.LoadedAppIcon

private val FolderTintPalette = listOf<Int?>(
    null, // Default theme glass
    0xFF38BDF8.toInt(), // Ice Blue
    0xFF818CF8.toInt(), // Indigo
    0xFF34D399.toInt(), // Emerald
    0xFFFBBF24.toInt(), // Amber
    0xFFF472B6.toInt(), // Rose
)

/**
 * Guided 3-step Folder Setup Wizard (matching Zenith's v3.0.13 setup walkthrough aesthetic):
 * Step 0: Apps & Order  — live preview, auto-suggested editable name, app picker + reorder controls
 * Step 1: Style & Material — OnePlus-style layouts, ZenithShapes silhouette, single-layer glass tier, tint, toggles
 * Step 2: Placement & Review — Main Home vs App Pages, tap-behavior summary, single atomic save
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderSetupWizard(
    title: String,
    initialName: String,
    initialSelectedKeys: List<String>,
    initialOnHomePage: Boolean,
    initialAppearance: FolderAppearance = FolderAppearance(),
    isEditing: Boolean = false,
    liquidGlassEnabled: Boolean = true,
    allVisibleApps: List<AppInfo>,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onSave: (name: String, selectedKeys: List<String>, onHomePage: Boolean, appearance: FolderAppearance) -> Unit,
    onDismiss: () -> Unit,
    gridColumns: Int = 4,
    homeRows: Int = 6,
    secondaryRows: Int = 6,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val sessionKey = listOf(isEditing, initialName, initialSelectedKeys, initialAppearance, initialOnHomePage)
    var step by remember(sessionKey) { mutableIntStateOf(0) }
    var folderName by remember(sessionKey) { mutableStateOf(initialName) }
    var search by remember(sessionKey) { mutableStateOf("") }
    var searchFocused by remember(sessionKey) { mutableStateOf(false) }
    val compactSearch = step == 0 && searchFocused
    var selectedOrder by remember(sessionKey) { mutableStateOf(initialSelectedKeys.distinct()) }
    var onHomePage by remember(sessionKey) { mutableStateOf(initialOnHomePage) }
    var appearance by remember(sessionKey) { mutableStateOf(initialAppearance) }

    BackHandler(enabled = step > 0) { step -= 1 }

    val appsByKey = remember(allVisibleApps) { allVisibleApps.associateBy { it.componentKey } }
    val selectedApps = remember(selectedOrder, appsByKey) {
        selectedOrder.mapNotNull { appsByKey[it] }
    }
    val previewFolder = remember(folderName, selectedApps, onHomePage, appearance) {
        ResolvedFolder(
            id = "preview",
            name = folderName.trim().ifEmpty { "My Folder" },
            apps = selectedApps,
            onHomePage = onHomePage,
            appearance = appearance,
        )
    }

    fun sizeLabel(style: FolderStyle): String {
        val rows = if (onHomePage) homeRows else secondaryRows
        val (spanX, spanY) = HomeGridPlacementEngine.folderSpan(style, selectedApps.size, gridColumns, rows)
        return "$spanX×$spanY"
    }

    val effectiveName = folderName.trim().ifEmpty {
        if (selectedApps.isNotEmpty()) "Folder" else ""
    }
    val canAdvanceFromApps = selectedOrder.isNotEmpty()
    val canSave = effectiveName.isNotEmpty() && selectedOrder.isNotEmpty()

    val stepTitle = when (step) {
        0 -> "Apps & Order"
        1 -> "Style & Material"
        else -> "Placement & Review"
    }
    val stepSubtitle = when (step) {
        0 -> if (isEditing) "Reorder apps or update who's inside" else "Pick apps and order your featured slots"
        1 -> "Choose OnePlus-style layout, glass tier, and tap mode"
        else -> "Confirm home placement and launch behavior"
    }

    val wizardActions: @Composable RowScope.() -> Unit = {
        if (step > 0) {
            LiquidGlassDialogButton(
                label = "Back",
                onClick = { step -= 1 },
            )
        } else {
            LiquidGlassDialogButton(
                label = "Cancel",
                onClick = onDismiss,
            )
        }
        if (step < 2) {
            LiquidGlassDialogButton(
                label = "Next",
                primary = true,
                enabled = if (step == 0) canAdvanceFromApps else true,
                onClick = { step += 1 },
            )
        } else {
            LiquidGlassDialogButton(
                label = if (isEditing) "Save Folder" else "Create (${selectedOrder.size})",
                primary = true,
                enabled = canSave,
                onClick = {
                    onSave(
                        effectiveName,
                        selectedOrder,
                        onHomePage,
                        if (appearance.style.isExpanded) appearance else appearance.copy(directLaunchEnabled = false),
                    )
                },
            )
        }
    }

    LiquidGlassDialog(
        title = title,
        subtitle = "Step ${step + 1} of 3 · $stepTitle — $stepSubtitle",
        icon = Icons.Rounded.Folder,
        liquidGlassEnabled = liquidGlassEnabled,
        scrollableBody = false,
        onDismissRequest = onDismiss,
        compact = compactSearch,
        actions = if (compactSearch) null else wizardActions,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val showPreview = !compactSearch && (step != 0 || maxHeight >= 330.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folder_setup_wizard"),
            ) {
                if (!compactSearch) {
                    // Setup-walkthrough style step dots bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val accentColors = SetupAccent.CYAN_BLUE.headlineColors(isDark)
                        repeat(3) { idx ->
                            val active = idx == step
                            val done = idx < step
                            Box(
                                modifier = Modifier
                                    .weight(if (active) 2f else 1f)
                                    .height(5.dp)
                                    .clip(ZenithShapes.Pill)
                                    .then(
                                        if (active || done) {
                                            Modifier.background(Brush.horizontalGradient(accentColors))
                                        } else {
                                            Modifier.background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f))
                                        },
                                    )
                                    .clickable(enabled = idx <= step || canAdvanceFromApps) { step = idx },
                            )
                        }
                    }
                }

                if (showPreview) {
                    // Live folder preview stage (flat tonal container — NO nested glass-on-glass)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ZenithShapes.CardCompact)
                            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDark) 0.06f else 0.05f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                                ZenithShapes.CardCompact,
                            )
                            .padding(vertical = 10.dp, horizontal = 12.dp),
                    ) {
                        FolderPreviewStage(
                            folder = previewFolder,
                            liquidGlassEnabled = liquidGlassEnabled,
                            loadAppIcon = loadAppIcon,
                        )
                    }
                }

                AnimatedContent(
                    targetState = step,
                    modifier = Modifier.then(
                        if (compactSearch) Modifier.weight(1f, fill = false) else Modifier,
                    ),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "folder_wizard_step",
                ) { currentStep ->
                    when (currentStep) {
                        0 -> WizardAppsStep(
                            folderName = folderName,
                            onFolderNameChange = { folderName = it },
                            search = search,
                            onSearchChange = { search = it },
                            compactSearch = compactSearch,
                            onSearchFocusChanged = { searchFocused = it },
                            allVisibleApps = allVisibleApps,
                            initialSelectedKeys = initialSelectedKeys,
                            selectedOrder = selectedOrder,
                            appsByKey = appsByKey,
                            loadAppIcon = loadAppIcon,
                            onToggleKey = { key ->
                                selectedOrder = if (key in selectedOrder) {
                                    selectedOrder - key
                                } else {
                                    selectedOrder + key
                                }
                            },
                            onMoveSelected = { key, delta ->
                                val idx = selectedOrder.indexOf(key)
                                if (idx >= 0) {
                                    val target = (idx + delta).coerceIn(0, selectedOrder.lastIndex)
                                    if (target != idx) {
                                        val copy = selectedOrder.toMutableList()
                                        val moved = copy.removeAt(idx)
                                        copy.add(target, moved)
                                        selectedOrder = copy
                                    }
                                }
                            },
                        )
                        1 -> WizardStyleStep(
                            appearance = appearance,
                            onAppearanceChange = { appearance = it },
                            sizeLabel = ::sizeLabel,
                        )
                        else -> WizardReviewStep(
                            folderName = effectiveName,
                            appCount = selectedOrder.size,
                            onHomePage = onHomePage,
                            onHomePageChange = { onHomePage = it },
                            appearance = appearance,
                            sizeLabel = sizeLabel(appearance.style),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPreviewStage(
    folder: ResolvedFolder,
    liquidGlassEnabled: Boolean,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
) {
    val style = folder.appearance.style
    if (style.isExpanded) {
        ExpandedFolderTile(
            folder = folder,
            liquidGlassEnabled = liquidGlassEnabled,
            loadAppIcon = loadAppIcon,
            unreadCount = 2,
            onOpenFolder = {},
            onAppClick = { _, _ -> },
            modifier = Modifier
                .width(if (style == FolderStyle.HORIZONTAL_PILL) 210.dp else 156.dp)
                .height(if (style == FolderStyle.HORIZONTAL_PILL) 82.dp else 148.dp),
        )
    } else {
        HomeGridFolderItem(
            folder = folder,
            liquidGlassEnabled = liquidGlassEnabled,
            glassIconStyle = GlassIconStyle.STANDARD,
            compact = false,
            loadAppIcon = loadAppIcon,
            onClick = {},
            onLongClick = {},
            enableLongClick = false,
            unreadCount = 2,
            modifier = Modifier.width(86.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardAppsStep(
    folderName: String,
    onFolderNameChange: (String) -> Unit,
    search: String,
    onSearchChange: (String) -> Unit,
    compactSearch: Boolean,
    onSearchFocusChanged: (Boolean) -> Unit,
    allVisibleApps: List<AppInfo>,
    initialSelectedKeys: List<String>,
    selectedOrder: List<String>,
    appsByKey: Map<String, AppInfo>,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onToggleKey: (String) -> Unit,
    onMoveSelected: (String, Int) -> Unit,
) {
    val presets = listOf("Work", "Banking", "Social", "Fitness", "Media", "Shopping")
    val selectedSet = remember(selectedOrder) { selectedOrder.toSet() }
    // Snapshot initial selected-first ordering so toggling rows never jumps them under the user's thumb.
    val stableOrderedApps = remember(allVisibleApps, initialSelectedKeys, appsByKey) {
        val initialDistinct = initialSelectedKeys.distinct()
        val initialSet = initialDistinct.toSet()
        val orderedInitial = initialDistinct.mapNotNull { appsByKey[it] }
        val rest = allVisibleApps
            .filterNot { it.componentKey in initialSet }
            .sortedBy { it.displayLabel.lowercase() }
        orderedInitial + rest
    }
    val filteredApps = remember(stableOrderedApps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) {
            stableOrderedApps
        } else {
            stableOrderedApps.filter {
                it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun finishSearch() {
        focusManager.clearFocus(force = true)
        keyboard?.hide()
        onSearchFocusChanged(false)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.then(if (compactSearch) Modifier.fillMaxHeight() else Modifier),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LiquidGlassTextField(
                value = search,
                onValueChange = onSearchChange,
                placeholder = "Search apps…",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { finishSearch() }),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { onSearchFocusChanged(it.isFocused) }
                    .testTag("folder_wizard_search_field"),
            )
            if (compactSearch) {
                IconButton(onClick = { finishSearch() }) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Done searching apps",
                    )
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(ZenithShapes.Pill)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${selectedOrder.size} selected",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }
        if (!compactSearch) {
            LiquidGlassTextField(
                value = folderName,
                onValueChange = onFolderNameChange,
                label = "Folder name",
                placeholder = "e.g. Work, Social, Essentials",
                modifier = Modifier.testTag("folder_wizard_name_field"),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = folderName.equals(preset, ignoreCase = true),
                        onClick = { onFolderNameChange(preset) },
                        label = {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                    )
                }
            }
        }
        if (filteredApps.isEmpty()) {
            Text(
                text = "No matching apps",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (compactSearch) Modifier.weight(1f) else Modifier.heightIn(max = 210.dp),
                    )
                    .testTag("folder_wizard_search_results"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(filteredApps, key = { it.componentKey }) { app ->
                    val isSelected = app.componentKey in selectedSet
                    val orderIndex = if (isSelected) selectedOrder.indexOf(app.componentKey) else -1
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ZenithShapes.CardCompact)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f)
                                },
                            )
                            .clickable { onToggleKey(app.componentKey) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AppIconView(app = app, loadIcon = loadAppIcon, size = 26.dp, glassStyle = GlassIconStyle.STANDARD)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected && orderIndex >= 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(end = if (selectedOrder.size > 1) 4.dp else 0.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            ) {
                                Text(
                                    text = "${orderIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (isSelected && selectedOrder.size > 1) {
                            IconButton(
                                onClick = { onMoveSelected(app.componentKey, -1) },
                                enabled = orderIndex > 0,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Move ${app.displayLabel} earlier",
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            IconButton(
                                onClick = { onMoveSelected(app.componentKey, 1) },
                                enabled = orderIndex in 0 until selectedOrder.lastIndex,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Move ${app.displayLabel} later",
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WizardStyleStep(
    appearance: FolderAppearance,
    onAppearanceChange: (FolderAppearance) -> Unit,
    sizeLabel: (FolderStyle) -> String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = "Folder Layout",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FolderStyle.entries.forEach { style ->
                val selected = appearance.style == style
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ZenithShapes.CardCompact)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f)
                            },
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = ZenithShapes.CardCompact,
                        )
                        .clickable {
                            val nextDirect = if (style.isExpanded && !appearance.style.isExpanded) {
                                true
                            } else if (!style.isExpanded) {
                                false
                            } else {
                                appearance.directLaunchEnabled
                            }
                            onAppearanceChange(appearance.copy(style = style, directLaunchEnabled = nextDirect))
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    StyleMiniDiagram(style = style, active = selected)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${style.subtitle} · ${sizeLabel(style)} cells",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = "Corner Shape",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FolderShape.entries.forEach { shape ->
                FilterChip(
                    selected = appearance.shape == shape,
                    onClick = { onAppearanceChange(appearance.copy(shape = shape)) },
                    label = { Text(shape.label) },
                )
            }
        }

        Text(
            text = "Surface Tier (single layer)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FolderGlassTier.entries.forEach { tier ->
                FilterChip(
                    selected = appearance.glassTier == tier,
                    onClick = { onAppearanceChange(appearance.copy(glassTier = tier)) },
                    label = { Text(tier.label) },
                )
            }
        }

        Text(
            text = "Accent Tint",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FolderTintPalette.forEach { argb ->
                val selected = appearance.tintArgb == argb
                val swatchColor = if (argb != null) Color(argb) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape,
                        )
                        .clickable { onAppearanceChange(appearance.copy(tintArgb = argb)) },
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected tint",
                            tint = if (swatchColor.luminance() > 0.5f) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f))

        WizardToggleRow(
            title = "Direct-tap app launch",
            subtitle = if (appearance.style.isExpanded) "Tap visible icons to launch instantly" else "Available on expanded styles",
            checked = appearance.style.isExpanded && appearance.directLaunchEnabled,
            enabled = appearance.style.isExpanded,
            onCheckedChange = { onAppearanceChange(appearance.copy(directLaunchEnabled = it)) },
        )
        WizardToggleRow(
            title = "Show folder label",
            subtitle = "Display folder name below or beside the tile",
            checked = appearance.showLabel,
            onCheckedChange = { onAppearanceChange(appearance.copy(showLabel = it)) },
        )
        WizardToggleRow(
            title = "Show unread badge",
            subtitle = "Aggregate unread notifications across apps",
            checked = appearance.showUnreadBadge,
            onCheckedChange = { onAppearanceChange(appearance.copy(showUnreadBadge = it)) },
        )
    }
}

@Composable
private fun WizardReviewStep(
    folderName: String,
    appCount: Int,
    onHomePage: Boolean,
    onHomePageChange: (Boolean) -> Unit,
    appearance: FolderAppearance,
    sizeLabel: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WizardToggleRow(
            title = "Show on Main Home Screen",
            subtitle = if (onHomePage) "Pinned on Page 1 alongside favorites" else "Placed on secondary App Pages",
            checked = onHomePage,
            onCheckedChange = onHomePageChange,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(ZenithShapes.CardCompact)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
                .padding(12.dp),
        ) {
            Text(
                text = "Summary",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "\"$folderName\" · $appCount apps · ${appearance.style.label} ($sizeLabel)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Shape: ${appearance.shape.label} · Surface: ${appearance.glassTier.label}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    imageVector = if (appearance.style.isExpanded && appearance.directLaunchEnabled) {
                        Icons.Rounded.TouchApp
                    } else if (onHomePage) {
                        Icons.Rounded.Home
                    } else {
                        Icons.Rounded.OpenInFull
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (appearance.style.isExpanded && appearance.directLaunchEnabled) {
                        "Tap an app icon to launch directly · tap empty space or corner badge to expand."
                    } else {
                        "Tap anywhere on the folder to expand all apps · long-press to customize."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WizardToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(ZenithShapes.CardCompact)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.04f))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 1f else 0.45f),
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.45f),
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
private fun StyleMiniDiagram(style: FolderStyle, active: Boolean) {
    val dotColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val boxW = if (style == FolderStyle.HORIZONTAL_PILL) 40.dp else 32.dp
    val boxH = if (style == FolderStyle.HORIZONTAL_PILL) 20.dp else 32.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = boxW, height = boxH)
            .clip(RoundedCornerShape(if (style == FolderStyle.HORIZONTAL_PILL) 999.dp else 8.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
            .border(1.dp, dotColor.copy(alpha = 0.55f), RoundedCornerShape(if (style == FolderStyle.HORIZONTAL_PILL) 999.dp else 8.dp))
            .padding(4.dp),
    ) {
        when (style) {
            FolderStyle.COMPACT_2X2, FolderStyle.LARGE_2X2 -> {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.dp)).background(dotColor))
                        Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.dp)).background(dotColor))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.dp)).background(dotColor))
                        Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.dp)).background(dotColor.copy(alpha = 0.5f)))
                    }
                }
            }
            FolderStyle.LARGE_3X3 -> {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(3) {
                                Box(Modifier.size(4.dp).clip(CircleShape).background(dotColor))
                            }
                        }
                    }
                }
            }
            FolderStyle.FEATURED_1_PLUS_4 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(dotColor))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.size(4.5.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.7f)))
                            Box(Modifier.size(4.5.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.7f)))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(Modifier.size(4.5.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.7f)))
                            Box(Modifier.size(4.5.dp).clip(CircleShape).background(dotColor.copy(alpha = 0.4f)))
                        }
                    }
                }
            }
            FolderStyle.HORIZONTAL_PILL -> {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(4) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(dotColor))
                    }
                }
            }
        }
    }
}
