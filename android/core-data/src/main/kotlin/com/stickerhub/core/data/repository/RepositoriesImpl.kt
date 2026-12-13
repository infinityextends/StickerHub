package com.stickerhub.core.data.repository

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.CollectionEntity
import com.stickerhub.core.data.db.entity.CollectionItemEntity
import com.stickerhub.core.data.db.entity.ImportJobEntity
import com.stickerhub.core.data.db.entity.ImportJobItemEntity
import com.stickerhub.core.data.db.entity.RenditionEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.db.entity.StickerPackEntity
import com.stickerhub.core.data.db.entity.StickerTagEntity
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.Asset
import com.stickerhub.core.domain.model.Collection
import com.stickerhub.core.domain.model.ImportJob
import com.stickerhub.core.domain.model.ImportJobItem
import com.stickerhub.core.domain.model.ImportJobStatus
import com.stickerhub.core.domain.model.LibraryFilter
import com.stickerhub.core.domain.model.RenditionType
import com.stickerhub.core.domain.model.Sticker
import com.stickerhub.core.domain.model.StickerPack
import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.core.domain.model.StorageStats
import com.stickerhub.core.domain.repository.ImportRepository
import com.stickerhub.core.domain.repository.StickerRepository
import com.stickerhub.core.domain.repository.StorageCleanupRepository
import com.stickerhub.core.domain.usecase.SanitizeFtsQueryUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StickerRepositoryImpl @Inject constructor(
    private val db: StickerHubDatabase,
    private val fileStore: FileStore
) : StickerRepository {

    private val dao = db.stickerDao()

    override fun observeLibrary(filter: LibraryFilter, query: String): Flow<List<StickerWithAsset>> {
        val baseFlow = when (filter) {
            LibraryFilter.FAVOURITES -> dao.observeFavouriteStickers()
            LibraryFilter.ALL, LibraryFilter.ANIMATED, LibraryFilter.COLLECTIONS -> dao.observeActiveStickers()
        }
        return baseFlow.map { entities ->
            val sanitized = SanitizeFtsQueryUseCase(query)
            val matchingIds = if (sanitized.isNotBlank()) {
                searchIdsFts(sanitized).toSet()
            } else null

            entities.mapNotNull { entity ->
                if (matchingIds != null && entity.id !in matchingIds) return@mapNotNull null
                val hydrated = hydrateSticker(entity) ?: return@mapNotNull null
                if (filter == LibraryFilter.ANIMATED && !hydrated.asset.isAnimated) return@mapNotNull null
                hydrated
            }
        }
    }

    override fun observeRecents(limit: Int): Flow<List<StickerWithAsset>> =
        dao.observeRecentStickers(limit).map { list ->
            list.mapNotNull { hydrateSticker(it) }
        }

    override fun observePacks(): Flow<List<StickerPack>> =
        dao.observePacks().map { list -> list.map { it.toDomain() } }

    override fun observePackStickers(packId: String): Flow<List<StickerWithAsset>> =
        dao.observeStickersByPack(packId).map { list -> list.mapNotNull { hydrateSticker(it) } }

    override fun observeCollections(): Flow<List<Collection>> =
        dao.observeCollections().map { list -> list.map { it.toDomain() } }

    override fun observeCollectionStickers(collectionId: String): Flow<List<StickerWithAsset>> =
        dao.observeCollectionStickers(collectionId).map { list -> list.mapNotNull { hydrateSticker(it) } }

    override suspend fun getStickerById(stickerId: String): StickerWithAsset? =
        dao.getStickerById(stickerId)?.let { hydrateSticker(it) }

    override suspend fun searchStickers(query: String, animatedOnly: Boolean, limit: Int): List<StickerWithAsset> {
        val sanitized = SanitizeFtsQueryUseCase(query)
        val stickers = if (sanitized.isBlank()) {
            dao.getAllActiveStickers().take(limit)
        } else {
            val ids = searchIdsFts(sanitized)
            ids.mapNotNull { dao.getStickerById(it) }.filter { it.isDeleted == 0 }.take(limit)
        }
        return stickers.mapNotNull { hydrateSticker(it) }
            .filter { !animatedOnly || it.asset.isAnimated }
    }

    override suspend fun toggleFavourite(stickerId: String) {
        dao.toggleFavourite(stickerId, nowIso())
    }

    override suspend fun recordUsage(stickerId: String) {
        dao.recordUsage(stickerId, nowIso())
    }

    override suspend fun renameSticker(stickerId: String, newName: String) {
        db.withTransaction {
            dao.renameSticker(stickerId, newName.trim(), nowIso())
            syncFtsRow(stickerId)
        }
    }

    override suspend fun addTag(stickerId: String, tag: String) {
        val clean = tag.trim().lowercase()
        if (clean.isBlank()) return
        db.withTransaction {
            dao.insertTag(StickerTagEntity(stickerId, clean))
            syncFtsRow(stickerId)
        }
    }

    override suspend fun removeTag(stickerId: String, tag: String) {
        db.withTransaction {
            dao.deleteTag(stickerId, tag.trim().lowercase())
            syncFtsRow(stickerId)
        }
    }

    override suspend fun createCollection(name: String, description: String?): Collection {
        val now = nowIso()
        val entity = CollectionEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            description = description?.trim(),
            createdAt = now,
            updatedAt = now
        )
        dao.insertCollection(entity)
        return entity.toDomain()
    }

    override suspend fun addStickerToCollection(collectionId: String, stickerId: String) {
        db.withTransaction {
            dao.insertCollectionItem(
                CollectionItemEntity(
                    collectionId = collectionId,
                    stickerId = stickerId,
                    position = 0,
                    addedAt = nowIso()
                )
            )
            syncFtsRow(stickerId)
        }
    }

    override suspend fun removeStickerFromCollection(collectionId: String, stickerId: String) {
        db.withTransaction {
            dao.deleteCollectionItem(collectionId, stickerId)
            syncFtsRow(stickerId)
        }
    }

    override suspend fun getCollectionIdsForSticker(stickerId: String): List<String> =
        dao.getCollectionIdsForSticker(stickerId)

    override suspend fun softDeleteSticker(stickerId: String) {
        db.withTransaction {
            dao.softDeleteSticker(stickerId, nowIso())
            dao.executeRaw(SimpleSQLiteQuery("DELETE FROM sticker_fts WHERE sticker_id = ?", arrayOf(stickerId)))
        }
    }

    /**
     * Explicit orphan asset GC (Section 15):
     * Only deletes `assets` rows & unlinks `assets/original/` files when `COUNT(*) FROM stickers == 0`.
     */
    override suspend fun emptyTrashAndCollectOrphans(): Int {
        var collected = 0
        val orphanPaths = mutableListOf<String>()
        db.withTransaction {
            dao.deleteSoftDeletedStickers()
            val orphans = dao.getOrphanAssets()
            for (asset in orphans) {
                if (dao.countStickersForAsset(asset.id) == 0) {
                    dao.deleteAssetById(asset.id)
                    orphanPaths.add(asset.internalPath)
                    collected++
                }
            }
        }
        for (path in orphanPaths) {
            fileStore.deleteOrphanOriginal(path)
        }
        return collected
    }

    override suspend fun rebuildFtsIndex() {
        db.withTransaction {
            dao.executeRaw(SimpleSQLiteQuery("DELETE FROM sticker_fts"))
            val active = dao.getAllActiveStickers()
            for (sticker in active) {
                syncFtsRow(sticker.id)
            }
        }
    }

    suspend fun syncFtsRow(stickerId: String) {
        val sticker = dao.getStickerById(stickerId) ?: return
        dao.executeRaw(SimpleSQLiteQuery("DELETE FROM sticker_fts WHERE sticker_id = ?", arrayOf(stickerId)))
        if (sticker.isDeleted == 1) return
        val packName = sticker.packId?.let { dao.getPackById(it)?.name }.orEmpty()
        val tags = dao.getTagsForSticker(stickerId).joinToString(" ")
        val collections = dao.getCollectionNamesForSticker(stickerId).joinToString(" ")
        dao.executeRaw(
            SimpleSQLiteQuery(
                "INSERT INTO sticker_fts(sticker_id, display_name, pack_name, tags, collections) VALUES (?, ?, ?, ?, ?)",
                arrayOf(sticker.id, sticker.displayName, packName, tags, collections)
            )
        )
    }

    private suspend fun searchIdsFts(sanitizedQuery: String): List<String> {
        return dao.searchStickerIdsFts(
            SimpleSQLiteQuery(
                "SELECT sticker_id FROM sticker_fts WHERE sticker_fts MATCH ? LIMIT 200",
                arrayOf(sanitizedQuery)
            )
        )
    }

    private suspend fun hydrateSticker(entity: StickerEntity): StickerWithAsset? {
        val asset = dao.getAssetById(entity.assetId) ?: return null
        val packName = entity.packId?.let { dao.getPackById(it)?.name }
        val tags = dao.getTagsForSticker(entity.id)
        val renditions = dao.getRenditionsForAsset(asset.id)
        val thumb = renditions.firstOrNull { it.renditionType == RenditionType.THUMBNAIL.value }?.relativePath
        val kbPreview = renditions.firstOrNull { it.renditionType == RenditionType.KEYBOARD_PREVIEW.value }?.relativePath
        return StickerWithAsset(
            sticker = entity.toDomain(),
            asset = asset.toDomain(),
            packName = packName,
            tags = tags,
            thumbnailPath = thumb,
            keyboardPreviewPath = kbPreview
        )
    }

    companion object {
        fun nowIso(): String = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
    }
}

@Singleton
class ImportRepositoryImpl @Inject constructor(
    private val db: StickerHubDatabase,
    private val fileStore: FileStore
) : ImportRepository {
    private val jobDao = db.importJobDao()

    override fun observeJob(jobId: String): Flow<ImportJob?> =
        jobDao.observeJob(jobId).map { it?.toDomain() }

    override fun observeJobItems(jobId: String): Flow<List<ImportJobItem>> =
        jobDao.observeJobItems(jobId).map { list -> list.map { it.toDomain() } }

    override fun observeRecentJobs(): Flow<List<ImportJob>> =
        jobDao.observeRecentJobs().map { list -> list.map { it.toDomain() } }

    override suspend fun reconcileInterruptedJobs() {
        jobDao.markRunningJobsPaused()
        val activeIds = jobDao.getActiveJobIds().toSet()
        fileStore.cleanStaleTempFolders(activeIds)
    }
}

@Singleton
class StorageCleanupRepositoryImpl @Inject constructor(
    private val db: StickerHubDatabase,
    private val fileStore: FileStore
) : StorageCleanupRepository {
    override suspend fun getStorageStats(): StorageStats {
        val breakdown = fileStore.computeStorageBreakdown()
        return StorageStats(
            originalsBytes = breakdown["originals"] ?: 0L,
            renditionsBytes = breakdown["renditions"] ?: 0L,
            thumbnailsBytes = breakdown["thumbnails"] ?: 0L,
            tempBytes = breakdown["temp"] ?: 0L,
            totalStickers = db.stickerDao().countActiveStickers(),
            totalAssets = db.stickerDao().countAssets()
        )
    }

    override suspend fun clearRegenerableCaches(): Long {
        val activeIds = db.importJobDao().getActiveJobIds().toSet()
        return fileStore.clearRegenerableCaches(activeIds)
    }

    override suspend fun deleteAllAppDataConfirmed() {
        db.stickerDao().executeRaw(SimpleSQLiteQuery("DELETE FROM sticker_fts"))
        db.stickerDao().executeRaw(SimpleSQLiteQuery("DELETE FROM collection_items"))
        db.stickerDao().executeRaw(SimpleSQLiteQuery("DELETE FROM sticker_tags"))
        db.stickerDao().executeRaw(SimpleSQLiteQuery("DELETE FROM stickers"))
        db.stickerDao().executeRaw(SimpleSQLiteQuery("DELETE FROM assets"))
        db.clearAllTables()
        fileStore.wipeAllDataForUserReset()
    }
}

fun AssetEntity.toDomain() = Asset(
    id = id,
    sha256 = sha256,
    internalPath = internalPath,
    mimeType = mimeType,
    fileSize = fileSize,
    width = width,
    height = height,
    isAnimated = isAnimated == 1,
    frameCount = frameCount,
    durationMs = durationMs,
    createdAt = createdAt
)

fun StickerPackEntity.toDomain() = StickerPack(
    id = id,
    name = name,
    sourcePlatform = sourcePlatform,
    sourceIdentifier = sourceIdentifier,
    publisher = publisher,
    coverStickerId = coverStickerId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun StickerEntity.toDomain() = Sticker(
    id = id,
    assetId = assetId,
    packId = packId,
    displayName = displayName,
    isFavourite = isFavourite == 1,
    isDeleted = isDeleted == 1,
    usageCount = usageCount,
    lastUsedAt = lastUsedAt,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CollectionEntity.toDomain() = Collection(
    id = id,
    name = name,
    description = description,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun ImportJobEntity.toDomain() = ImportJob(
    id = id,
    sourceType = sourceType,
    status = runCatching { ImportJobStatus.valueOf(status) }.getOrDefault(ImportJobStatus.FAILED),
    totalItems = totalItems,
    processedItems = processedItems,
    failedItems = failedItems,
    createdAt = createdAt,
    completedAt = completedAt
)

fun ImportJobItemEntity.toDomain() = ImportJobItem(
    id = id,
    jobId = jobId,
    sourceLabel = sourceLabel,
    status = status,
    errorCode = errorCode,
    assetId = assetId
)
