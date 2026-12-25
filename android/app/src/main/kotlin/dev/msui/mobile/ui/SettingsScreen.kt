package dev.msui.mobile.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.GestureAction
import dev.msui.mobile.core.HomeLayout
import dev.msui.mobile.core.IconShape
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.core.ThemeMode
import dev.msui.mobile.system.GestureEngine
import dev.msui.mobile.system.SystemActions
import dev.msui.mobile.ui.theme.LocalMsuiTokens
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val config = state.persisted.config

    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.saveBackupToUri(uri)
    }

    val loadBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.loadBackupFromUri(uri)
    }
    var showResetConfirm by remember { mutableStateOf(false) }
    var nameDraft by remember(config.userName) { mutableStateOf(config.userName) }
    var folderDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "←",
                color = tokens.textSecondary,
                fontSize = 20.sp,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(end = 14.dp, top = 4.dp, bottom = 4.dp),
            )
            Text(
                text = "Settings",
                color = tokens.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Light,
            )
        }

        Text(
            text = "Rust core v${state.rustCoreVersion} · local-only · zero background polling",
            color = tokens.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
        )

        SectionHeader("System")
        SettingButton("Set as default home launcher") {
            SystemActions.openDefaultHomeSettings(context)
        }
        SettingButton(
            if (state.isScreenLockAdminActive) "Screen-lock admin active (double-tap lock ready)"
            else "Enable optional screen-lock admin (force-lock only)",
        ) {
            runCatching { context.startActivity(SystemActions.requestScreenLockAdminIntent(context)) }
        }

        SectionHeader("Theme")
        ChoiceRow(
            options = listOf(
                ThemeMode.AMOLED to "AMOLED",
                ThemeMode.DARK_GREY to "Dark Grey",
                ThemeMode.MINIMAL_LIGHT to "Light",
            ),
            selected = config.theme.mode,
            onSelect = { viewModel.applyThemePreset(it) },
        )
        ChoiceRow(
            options = listOf(
                "#A78BFA" to "Violet",
                "#22D3EE" to "Cyan",
                "#FFFFFF" to "Mono",
                "#F59E0B" to "Amber",
            ),
            selected = config.theme.accent.uppercase(),
            onSelect = { hex ->
                viewModel.updateConfig { it.copy(theme = it.theme.copy(accent = hex)) }
            },
        )
        ToggleRow("High contrast text", config.theme.highContrast) { checked ->
            viewModel.updateConfig { it.copy(theme = it.theme.copy(highContrast = checked)) }
        }

        SectionHeader("Typography")
        ChoiceRow(
            options = listOf("sans" to "Sans", "mono" to "Mono", "serif" to "Serif"),
            selected = config.typography.fontFamily,
            onSelect = { font ->
                viewModel.updateConfig { it.copy(typography = it.typography.copy(fontFamily = font)) }
            },
        )
        SliderRow(
            label = "Base text size (${config.typography.baseTextSp.toInt()}sp)",
            value = config.typography.baseTextSp,
            range = 12f..24f,
            onValueChange = { v ->
                viewModel.updateConfig { it.copy(typography = it.typography.copy(baseTextSp = v)) }
            },
        )
        SliderRow(
            label = "Favourite size (${config.typography.favouriteTextSp.toInt()}sp)",
            value = config.typography.favouriteTextSp,
            range = 16f..36f,
            onValueChange = { v ->
                viewModel.updateConfig { it.copy(typography = it.typography.copy(favouriteTextSp = v)) }
            },
        )
        SliderRow(
            label = "App spacing (${config.typography.appSpacingDp.toInt()}dp)",
            value = config.typography.appSpacingDp,
            range = 6f..30f,
            onValueChange = { v ->
                viewModel.updateConfig { it.copy(typography = it.typography.copy(appSpacingDp = v)) }
            },
        )

        SectionHeader("Home screen")
        ChoiceRow(
            options = listOf(
                HomeLayout.TEXT_ONLY to "Text Only",
                HomeLayout.COMPACT to "Compact",
                HomeLayout.CENTERED to "Centered",
            ),
            selected = config.home.layout,
            onSelect = { layout ->
                viewModel.updateConfig { it.copy(home = it.home.copy(layout = layout)) }
            },
        )
        ToggleRow("Show clock", config.home.showClock) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(showClock = v)) }
        }
        ToggleRow("24-hour clock", config.home.use24HourClock) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(use24HourClock = v)) }
        }
        ToggleRow("Show date", config.home.showDate) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(showDate = v)) }
        }
        ToggleRow("Show greeting", config.home.showGreeting) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(showGreeting = v)) }
        }
        ToggleRow("Thumb-zone favourites (lower-middle reach)", config.home.thumbZoneAlign) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(thumbZoneAlign = v)) }
        }
        ToggleRow("Subtle OLED clock drift (±2dp)", config.home.oledBurninShift) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(oledBurninShift = v)) }
        }
        ToggleRow("Inline notification previews", config.home.showNotificationPreviews) { v ->
            viewModel.updateConfig { it.copy(home = it.home.copy(showNotificationPreviews = v)) }
        }
        SettingButton(
            if (state.isNotificationAccessEnabled) {
                "Notification access active (local-only, zero internet)"
            } else {
                "Enable local notification dots & previews (optional)"
            },
        ) {
            SystemActions.openNotificationListenerSettings(context)
        }
        OutlinedTextField(
            value = nameDraft,
            onValueChange = { nameDraft = it },
            singleLine = true,
            label = { Text("Greeting name (optional)") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            trailingIcon = {
                TextButton(
                    onClick = {
                        viewModel.updateConfig { it.copy(userName = nameDraft.trim().take(40)) }
                        viewModel.showStatus("Greeting updated")
                    },
                ) {
                    Text("Save", color = tokens.accent)
                }
            },
        )

        SectionHeader("Apps & Drawer")
        ToggleRow("Show app icons (text-only off by default)", config.apps.showIcons) { v ->
            viewModel.updateConfig { it.copy(apps = it.apps.copy(showIcons = v)) }
        }
        if (config.apps.showIcons) {
            ToggleRow("Monochrome icons (calm AMOLED tint)", config.apps.monochromeIcons) { v ->
                viewModel.updateConfig { it.copy(apps = it.apps.copy(monochromeIcons = v)) }
            }
            ChoiceRow(
                options = listOf(
                    IconShape.ORIGINAL to "Original",
                    IconShape.CIRCLE to "Circle",
                    IconShape.ROUNDED to "Rounded",
                    IconShape.SQUIRCLE to "Squircle",
                ),
                selected = config.apps.iconShape,
                onSelect = { shape ->
                    viewModel.updateConfig { it.copy(apps = it.apps.copy(iconShape = shape)) }
                },
            )
            if (state.availableIconPacks.isNotEmpty()) {
                val packOptions = listOf("" to "System") + state.availableIconPacks.map { it.packageName to it.label }
                packOptions.forEach { (pkg, label) ->
                    val selected = config.apps.iconPackPackage == pkg
                    Text(
                        text = if (selected) "● $label" else "○ $label",
                        color = if (selected) tokens.accent else tokens.textSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                viewModel.updateConfig { it.copy(apps = it.apps.copy(iconPackPackage = pkg)) }
                            }
                            .padding(vertical = 5.dp),
                    )
                }
            } else {
                Text(
                    text = "No third-party icon packs detected (supports ADW / Nova / Apex format).",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
        ToggleRow("Alphabet wave rail (Home & Drawer)", config.apps.showAlphabetRail) { v ->
            viewModel.updateConfig { it.copy(apps = it.apps.copy(showAlphabetRail = v)) }
        }
        ToggleRow("A–Z section headers", config.apps.showSectionHeaders) { v ->
            viewModel.updateConfig { it.copy(apps = it.apps.copy(showSectionHeaders = v)) }
        }
        ToggleRow("Auto-launch single search match", config.apps.autoLaunchSingleMatch) { v ->
            viewModel.updateConfig { it.copy(apps = it.apps.copy(autoLaunchSingleMatch = v)) }
        }
        ToggleRow("Recent apps row", config.apps.showRecentApps) { v ->
            viewModel.updateConfig { it.copy(apps = it.apps.copy(showRecentApps = v)) }
        }
        ToggleRow("Reduced motion", config.reducedMotion) { v ->
            viewModel.updateConfig { it.copy(reducedMotion = v) }
        }
        ChoiceRow(
            options = listOf(
                SortMode.ALPHABETICAL to "A–Z",
                SortMode.RECENT to "Recent",
                SortMode.MOST_USED to "Most Used",
            ),
            selected = config.apps.sort,
            onSelect = { sort ->
                viewModel.updateConfig { it.copy(apps = it.apps.copy(sort = sort)) }
            },
        )

        SectionHeader("Folders (inline on Home)")
        OutlinedTextField(
            value = folderDraft,
            onValueChange = { folderDraft = it },
            singleLine = true,
            label = { Text("Create folder (e.g. Finance, Work)") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            trailingIcon = {
                TextButton(
                    onClick = {
                        if (folderDraft.isNotBlank()) {
                            viewModel.createFolder(folderDraft)
                            folderDraft = ""
                        }
                    },
                ) {
                    Text("Add", color = tokens.accent)
                }
            },
        )
        state.persisted.folders.forEach { folder ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${folder.name} (${folder.packages.size})",
                    color = tokens.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { viewModel.deleteFolder(folder.id) }) {
                    Text("Remove", color = tokens.textSecondary)
                }
            }
        }

        if (state.persisted.favourites.isNotEmpty()) {
            SectionHeader("Favourites order")
            state.persisted.favourites.forEachIndexed { idx, pkg ->
                val label = state.allApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = tokens.textPrimary, modifier = Modifier.weight(1f))
                    TextButton(
                        enabled = idx > 0,
                        onClick = { viewModel.moveFavourite(idx, idx - 1) },
                    ) { Text("↑", color = tokens.textSecondary) }
                    TextButton(
                        enabled = idx < state.persisted.favourites.lastIndex,
                        onClick = { viewModel.moveFavourite(idx, idx + 1) },
                    ) { Text("↓", color = tokens.textSecondary) }
                }
            }
        }

        SectionHeader("Gestures")
        GestureCycleRow("Swipe up", config.gestures.swipeUp) { next ->
            viewModel.updateConfig { it.copy(gestures = it.gestures.copy(swipeUp = next)) }
        }
        GestureCycleRow("Swipe down", config.gestures.swipeDown) { next ->
            viewModel.updateConfig { it.copy(gestures = it.gestures.copy(swipeDown = next)) }
        }
        GestureCycleRow("Swipe left", config.gestures.swipeLeft) { next ->
            viewModel.updateConfig { it.copy(gestures = it.gestures.copy(swipeLeft = next)) }
        }
        GestureCycleRow("Swipe right", config.gestures.swipeRight) { next ->
            viewModel.updateConfig { it.copy(gestures = it.gestures.copy(swipeRight = next)) }
        }
        GestureCycleRow("Double tap", config.gestures.doubleTap) { next ->
            viewModel.updateConfig { it.copy(gestures = it.gestures.copy(doubleTap = next)) }
        }

        SectionHeader("Backup & Configuration")
        SettingButton("Save full backup file (config, favourites, hidden, renames)") {
            saveBackupLauncher.launch("msui-mobile-backup.json")
        }
        SettingButton("Restore backup or config file") {
            loadBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
        SettingButton("Export config JSON to clipboard") {
            scope.launch {
                val exported = viewModel.exportConfigJson()
                clipboard.setText(AnnotatedString(exported))
                viewModel.showStatus("Exported JSON to clipboard")
            }
        }
        SettingButton("Import config JSON (validated before applying)") {
            importText = clipboard.getText()?.text.orEmpty()
            showImportDialog = true
        }
        SettingButton("Reset settings to defaults") {
            showResetConfirm = true
        }

        Spacer(Modifier.height(36.dp))
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = tokens.surface,
            title = { Text("Import JSON config", color = tokens.textPrimary) },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    label = { Text("Paste configuration JSON") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.validateConfigImport(importText)
                        showImportDialog = false
                    },
                ) { Text("Validate", color = tokens.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            },
        )
    }

    val pending = state.pendingConfigValidation
    if (pending != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingConfigImport,
            containerColor = tokens.surface,
            title = {
                Text(
                    if (pending.valid) "Confirm import" else "Validation failed",
                    color = tokens.textPrimary,
                )
            },
            text = {
                Column {
                    if (pending.valid) {
                        Text(
                            "Configuration is valid. Replace your current settings?",
                            color = tokens.textPrimary,
                        )
                        pending.warnings.forEach { warn ->
                            Text("Warning: $warn", color = tokens.textSecondary, fontSize = 12.sp)
                        }
                    } else {
                        pending.errors.forEach { err ->
                            Text("• $err", color = tokens.accent, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                if (pending.valid) {
                    TextButton(onClick = viewModel::confirmPendingConfigImport) {
                        Text("Apply", color = tokens.accent)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingConfigImport) {
                    Text("Close", color = tokens.textSecondary)
                }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = tokens.surface,
            title = { Text("Reset settings?", color = tokens.textPrimary) },
            text = {
                Text(
                    "Theme, typography, gestures, and focus preferences will return to defaults.",
                    color = tokens.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetConfigToDefaults()
                        showResetConfirm = false
                    },
                ) { Text("Reset", color = tokens.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    val tokens = LocalMsuiTokens.current
    Spacer(Modifier.height(18.dp))
    Text(
        text = title.uppercase(),
        color = tokens.accent,
        fontSize = 11.sp,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
    HorizontalDivider(color = tokens.divider)
}

@Composable
private fun SettingButton(label: String, onClick: () -> Unit) {
    val tokens = LocalMsuiTokens.current
    Text(
        text = label,
        color = tokens.textPrimary,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val tokens = LocalMsuiTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = tokens.textPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, color = tokens.textSecondary, fontSize = 13.sp)
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun <T> ChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Text(
                text = label,
                color = if (isSelected) tokens.accent else tokens.textSecondary,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable(role = Role.Button) { onSelect(value) }
                    .padding(vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun GestureCycleRow(
    label: String,
    current: GestureAction,
    onChange: (GestureAction) -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val all = GestureAction.entries
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) {
                val nextIndex = (all.indexOf(current) + 1) % all.size
                onChange(all[nextIndex])
            }
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = tokens.textPrimary, fontSize = 15.sp)
        Text(GestureEngine.humanLabel(current), color = tokens.accent, fontSize = 14.sp)
    }
}
