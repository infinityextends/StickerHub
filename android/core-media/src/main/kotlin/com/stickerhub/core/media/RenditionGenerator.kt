package com.stickerhub.core.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import com.stickerhub.core.data.db.entity.RenditionEntity
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.MediaFormat
import com.stickerhub.core.domain.model.MediaMetadata
import com.stickerhub.core.domain.model.RenditionType
import com.stickerhub.core.domain.model.ResourceBudgets
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates regenerable 256px thumbnails and keyboard previews in `thumbnails/` and `renditions/`.
 * Re-encoding via Bitmap strips EXIF/metadata on renditions while keeping `assets/original/` untouched.
 */
@Singleton
class RenditionGenerator @Inject constructor(
    private val fileStore: FileStore
) {
    companion object {
        const val ENGINE_VERSION = "v1"
    }

    fun generateForAsset(
        assetId: String,
        originalFile: File,
        metadata: MediaMetadata
    ): List<RenditionEntity> {
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
        val results = mutableListOf<RenditionEntity>()

        // 1. Thumbnail (256px WebP/PNG)
        val thumbRel = "${metadata.sha256.take(2)}/${metadata.sha256}_thumb.png"
        val thumbFile = fileStore.thumbnailFile(thumbRel)
        thumbFile.parentFile?.mkdirs()
        val (tw, th) = writeScaledStaticPng(originalFile, thumbFile, metadata, ResourceBudgets.THUMBNAIL_SIZE_PX)
        if (thumbFile.exists() && thumbFile.length() > 0L) {
            results.add(
                RenditionEntity(
                    id = UUID.randomUUID().toString(),
                    assetId = assetId,
                    renditionType = RenditionType.THUMBNAIL.value,
                    mimeType = "image/png",
                    relativePath = thumbRel,
                    width = tw,
                    height = th,
                    fileSize = thumbFile.length(),
                    engineVersion = ENGINE_VERSION,
                    createdAt = now
                )
            )
        }

        // 2. Keyboard preview / deliverable rendition
        val kbExt = metadata.format.extension
        val kbRel = "${metadata.sha256.take(2)}/${metadata.sha256}_kb.$kbExt"
        val kbFile = fileStore.renditionFile(kbRel)
        kbFile.parentFile?.mkdirs()
        if (metadata.isAnimated || metadata.format == MediaFormat.WEBP || metadata.format == MediaFormat.GIF) {
            // Preserve animation bytes into scoped FileProvider-exposed renditions/ directory
            originalFile.copyTo(kbFile, overwrite = true)
            results.add(
                RenditionEntity(
                    id = UUID.randomUUID().toString(),
                    assetId = assetId,
                    renditionType = RenditionType.KEYBOARD_PREVIEW.value,
                    mimeType = metadata.format.mimeType,
                    relativePath = kbRel,
                    width = metadata.width,
                    height = metadata.height,
                    fileSize = kbFile.length(),
                    engineVersion = ENGINE_VERSION,
                    createdAt = now
                )
            )
        } else {
            val (kw, kh) = writeScaledStaticPng(originalFile, kbFile, metadata, 512)
            results.add(
                RenditionEntity(
                    id = UUID.randomUUID().toString(),
                    assetId = assetId,
                    renditionType = RenditionType.KEYBOARD_PREVIEW.value,
                    mimeType = "image/png",
                    relativePath = kbRel,
                    width = kw,
                    height = kh,
                    fileSize = kbFile.length(),
                    engineVersion = ENGINE_VERSION,
                    createdAt = now
                )
            )
        }
        return results
    }

    private fun writeScaledStaticPng(
        source: File,
        dest: File,
        metadata: MediaMetadata,
        maxEdge: Int
    ): Pair<Int, Int> {
        val sampleSize = computeInSampleSize(metadata.width, metadata.height, maxEdge)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawDecoded = BitmapFactory.decodeFile(source.absolutePath, opts)
            ?: return metadata.width to metadata.height
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val decoded = if (orientation != ExifInterface.ORIENTATION_NORMAL && orientation != ExifInterface.ORIENTATION_UNDEFINED) {
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            }
            Bitmap.createBitmap(rawDecoded, 0, 0, rawDecoded.width, rawDecoded.height, m, true).also {
                if (it !== rawDecoded) rawDecoded.recycle()
            }
        } else {
            rawDecoded
        }
        val scale = minOf(1f, maxEdge.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
        val targetW = maxOf(1, (decoded.width * scale).toInt())
        val targetH = maxOf(1, (decoded.height * scale).toInt())
        val scaled = if (targetW != decoded.width || targetH != decoded.height) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        FileOutputStream(dest).use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        scaled.recycle()
        return targetW to targetH
    }

    private fun computeInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        while (width / inSampleSize > reqSize * 2 || height / inSampleSize > reqSize * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
