package com.stickerhub.core.domain.model

import kotlinx.serialization.Serializable

/**
 * Canonical typed error taxonomy matching `spec/error_codes.json`.
 */
enum class StickerHubErrorCode(val retryable: Boolean, val userMessage: String) {
    ERR_UNSUPPORTED_FORMAT(false, "This file format is not supported in StickerHub."),
    ERR_CORRUPT_MEDIA(false, "This file appears damaged or unreadable."),
    ERR_ARCHIVE_PATH_TRAVERSAL(false, "Archive entry blocked due to unsafe file path."),
    ERR_ARCHIVE_BOMB_LIMIT(false, "Archive aborted because it exceeds safe size or compression limits."),
    ERR_ARCHIVE_ENCRYPTED(false, "Password-protected ZIP archives are not supported. Please extract it first."),
    ERR_EXCEEDS_RESOURCE_BUDGET(false, "Sticker exceeds maximum allowed dimensions, frame count, or file size."),
    ERR_STORAGE_FULL(true, "Not enough device storage to complete this import. Free space and retry."),
    ERR_PERMISSION_REVOKED(true, "Access to the selected file was revoked. Please pick the file again.")
}

class StickerHubException(
    val code: StickerHubErrorCode,
    message: String = code.userMessage,
    cause: Throwable? = null
) : Exception(message, cause)

enum class MediaFormat(val mimeType: String, val extension: String) {
    PNG("image/png", "png"),
    WEBP("image/webp", "webp"),
    JPEG("image/jpeg", "jpg"),
    GIF("image/gif", "gif")
}

object ResourceBudgets {
    const val MAX_PNG_BYTES = 15L * 1024 * 1024
    const val MAX_WEBP_BYTES = 15L * 1024 * 1024
    const val MAX_JPEG_BYTES = 15L * 1024 * 1024
    const val MAX_GIF_BYTES = 20L * 1024 * 1024

    const val MAX_STATIC_DIMENSION_PX = 4096
    const val MAX_GIF_DIMENSION_PX = 2048
    const val MAX_ANIMATED_FRAMES = 300

    const val MAX_ZIP_ENTRIES = 500
    const val MAX_ZIP_NESTING_DEPTH = 1
    const val MAX_ZIP_DECOMPRESSED_BYTES = 250L * 1024 * 1024
    const val MAX_ZIP_COMPRESSION_RATIO = 100.0

    const val THUMBNAIL_SIZE_PX = 256
    const val KEYBOARD_PREVIEW_SIZE_PX = 256
}

data class MediaMetadata(
    val format: MediaFormat,
    val width: Int,
    val height: Int,
    val fileSize: Long,
    val isAnimated: Boolean,
    val frameCount: Int,
    val durationMs: Int,
    val sha256: String
)

@Serializable
data class Asset(
    val id: String,
    val sha256: String,
    val internalPath: String,
    val mimeType: String,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val isAnimated: Boolean,
    val frameCount: Int,
    val durationMs: Int,
    val createdAt: String
)

@Serializable
data class StickerPack(
    val id: String,
    val name: String,
    val sourcePlatform: String,
    val sourceIdentifier: String? = null,
    val publisher: String? = null,
    val coverStickerId: String? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class Sticker(
    val id: String,
    val assetId: String,
    val packId: String? = null,
    val displayName: String,
    val isFavourite: Boolean = false,
    val isDeleted: Boolean = false,
    val usageCount: Int = 0,
    val lastUsedAt: String? = null,
    val createdAt: String,
    val updatedAt: String
)

data class StickerWithAsset(
    val sticker: Sticker,
    val asset: Asset,
    val packName: String? = null,
    val tags: List<String> = emptyList(),
    val thumbnailPath: String? = null,
    val keyboardPreviewPath: String? = null
)

@Serializable
data class Collection(
    val id: String,
    val name: String,
    val description: String? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class CollectionItem(
    val collectionId: String,
    val stickerId: String,
    val position: Int,
    val addedAt: String
)

enum class RenditionType(val value: String) {
    THUMBNAIL("thumbnail"),
    KEYBOARD_PREVIEW("keyboard_preview"),
    STATIC_FALLBACK("static_fallback"),
    WHATSAPP_STATIC("whatsapp_static")
}

@Serializable
data class Rendition(
    val id: String,
    val assetId: String,
    val renditionType: String,
    val mimeType: String,
    val relativePath: String,
    val width: Int,
    val height: Int,
    val fileSize: Long,
    val engineVersion: String,
    val createdAt: String
)

enum class ImportJobStatus {
    QUEUED,
    RUNNING,
    PAUSED_RECOVERABLE,
    COMPLETED,
    PARTIAL,
    FAILED,
    CANCELLED
}

@Serializable
data class ImportJob(
    val id: String,
    val sourceType: String,
    val status: ImportJobStatus,
    val totalItems: Int,
    val processedItems: Int,
    val failedItems: Int,
    val createdAt: String,
    val completedAt: String? = null
)

@Serializable
data class ImportJobItem(
    val id: String,
    val jobId: String,
    val sourceLabel: String,
    val status: String,
    val errorCode: String? = null,
    val assetId: String? = null
)

data class StorageStats(
    val originalsBytes: Long,
    val renditionsBytes: Long,
    val thumbnailsBytes: Long,
    val tempBytes: Long,
    val totalStickers: Int,
    val totalAssets: Int
)

enum class LibraryFilter {
    ALL,
    FAVOURITES,
    ANIMATED,
    COLLECTIONS
}

enum class RestoreMode {
    MERGE_NON_DESTRUCTIVE
}

data class RestorePreview(
    val schemaVersion: Int,
    val sourcePlatform: String,
    val newStickersCount: Int,
    val existingDuplicatesCount: Int,
    val collectionsCount: Int,
    val packsCount: Int
)
