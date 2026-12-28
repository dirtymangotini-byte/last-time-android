package com.mangotini.lasttime.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mangotini.lasttime.UpdateUiState

/**
 * Shows the offered update with its What's new text. A message-only state (up to date or a
 * check error) uses the same dialog and a single Close button.
 */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val info = state.info
    val message = state.message
    if (info == null) {
        if (message == null) return
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Updates") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("update_close_button")) {
                    Text("Close")
                }
            }
        )
        return
    }

    val downloaded = state.downloadedPath != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("LastTime ${info.versionName} is ready") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Version ${info.versionName} · build ${info.buildNumber}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "What's new",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = info.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (message != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (downloaded && !state.installAllowed) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Android must allow installs from LastTime. Tap Allow installs, turn it on, then come back.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (downloaded) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Tap Install update to open the Android installer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            when {
                !downloaded -> {
                    Button(
                        onClick = onDownload,
                        enabled = !state.downloading,
                        modifier = Modifier.testTag("update_download_button")
                    ) {
                        Text(if (state.downloading) "Downloading…" else "Download update")
                    }
                }
                !state.installAllowed -> {
                    Button(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("update_allow_button")
                    ) {
                        Text("Allow installs")
                    }
                }
                else -> {
                    Button(
                        onClick = onInstall,
                        modifier = Modifier.testTag("update_install_button")
                    ) {
                        Text("Install update")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("update_dismiss_button")) {
                Text(if (downloaded) "Later" else "Not now")
            }
        }
    )
}
