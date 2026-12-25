package dev.msui.mobile.ui.components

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
import dev.msui.mobile.ui.theme.LocalMsuiTokens

@Composable
fun AppActionDialog(
    app: AppEntry,
    isFavourite: Boolean,
    isHidden: Boolean,
    isUserInstalled: Boolean,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onToggleFavourite: () -> Unit,
    onRename: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onOpenInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    var renaming by remember(app.packageName) { mutableStateOf(false) }
    var renameText by remember(app.packageName, app.label) { mutableStateOf(app.label) }

    if (renaming) {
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Column {
                Text(app.label, color = tokens.textPrimary, fontSize = 20.sp)
                Text(app.packageName, color = tokens.textSecondary, fontSize = 12.sp)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ActionRow("Open") { onLaunch(); onDismiss() }
                HorizontalDivider(color = tokens.divider)
                ActionRow(if (isFavourite) "Remove from favourites" else "Add to favourites") {
                    onToggleFavourite()
                    onDismiss()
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
                    ActionRow("Uninstall", isDestructive = true) {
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
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    Text(
        text = label,
        color = if (isDestructive) tokens.accent else tokens.textPrimary,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 13.dp),
    )
}
