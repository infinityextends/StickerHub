package com.stickerhub.core.importer

import androidx.room.withTransaction
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.AssetSourceEntity
import com.stickerhub.core.data.db.entity.ImportJobEntity
import com.stickerhub.core.data.db.entity.ImportJobItemEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.db.entity.StickerPackEntity
import com.stickerhub.core.data.repository.StickerRepositoryImpl
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.ImportJobStatus
import com.stickerhub.core.domain.model.ResourceBudgets
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import com.stickerhub.core.media.MediaValidator
import com.stickerhub.core.media.RenditionGenerator
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class StagedImportInput(
    val sourceLabel: String,
    val openStream: () -> InputStream
)

/**
 * Implements the 7-step Zero-Data-Loss Import & Commit Sequence (Section 10).
 * Isolates per-item failures in `import_job_items` so one bad file never aborts a pack.
 */
@Singleton
class ImportPipeline @Inject constructor(
    private val db: StickerHubDatabase,
    private val fileStore: FileStore,
    private val mediaValidator: MediaValidator,
    private val renditionGenerator: RenditionGenerator,
    private val stickerRepository: StickerRepositoryImpl
) {
    private val stickerDao = db.stickerDao()
    private val jobDao = db.importJobDao()

    suspend fun runImportJob(
        sourceType: String,
        packName: String,
        inputs: List<StagedImportInput>
    ): String {
        val jobId = UUID.randomUUID().toString()
        val now = StickerRepositoryImpl.nowIso()
        val packId = UUID.randomUUID().toString()

        jobDao.insertJob(
            ImportJobEntity(
                id = jobId,
                sourceType = sourceType,
                status = ImportJobStatus.RUNNING.name,
                totalItems = inputs.size,
                processedItems = 0,
                failedItems = 0,
                createdAt = now
            )
        )

        var processed = 0
        var failed = 0
        var packCreated = false

        try {
            for (input in inputs) {
                val itemId = UUID.randomUUID().toString()
                val stagedFile = fileStore.stagingFile(jobId, itemId)
                try {
                    // 1. Stage with bounded copy
                    stageBounded(input.openStream(), stagedFile, ResourceBudgets.MAX_GIF_BYTES)

                    // 2. Validate magic bytes, dimensions, frames & compute SHA-256
                    val metadata = mediaValidator.validate(stagedFile)

                    // 3. Deduplicate by SHA-256
                    val existingAsset = stickerDao.getAssetBySha256(metadata.sha256)
                    val assetId = existingAsset?.id ?: UUID.randomUUID().toString()

                    // 4. Promote atomically if new
                    val internalPath = if (existingAsset != null) {
                        existingAsset.internalPath
                    } else {
                        fileStore.promoteToOriginal(stagedFile, metadata.sha256, metadata.format.extension)
                    }

                    // 5. Derive renditions (thumbnail + keyboard_preview)
                    val originalFile = fileStore.originalFile(internalPath)
                    val renditions = if (existingAsset == null) {
                        renditionGenerator.generateForAsset(assetId, originalFile, metadata)
                    } else {
                        emptyList()
                    }

                    // 6. Single SQLite transaction commit
                    val stickerId = UUID.randomUUID().toString()
                    val itemNow = StickerRepositoryImpl.nowIso()
                    val cleanName = input.sourceLabel.substringBeforeLast('.').ifBlank { "Sticker" }

                    db.withTransaction {
                        if (!packCreated) {
                            stickerDao.insertPack(
                                StickerPackEntity(
                                    id = packId,
                                    name = packName,
                                    sourcePlatform = sourceType,
                                    coverStickerId = stickerId,
                                    createdAt = itemNow,
                                    updatedAt = itemNow
                                )
                            )
                            packCreated = true
                        }
                        if (existingAsset == null) {
                            stickerDao.insertAsset(
                                AssetEntity(
                                    id = assetId,
                                    sha256 = metadata.sha256,
                                    internalPath = internalPath,
                                    mimeType = metadata.format.mimeType,
                                    fileSize = metadata.fileSize,
                                    width = metadata.width,
                                    height = metadata.height,
                                    isAnimated = if (metadata.isAnimated) 1 else 0,
                                    frameCount = metadata.frameCount,
                                    durationMs = metadata.durationMs,
                                    createdAt = itemNow
                                )
                            )
                            renditions.forEach { stickerDao.insertRendition(it) }
                        }
                        stickerDao.insertAssetSource(
                            AssetSourceEntity(
                                id = UUID.randomUUID().toString(),
                                assetId = assetId,
                                sourceType = sourceType,
                                sourceName = input.sourceLabel,
                                importedAt = itemNow
                            )
                        )
                        stickerDao.insertSticker(
                            StickerEntity(
                                id = stickerId,
                                assetId = assetId,
                                packId = packId,
                                displayName = cleanName,
                                createdAt = itemNow,
                                updatedAt = itemNow
                            )
                        )
                        stickerRepository.syncFtsRow(stickerId)
                        jobDao.insertJobItem(
                            ImportJobItemEntity(
                                id = itemId,
                                jobId = jobId,
                                sourceLabel = input.sourceLabel,
                                status = "COMPLETED",
                                assetId = assetId
                            )
                        )
                    }
                    processed++
                } catch (e: StickerHubException) {
                    failed++
                    jobDao.insertJobItem(
                        ImportJobItemEntity(
                            id = itemId,
                            jobId = jobId,
                            sourceLabel = input.sourceLabel,
                            status = "FAILED",
                            errorCode = e.code.name
                        )
                    )
                } catch (e: Exception) {
                    failed++
                    jobDao.insertJobItem(
                        ImportJobItemEntity(
                            id = itemId,
                            jobId = jobId,
                            sourceLabel = input.sourceLabel,
                            status = "FAILED",
                            errorCode = StickerHubErrorCode.ERR_CORRUPT_MEDIA.name
                        )
                    )
                } finally {
                    if (stagedFile.exists()) stagedFile.delete()
                }
            }
        } finally {
            // 7. Cleanup temp/<job_id>/ only after loop/transactions finish
            fileStore.deleteJobTemp(jobId)
        }

        val finalStatus = when {
            processed == 0 && failed > 0 -> ImportJobStatus.FAILED
            failed > 0 -> ImportJobStatus.PARTIAL
            else -> ImportJobStatus.COMPLETED
        }
        jobDao.insertJob(
            ImportJobEntity(
                id = jobId,
                sourceType = sourceType,
                status = finalStatus.name,
                totalItems = inputs.size,
                processedItems = processed,
                failedItems = failed,
                createdAt = now,
                completedAt = StickerRepositoryImpl.nowIso()
            )
        )
        return jobId
    }

    private fun stageBounded(input: InputStream, dest: File, maxBytes: Long) {
        var total = 0L
        val buffer = ByteArray(8192)
        input.use { stream ->
            FileOutputStream(dest).use { out ->
                var read: Int
                while (stream.read(buffer).also { read = it } != -1) {
                    total += read
                    if (total > maxBytes) {
                        throw StickerHubException(StickerHubErrorCode.ERR_EXCEEDS_RESOURCE_BUDGET)
                    }
                    out.write(buffer, 0, read)
                }
            }
        }
    }
}
