package com.stickerhub.core.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "assets",
    indices = [
        Index(value = ["sha256"], unique = true),
        Index(value = ["internal_path"], unique = true)
    ]
)
data class AssetEntity(
    @PrimaryKey val id: String,
    val sha256: String,
    @ColumnInfo(name = "internal_path") val internalPath: String,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    val width: Int,
    val height: Int,
    @ColumnInfo(name = "is_animated") val isAnimated: Int = 0,
    @ColumnInfo(name = "frame_count") val frameCount: Int = 1,
    @ColumnInfo(name = "duration_ms") val durationMs: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(tableName = "sticker_packs")
data class StickerPackEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "source_platform") val sourcePlatform: String,
    @ColumnInfo(name = "source_identifier") val sourceIdentifier: String? = null,
    val publisher: String? = null,
    @ColumnInfo(name = "cover_sticker_id") val coverStickerId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "stickers",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["asset_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["pack_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["asset_id"]),
        Index(value = ["pack_id"]),
        Index(value = ["is_deleted", "is_favourite", "last_used_at"])
    ]
)
data class StickerEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "asset_id") val assetId: String,
    @ColumnInfo(name = "pack_id") val packId: String? = null,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "is_favourite") val isFavourite: Int = 0,
    @ColumnInfo(name = "is_deleted") val isDeleted: Int = 0,
    @ColumnInfo(name = "usage_count") val usageCount: Int = 0,
    @ColumnInfo(name = "last_used_at") val lastUsedAt: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "collection_items",
    primaryKeys = ["collection_id", "sticker_id"],
    indices = [Index(value = ["sticker_id"])],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collection_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StickerEntity::class,
            parentColumns = ["id"],
            childColumns = ["sticker_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CollectionItemEntity(
    @ColumnInfo(name = "collection_id") val collectionId: String,
    @ColumnInfo(name = "sticker_id") val stickerId: String,
    val position: Int = 0,
    @ColumnInfo(name = "added_at") val addedAt: String
)

@Entity(
    tableName = "sticker_tags",
    primaryKeys = ["sticker_id", "tag"],
    foreignKeys = [
        ForeignKey(
            entity = StickerEntity::class,
            parentColumns = ["id"],
            childColumns = ["sticker_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tag"])]
)
data class StickerTagEntity(
    @ColumnInfo(name = "sticker_id") val stickerId: String,
    val tag: String
)

@Entity(
    tableName = "asset_sources",
    indices = [Index(value = ["asset_id"])],
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["asset_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class AssetSourceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "asset_id") val assetId: String,
    @ColumnInfo(name = "source_type") val sourceType: String,
    @ColumnInfo(name = "source_name") val sourceName: String? = null,
    @ColumnInfo(name = "imported_at") val importedAt: String
)

@Entity(
    tableName = "renditions",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["asset_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["relative_path"], unique = true),
        Index(value = ["asset_id", "rendition_type", "engine_version"], unique = true)
    ]
)
data class RenditionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "asset_id") val assetId: String,
    @ColumnInfo(name = "rendition_type") val renditionType: String,
    @ColumnInfo(name = "mime_type") val mimeType: String,
    @ColumnInfo(name = "relative_path") val relativePath: String,
    val width: Int,
    val height: Int,
    @ColumnInfo(name = "file_size") val fileSize: Long,
    @ColumnInfo(name = "engine_version") val engineVersion: String,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(tableName = "import_jobs")
data class ImportJobEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "source_type") val sourceType: String,
    val status: String,
    @ColumnInfo(name = "total_items") val totalItems: Int = 0,
    @ColumnInfo(name = "processed_items") val processedItems: Int = 0,
    @ColumnInfo(name = "failed_items") val failedItems: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "completed_at") val completedAt: String? = null
)

@Entity(
    tableName = "import_job_items",
    indices = [
        Index(value = ["job_id"]),
        Index(value = ["asset_id"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = ImportJobEntity::class,
            parentColumns = ["id"],
            childColumns = ["job_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["asset_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class ImportJobItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "job_id") val jobId: String,
    @ColumnInfo(name = "source_label") val sourceLabel: String,
    val status: String,
    @ColumnInfo(name = "error_code") val errorCode: String? = null,
    @ColumnInfo(name = "asset_id") val assetId: String? = null
)
