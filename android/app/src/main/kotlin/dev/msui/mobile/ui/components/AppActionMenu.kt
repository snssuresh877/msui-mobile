package dev.msui.mobile.ui.components

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.AppFolder
import dev.msui.mobile.ui.theme.LocalMsuiTokens

@Composable
fun AppActionDialog(
    app: AppEntry,
    shortcuts: List<ShortcutInfo>,
    folders: List<AppFolder>,
    isFavourite: Boolean,
    isHidden: Boolean,
    isUserInstalled: Boolean,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onLaunchShortcut: (ShortcutInfo) -> Unit,
    onToggleFavourite: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onCreateFolderWithApp: (String) -> Unit,
    onRename: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onOpenInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    var renaming by remember(app.instanceKey) { mutableStateOf(false) }
    var renameText by remember(app.instanceKey, app.label) { mutableStateOf(app.label) }
    var showingFolders by remember(app.instanceKey) { mutableStateOf(false) }
    var newFolderName by remember(app.instanceKey) { mutableStateOf("") }

    if (renaming) {
        if (showingFolders) {
        AlertDialog(
            onDismissRequest = { showingFolders = false },
            containerColor = tokens.surface,
            title = { Text("Folders", color = tokens.textPrimary) },
            text = {
                Column {
                    folders.forEach { folder ->
                        val inside = app.packageName in folder.packages
                        ActionRow(
                            label = if (inside) "● ${folder.name}" else "○ ${folder.name}",
                            isAccent = inside,
                        ) {
                            onToggleFolder(folder.id)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        label = { Text("New folder name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolderWithApp(newFolderName)
                            newFolderName = ""
                        }
                        showingFolders = false
                    },
                ) {
                    Text(if (newFolderName.isNotBlank()) "Create & Add" else "Done", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showingFolders = false }) {
                    Text("Close", color = tokens.textSecondary)
                }
            },
        )
        return
    }

    AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = tokens.surface,
            title = { Text("Rename label", color = tokens.textPrimary) },
            text = {
                Column {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        label = { Text("Displayed name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Leave blank to restore the app's default name.",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(renameText)
                        renaming = false
                        onDismiss()
                    },
                ) {
                    Text("Save", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            },
        )
        return
    }

    if (showingFolders) {
        AlertDialog(
            onDismissRequest = { showingFolders = false },
            containerColor = tokens.surface,
            title = { Text("Folders", color = tokens.textPrimary) },
            text = {
                Column {
                    folders.forEach { folder ->
                        val inside = app.packageName in folder.packages
                        ActionRow(
                            label = if (inside) "● ${folder.name}" else "○ ${folder.name}",
                            isAccent = inside,
                        ) {
                            onToggleFolder(folder.id)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        label = { Text("New folder name") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolderWithApp(newFolderName)
                            newFolderName = ""
                        }
                        showingFolders = false
                    },
                ) {
                    Text(if (newFolderName.isNotBlank()) "Create & Add" else "Done", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showingFolders = false }) {
                    Text("Close", color = tokens.textSecondary)
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Column {
                Text(app.label, color = tokens.textPrimary, fontSize = 20.sp)
                Text(
                    if (app.userSerial != 0L) "${app.packageName} · profile ${app.userSerial}" else app.packageName,
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (shortcuts.isNotEmpty()) {
                    Text(
                        text = "SHORTCUTS",
                        color = tokens.accent,
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    shortcuts.forEach { shortcut ->
                        val title = shortcut.shortLabel?.toString()
                            ?: shortcut.longLabel?.toString()
                            ?: shortcut.id
                        ActionRow(title, isAccent = true) {
                            onLaunchShortcut(shortcut)
                            onDismiss()
                        }
                        HorizontalDivider(color = tokens.divider)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                ActionRow("Open") { onLaunch(); onDismiss() }
                HorizontalDivider(color = tokens.divider)
                ActionRow(if (isFavourite) "Remove from favourites" else "Add to favourites") {
                    onToggleFavourite()
                    onDismiss()
                }
                HorizontalDivider(color = tokens.divider)
                ActionRow("Add / remove folder") {
                    showingFolders = true
                }
                HorizontalDivider(color = tokens.divider)
                ActionRow("Rename displayed label") {
                    renaming = true
                }
                HorizontalDivider(color = tokens.divider)
                ActionRow(
                    if (isHidden) "Show in MSUI drawer" else "Hide from MSUI drawer",
                ) {
                    onToggleHidden()
                    onDismiss()
                }
                HorizontalDivider(color = tokens.divider)
                ActionRow("App info") {
                    onOpenInfo()
                    onDismiss()
                }
                if (isUserInstalled) {
                    HorizontalDivider(color = tokens.divider)
                    ActionRow("Uninstall", isAccent = true) {
                        onUninstall()
                        onDismiss()
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Hiding only removes this app from MSUI. It remains installed and visible in Android and other launchers.",
                    color = tokens.textSecondary,
                    fontSize = 11.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.textSecondary)
            }
        },
    )
}

@Composable
private fun ActionRow(
    label: String,
    isAccent: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    Text(
        text = label,
        color = if (isAccent) tokens.accent else tokens.textPrimary,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 12.dp),
    )
}
