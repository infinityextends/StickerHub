package com.stickerhub.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.AssetSourceEntity
import com.stickerhub.core.data.db.entity.CollectionEntity
import com.stickerhub.core.data.db.entity.CollectionItemEntity
import com.stickerhub.core.data.db.entity.ImportJobEntity
import com.stickerhub.core.data.db.entity.ImportJobItemEntity
import com.stickerhub.core.data.db.entity.RenditionEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.db.entity.StickerPackEntity
import com.stickerhub.core.data.db.entity.StickerTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerDao {
    @Query("SELECT * FROM assets WHERE sha256 = :sha256 LIMIT 1")
    suspend fun getAssetBySha256(sha256: String): AssetEntity?

    @Query("SELECT * FROM assets WHERE id = :assetId LIMIT 1")
    suspend fun getAssetById(assetId: String): AssetEntity?

    @Query("SELECT * FROM assets")
    suspend fun getAllAssets(): List<AssetEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAsset(asset: AssetEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssetSource(source: AssetSourceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPack(pack: StickerPackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSticker(sticker: StickerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRendition(rendition: RenditionEntity)

    @Query("SELECT * FROM stickers WHERE is_deleted = 0 ORDER BY created_at DESC")
    fun observeActiveStickers(): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE is_deleted = 0 AND is_favourite = 1 ORDER BY updated_at DESC")
    fun observeFavouriteStickers(): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE is_deleted = 0 AND last_used_at IS NOT NULL ORDER BY last_used_at DESC LIMIT :limit")
    fun observeRecentStickers(limit: Int): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE is_deleted = 0 AND pack_id = :packId ORDER BY created_at ASC")
    fun observeStickersByPack(packId: String): Flow<List<StickerEntity>>

    @Query("SELECT * FROM sticker_packs ORDER BY updated_at DESC")
    fun observePacks(): Flow<List<StickerPackEntity>>

    @Query("SELECT * FROM sticker_packs")
    suspend fun getAllPacks(): List<StickerPackEntity>

    @Query("SELECT * FROM sticker_packs WHERE id = :packId LIMIT 1")
    suspend fun getPackById(packId: String): StickerPackEntity?

    @Query("SELECT * FROM stickers WHERE id = :stickerId LIMIT 1")
    suspend fun getStickerById(stickerId: String): StickerEntity?

    @Query("SELECT * FROM stickers")
    suspend fun getAllStickers(): List<StickerEntity>

    @Query("SELECT * FROM stickers WHERE is_deleted = 0")
    suspend fun getAllActiveStickers(): List<StickerEntity>

    @Query("UPDATE stickers SET is_favourite = CASE WHEN is_favourite = 1 THEN 0 ELSE 1 END, updated_at = :now WHERE id = :stickerId")
    suspend fun toggleFavourite(stickerId: String, now: String)

    @Query("UPDATE stickers SET usage_count = usage_count + 1, last_used_at = :now, updated_at = :now WHERE id = :stickerId")
    suspend fun recordUsage(stickerId: String, now: String)

    @Query("UPDATE stickers SET display_name = :newName, updated_at = :now WHERE id = :stickerId")
    suspend fun renameSticker(stickerId: String, newName: String, now: String)

    @Query("UPDATE stickers SET is_deleted = 1, updated_at = :now WHERE id = :stickerId")
    suspend fun softDeleteSticker(stickerId: String, now: String)

    @Query("DELETE FROM stickers WHERE is_deleted = 1")
    suspend fun deleteSoftDeletedStickers()

    @Query("SELECT * FROM assets WHERE id NOT IN (SELECT DISTINCT asset_id FROM stickers)")
    suspend fun getOrphanAssets(): List<AssetEntity>

    @Query("SELECT COUNT(*) FROM stickers WHERE asset_id = :assetId")
    suspend fun countStickersForAsset(assetId: String): Int

    @Query("DELETE FROM assets WHERE id = :assetId")
    suspend fun deleteAssetById(assetId: String)

    @Query("SELECT COUNT(*) FROM assets")
    suspend fun countAssets(): Int

    @Query("SELECT COUNT(*) FROM stickers WHERE is_deleted = 0")
    suspend fun countActiveStickers(): Int

    @Query("SELECT * FROM renditions WHERE asset_id = :assetId")
    suspend fun getRenditionsForAsset(assetId: String): List<RenditionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: StickerTagEntity)

    @Query("DELETE FROM sticker_tags WHERE sticker_id = :stickerId AND tag = :tag")
    suspend fun deleteTag(stickerId: String, tag: String)

    @Query("SELECT tag FROM sticker_tags WHERE sticker_id = :stickerId")
    suspend fun getTagsForSticker(stickerId: String): List<String>

    @Query("SELECT * FROM sticker_tags")
    suspend fun getAllTags(): List<StickerTagEntity>

    @Query("SELECT * FROM collections ORDER BY updated_at DESC")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections")
    suspend fun getAllCollections(): List<CollectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollectionItem(item: CollectionItemEntity)

    @Query("DELETE FROM collection_items WHERE collection_id = :collectionId AND sticker_id = :stickerId")
    suspend fun deleteCollectionItem(collectionId: String, stickerId: String)

    @Query("SELECT collection_id FROM collection_items WHERE sticker_id = :stickerId")
    suspend fun getCollectionIdsForSticker(stickerId: String): List<String>

    @Query("SELECT * FROM collection_items")
    suspend fun getAllCollectionItems(): List<CollectionItemEntity>

    @Query("SELECT c.name FROM collections c INNER JOIN collection_items ci ON c.id = ci.collection_id WHERE ci.sticker_id = :stickerId")
    suspend fun getCollectionNamesForSticker(stickerId: String): List<String>

    @Query("SELECT s.* FROM stickers s INNER JOIN collection_items ci ON s.id = ci.sticker_id WHERE ci.collection_id = :collectionId AND s.is_deleted = 0 ORDER BY ci.position ASC")
    fun observeCollectionStickers(collectionId: String): Flow<List<StickerEntity>>

    @RawQuery
    suspend fun searchStickerIdsFts(query: SupportSQLiteQuery): List<String>

    @RawQuery
    suspend fun executeRaw(query: SupportSQLiteQuery): Int
}

@Dao
interface ImportJobDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJob(job: ImportJobEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJobItem(item: ImportJobItemEntity)

    @Query("SELECT * FROM import_jobs WHERE id = :jobId LIMIT 1")
    fun observeJob(jobId: String): Flow<ImportJobEntity?>

    @Query("SELECT * FROM import_job_items WHERE job_id = :jobId")
    fun observeJobItems(jobId: String): Flow<List<ImportJobItemEntity>>

    @Query("SELECT * FROM import_jobs ORDER BY created_at DESC LIMIT 20")
    fun observeRecentJobs(): Flow<List<ImportJobEntity>>

    @Query("UPDATE import_jobs SET status = 'PAUSED_RECOVERABLE' WHERE status = 'RUNNING'")
    suspend fun markRunningJobsPaused()

    @Query("SELECT id FROM import_jobs WHERE status IN ('QUEUED', 'RUNNING')")
    suspend fun getActiveJobIds(): List<String>
}
