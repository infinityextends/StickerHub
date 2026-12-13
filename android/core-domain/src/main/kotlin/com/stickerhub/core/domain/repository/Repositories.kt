package com.stickerhub.core.domain.repository

import com.stickerhub.core.domain.model.Asset
import com.stickerhub.core.domain.model.Collection
import com.stickerhub.core.domain.model.ImportJob
import com.stickerhub.core.domain.model.ImportJobItem
import com.stickerhub.core.domain.model.LibraryFilter
import com.stickerhub.core.domain.model.RestoreMode
import com.stickerhub.core.domain.model.RestorePreview
import com.stickerhub.core.domain.model.StickerPack
import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.core.domain.model.StorageStats
import kotlinx.coroutines.flow.Flow

interface StickerRepository {
    fun observeLibrary(filter: LibraryFilter, query: String): Flow<List<StickerWithAsset>>
    fun observeRecents(limit: Int = 20): Flow<List<StickerWithAsset>>
    fun observePacks(): Flow<List<StickerPack>>
    fun observePackStickers(packId: String): Flow<List<StickerWithAsset>>
    fun observeCollections(): Flow<List<Collection>>
    fun observeCollectionStickers(collectionId: String): Flow<List<StickerWithAsset>>

    suspend fun getStickerById(stickerId: String): StickerWithAsset?
    suspend fun searchStickers(query: String, animatedOnly: Boolean = false, limit: Int = 100): List<StickerWithAsset>
    suspend fun toggleFavourite(stickerId: String)
    suspend fun recordUsage(stickerId: String)
    suspend fun renameSticker(stickerId: String, newName: String)
    suspend fun addTag(stickerId: String, tag: String)
    suspend fun removeTag(stickerId: String, tag: String)
    suspend fun createCollection(name: String, description: String?): Collection
    suspend fun addStickerToCollection(collectionId: String, stickerId: String)
    suspend fun removeStickerFromCollection(collectionId: String, stickerId: String)
    suspend fun getCollectionIdsForSticker(stickerId: String): List<String>
    suspend fun softDeleteSticker(stickerId: String)
    suspend fun emptyTrashAndCollectOrphans(): Int
    suspend fun rebuildFtsIndex()
}

interface ImportRepository {
    fun observeJob(jobId: String): Flow<ImportJob?>
    fun observeJobItems(jobId: String): Flow<List<ImportJobItem>>
    fun observeRecentJobs(): Flow<List<ImportJob>>
    suspend fun reconcileInterruptedJobs()
}

interface BackupRepository {
    suspend fun exportBackup(destinationUriString: String): Result<String>
    suspend fun previewBackup(sourceUriString: String): Result<RestorePreview>
    suspend fun restoreBackup(sourceUriString: String, mode: RestoreMode = RestoreMode.MERGE_NON_DESTRUCTIVE): Result<RestorePreview>
}

interface StorageCleanupRepository {
    suspend fun getStorageStats(): StorageStats
    suspend fun clearRegenerableCaches(): Long
    suspend fun deleteAllAppDataConfirmed()
}
