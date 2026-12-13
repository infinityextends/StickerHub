package com.stickerhub.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stickerhub.core.domain.model.RestoreMode
import com.stickerhub.core.domain.model.RestorePreview
import com.stickerhub.core.domain.model.StorageStats
import com.stickerhub.core.domain.repository.BackupRepository
import com.stickerhub.core.domain.repository.StickerRepository
import com.stickerhub.core.domain.repository.StorageCleanupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val stats: StorageStats? = null,
    val statusMessage: String? = null,
    val restorePreview: RestorePreview? = null,
    val pendingRestoreUri: String? = null,
    val isBusy: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageRepo: StorageCleanupRepository,
    private val backupRepo: BackupRepository,
    private val stickerRepo: StickerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refreshStats()
    }

    fun refreshStats() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(stats = storageRepo.getStorageStats())
        }
    }

    fun clearCaches() {
        viewModelScope.launch {
            val freed = storageRepo.clearRegenerableCaches()
            _uiState.value = _uiState.value.copy(
                statusMessage = "Cleared ${freed / 1024} KB of regenerable thumbnails & renditions. Originals untouched.",
                stats = storageRepo.getStorageStats()
            )
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = stickerRepo.emptyTrashAndCollectOrphans()
            _uiState.value = _uiState.value.copy(
                statusMessage = "Emptied Trash and collected $count unreferenced assets.",
                stats = storageRepo.getStorageStats()
            )
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, statusMessage = null)
            val result = backupRepo.exportBackup(uri.toString())
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                statusMessage = if (result.isSuccess) {
                    "Backup exported and SHA-256 checksums written."
                } else {
                    "Backup failed: ${result.exceptionOrNull()?.message}"
                }
            )
        }
    }

    fun previewRestore(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, statusMessage = null)
            val result = backupRepo.previewBackup(uri.toString())
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                restorePreview = result.getOrNull(),
                pendingRestoreUri = if (result.isSuccess) uri.toString() else null,
                statusMessage = result.exceptionOrNull()?.let { "Backup verification failed: ${it.message}" }
            )
        }
    }

    fun confirmRestore() {
        val uriString = _uiState.value.pendingRestoreUri ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true)
            val result = backupRepo.restoreBackup(uriString, RestoreMode.MERGE_NON_DESTRUCTIVE)
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                restorePreview = null,
                pendingRestoreUri = null,
                stats = storageRepo.getStorageStats(),
                statusMessage = result.fold(
                    onSuccess = { "Restored ${it.newStickersCount} new stickers (${it.existingDuplicatesCount} existing preserved)." },
                    onFailure = { "Restore failed: ${it.message}" }
                )
            )
        }
    }

    fun cancelRestorePreview() {
        _uiState.value = _uiState.value.copy(restorePreview = null, pendingRestoreUri = null)
    }

    fun openAndroidKeyboardSettings() {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun deleteAllAppData() {
        viewModelScope.launch {
            storageRepo.deleteAllAppDataConfirmed()
            _uiState.value = _uiState.value.copy(
                stats = storageRepo.getStorageStats(),
                statusMessage = "All local stickers, collections, and caches deleted."
            )
        }
    }
}
