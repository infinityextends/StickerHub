package com.stickerhub.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onExportBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    onClearCachesClick: () -> Unit,
    onEmptyTrashClick: () -> Unit,
    onOpenKeyboardSettingsClick: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onDeleteAllDataConfirmed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StickerHubColors.SurfaceCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings & Backup", style = MaterialTheme.typography.headlineSmall)

        state.statusMessage?.let { msg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = StickerHubColors.AccentSoft),
                shape = RoundedCornerShape(StickerHubRadii.Card)
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Keyboard Setup Card
        SettingsCard(title = "StickerHub Keyboard") {
            Text(
                "Enable StickerHub Keyboard in Android Settings to search and insert stickers directly into compatible messaging apps.",
                style = MaterialTheme.typography.bodyMedium,
                color = StickerHubColors.TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpenKeyboardSettingsClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StickerHubColors.AccentPrimaryButton,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Open Keyboard Settings")
            }
        }

        // Portable Backup & Restore Card
        SettingsCard(title = "Portable Backup & Restore") {
            Text(
                "Export a verified ZIP archive with SHA-256 checksums, or merge a backup from Android or iOS without overwriting existing stickers.",
                style = MaterialTheme.typography.bodyMedium,
                color = StickerHubColors.TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportBackupClick,
                    enabled = !state.isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StickerHubColors.AccentPrimaryButton,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Export ZIP")
                }
                OutlinedButton(
                    onClick = onImportBackupClick,
                    enabled = !state.isBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Text("Restore ZIP", color = StickerHubColors.TextPrimary)
                }
            }
        }

        // Storage Card
        SettingsCard(title = "Local Storage") {
            val s = state.stats
            if (s != null) {
                Text("Stickers: ${s.totalStickers} (${s.totalAssets} unique assets)", style = MaterialTheme.typography.bodyMedium)
                Text("Originals (Immutable): ${s.originalsBytes / 1024} KB", style = MaterialTheme.typography.labelSmall)
                Text("Thumbnails & Renditions: ${(s.thumbnailsBytes + s.renditionsBytes) / 1024} KB", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClearCachesClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Clear Regenerable Caches", color = StickerHubColors.TextPrimary)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onEmptyTrashClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Empty Trash", color = StickerHubColors.SemanticDanger)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showDeleteAllConfirm = true },
                border = BorderStroke(1.dp, StickerHubColors.SemanticDanger),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Delete All App Data", color = StickerHubColors.SemanticDanger)
            }
        }

        // Privacy Card
        SettingsCard(title = "Privacy & Offline Guarantee") {
            Text(
                "100% local-first. StickerHub has zero network permissions, zero telemetry, and zero keystroke logging.",
                style = MaterialTheme.typography.bodyMedium,
                color = StickerHubColors.TextSecondary
            )
        }
    }

    state.restorePreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onCancelRestore,
            title = { Text("Restore Backup (Merge)") },
            text = {
                Text(
                    "Platform: ${preview.sourcePlatform}\n" +
                        "New stickers: ${preview.newStickersCount}\n" +
                        "Existing duplicates (skipped): ${preview.existingDuplicatesCount}\n" +
                        "Collections: ${preview.collectionsCount}\n\n" +
                        "Existing stickers will not be overwritten."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestore,
                    colors = ButtonDefaults.buttonColors(containerColor = StickerHubColors.AccentPrimaryButton)
                ) {
                    Text("Merge Backup")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestore) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Delete All App Data?") },
            text = { Text("This permanently deletes all local stickers, collections, tags, and originals from this device. Export a ZIP backup first if you want to keep them.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllConfirm = false
                        onDeleteAllDataConfirmed()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StickerHubColors.SemanticDanger)
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(StickerHubRadii.Card),
        colors = CardDefaults.cardColors(containerColor = StickerHubColors.SurfaceCard),
        border = BorderStroke(1.dp, StickerHubColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}
