package com.stickerhub.core.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.CollectionEntity
import com.stickerhub.core.data.db.entity.CollectionItemEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.db.entity.StickerPackEntity
import com.stickerhub.core.data.db.entity.StickerTagEntity
import com.stickerhub.core.data.repository.StickerRepositoryImpl
import com.stickerhub.core.data.repository.toDomain
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.Asset
import com.stickerhub.core.domain.model.Collection
import com.stickerhub.core.domain.model.CollectionItem
import com.stickerhub.core.domain.model.ResourceBudgets
import com.stickerhub.core.domain.model.RestoreMode
import com.stickerhub.core.domain.model.RestorePreview
import com.stickerhub.core.domain.model.Sticker
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import com.stickerhub.core.domain.model.StickerPack
import com.stickerhub.core.domain.repository.BackupRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: StickerHubDatabase,
    private val fileStore: FileStore,
    private val stickerRepository: StickerRepositoryImpl
) : BackupRepository {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    override suspend fun exportBackup(destinationUriString: String): Result<String> = runCatching {
        val uri = Uri.parse(destinationUriString)
        val outStream = context.contentResolver.openOutputStream(uri)
            ?: error("Unable to open destination URI for backup")
        outStream.use { exportToStream(it) }
        destinationUriString
    }

    suspend fun exportToStream(outputStream: OutputStream) {
        val dao = db.stickerDao()
        val assets = dao.getAllAssets().map { it.toDomain() }
        val packs = dao.getAllPacks().map { it.toDomain() }
        val stickers = dao.getAllStickers().filter { it.isDeleted == 0 }.map { it.toDomain() }
        val collections = dao.getAllCollections().map { it.toDomain() }
        val collectionItems = dao.getAllCollectionItems().map {
            CollectionItem(it.collectionId, it.stickerId, it.position, it.addedAt)
        }
        val tags = dao.getAllTags().map { BackupTag(it.stickerId, it.tag) }

        val manifest = ArchiveManifestV1(
            schemaVersion = 1,
            appVersion = "1.0.0-mvp",
            platform = "android",
            createdAt = StickerRepositoryImpl.nowIso(),
            counts = ManifestCounts(
                assets = assets.size,
                packs = packs.size,
                stickers = stickers.size,
                collections = collections.size,
                tags = tags.size
            )
        )

        val checksums = linkedMapOf<String, String>()
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
            writeJsonEntry(zos, "manifest.json", json.encodeToString(manifest), null)
            writeJsonEntry(zos, "metadata/assets.json", json.encodeToString(assets), checksums)
            writeJsonEntry(zos, "metadata/packs.json", json.encodeToString(packs), checksums)
            writeJsonEntry(zos, "metadata/stickers.json", json.encodeToString(stickers), checksums)
            writeJsonEntry(zos, "metadata/collections.json", json.encodeToString(collections), checksums)
            writeJsonEntry(zos, "metadata/collection_items.json", json.encodeToString(collectionItems), checksums)
            writeJsonEntry(zos, "metadata/tags.json", json.encodeToString(tags), checksums)

            for (asset in assets) {
                val orig = fileStore.originalFile(asset.internalPath)
                if (orig.exists()) {
                    val ext = asset.internalPath.substringAfterLast('.', "bin")
                    val entryPath = "assets/originals/${asset.sha256}.$ext"
                    zos.putNextEntry(ZipEntry(entryPath))
                    FileInputStream(orig).use { it.copyTo(zos) }
                    zos.closeEntry()
                    checksums[entryPath] = FileStore.sha256Hex(orig)
                }
            }

            writeJsonEntry(zos, "checksums/sha256.json", json.encodeToString(checksums), null)
        }
    }

    override suspend fun previewBackup(sourceUriString: String): Result<RestorePreview> = runCatching {
        val uri = Uri.parse(sourceUriString)
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Unable to open backup URI")
        input.use { previewFromStream(it) }
    }

    suspend fun previewFromStream(inputStream: InputStream): RestorePreview {
        val staging = File(fileStore.backupsDir, "preview_${UUID.randomUUID()}")
        try {
            extractAndVerifyArchive(inputStream, staging)
            val parsed = readParsedArchive(staging)
            val dao = db.stickerDao()
            var duplicates = 0
            var newStickers = 0
            for (sticker in parsed.stickers) {
                val asset = parsed.assets.firstOrNull { it.id == sticker.assetId }
                if (asset != null && dao.getAssetBySha256(asset.sha256) != null) {
                    duplicates++
                } else {
                    newStickers++
                }
            }
            return RestorePreview(
                schemaVersion = parsed.manifest.schemaVersion,
                sourcePlatform = parsed.manifest.platform,
                newStickersCount = newStickers,
                existingDuplicatesCount = duplicates,
                collectionsCount = parsed.collections.size,
                packsCount = parsed.packs.size
            )
        } finally {
            staging.deleteRecursively()
        }
    }

    override suspend fun restoreBackup(sourceUriString: String, mode: RestoreMode): Result<RestorePreview> = runCatching {
        val uri = Uri.parse(sourceUriString)
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Unable to open backup URI")
        input.use { restoreFromStream(it, mode) }
    }

    suspend fun restoreFromStream(inputStream: InputStream, mode: RestoreMode = RestoreMode.MERGE_NON_DESTRUCTIVE): RestorePreview {
        val staging = File(fileStore.backupsDir, "restore_${UUID.randomUUID()}")
        try {
            extractAndVerifyArchive(inputStream, staging)
            val parsed = readParsedArchive(staging)
            val dao = db.stickerDao()

            var newStickers = 0
            var duplicates = 0
            val assetIdRemap = mutableMapOf<String, String>()

            // Promote any new asset binaries before DB transaction
            val promotedAssets = mutableListOf<AssetEntity>()
            for (asset in parsed.assets) {
                val existing = dao.getAssetBySha256(asset.sha256)
                if (existing != null) {
                    assetIdRemap[asset.id] = existing.id
                    duplicates++
                } else {
                    val ext = asset.internalPath.substringAfterLast('.', "png")
                    val stagedAsset = File(staging, "assets/originals/${asset.sha256}.$ext")
                    if (stagedAsset.exists()) {
                        val relPath = fileStore.promoteToOriginal(stagedAsset, asset.sha256, ext)
                        assetIdRemap[asset.id] = asset.id
                        promotedAssets.add(
                            AssetEntity(
                                id = asset.id,
                                sha256 = asset.sha256,
                                internalPath = relPath,
                                mimeType = asset.mimeType,
                                fileSize = asset.fileSize,
                                width = asset.width,
                                height = asset.height,
                                isAnimated = if (asset.isAnimated) 1 else 0,
                                frameCount = asset.frameCount,
                                durationMs = asset.durationMs,
                                createdAt = asset.createdAt
                            )
                        )
                    }
                }
            }

            db.withTransaction {
                for (assetEntity in promotedAssets) {
                    dao.insertAsset(assetEntity)
                }
                for (pack in parsed.packs) {
                    if (dao.getPackById(pack.id) == null) {
                        dao.insertPack(
                            StickerPackEntity(
                                id = pack.id,
                                name = pack.name,
                                sourcePlatform = pack.sourcePlatform,
                                sourceIdentifier = pack.sourceIdentifier,
                                publisher = pack.publisher,
                                coverStickerId = pack.coverStickerId,
                                createdAt = pack.createdAt,
                                updatedAt = pack.updatedAt
                            )
                        )
                    }
                }
                for (sticker in parsed.stickers) {
                    val mappedAssetId = assetIdRemap[sticker.assetId] ?: continue
                    if (dao.getStickerById(sticker.id) == null) {
                        dao.insertSticker(
                            StickerEntity(
                                id = sticker.id,
                                assetId = mappedAssetId,
                                packId = sticker.packId,
                                displayName = sticker.displayName,
                                isFavourite = if (sticker.isFavourite) 1 else 0,
                                isDeleted = 0,
                                usageCount = sticker.usageCount,
                                lastUsedAt = sticker.lastUsedAt,
                                createdAt = sticker.createdAt,
                                updatedAt = sticker.updatedAt
                            )
                        )
                        newStickers++
                    }
                }
                for (col in parsed.collections) {
                    dao.insertCollection(
                        CollectionEntity(
                            id = col.id,
                            name = col.name,
                            description = col.description,
                            createdAt = col.createdAt,
                            updatedAt = col.updatedAt
                        )
                    )
                }
                for (item in parsed.collectionItems) {
                    dao.insertCollectionItem(
                        CollectionItemEntity(
                            collectionId = item.collectionId,
                            stickerId = item.stickerId,
                            position = item.position,
                            addedAt = item.addedAt
                        )
                    )
                }
                for (tag in parsed.tags) {
                    dao.insertTag(StickerTagEntity(tag.stickerId, tag.tag))
                }
            }

            stickerRepository.rebuildFtsIndex()

            return RestorePreview(
                schemaVersion = parsed.manifest.schemaVersion,
                sourcePlatform = parsed.manifest.platform,
                newStickersCount = newStickers,
                existingDuplicatesCount = duplicates,
                collectionsCount = parsed.collections.size,
                packsCount = parsed.packs.size
            )
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun extractAndVerifyArchive(inputStream: InputStream, stagingDir: File) {
        stagingDir.mkdirs()
        val baseCanonical = stagingDir.canonicalFile
        var entryCount = 0
        var totalBytes = 0L

        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.isDirectory) {
                    entry = zis.nextEntry
                    continue
                }
                entryCount++
                if (entryCount > ResourceBudgets.MAX_ZIP_ENTRIES) {
                    throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT)
                }
                val name = entry.name
                if (name.startsWith("/") || name.startsWith("\\") || name.split('/', '\\').any { it == ".." }) {
                    throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL)
                }
                val outFile = File(baseCanonical, name).canonicalFile
                if (!outFile.path.startsWith(baseCanonical.path + File.separator)) {
                    throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL)
                }
                outFile.parentFile?.mkdirs()
                val buf = ByteArray(8192)
                FileOutputStream(outFile).use { out ->
                    var read: Int
                    while (zis.read(buf).also { read = it } != -1) {
                        totalBytes += read
                        if (totalBytes > ResourceBudgets.MAX_ZIP_DECOMPRESSED_BYTES) {
                            throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT)
                        }
                        out.write(buf, 0, read)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        // Verify checksums/sha256.json BEFORE touching live DB (Section 22)
        val checksumsFile = File(stagingDir, "checksums/sha256.json")
        if (!checksumsFile.exists()) {
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA, "Missing checksums/sha256.json")
        }
        val expectedChecksums = json.decodeFromString<Map<String, String>>(checksumsFile.readText())
        for ((relPath, expectedSha) in expectedChecksums) {
            val target = File(baseCanonical, relPath).canonicalFile
            if (!target.path.startsWith(baseCanonical.path + File.separator) || !target.exists()) {
                throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA, "Missing file in backup: $relPath")
            }
            val actualSha = FileStore.sha256Hex(target)
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA, "Checksum mismatch for $relPath")
            }
        }
    }

    private data class ParsedArchive(
        val manifest: ArchiveManifestV1,
        val assets: List<Asset>,
        val packs: List<StickerPack>,
        val stickers: List<Sticker>,
        val collections: List<Collection>,
        val collectionItems: List<CollectionItem>,
        val tags: List<BackupTag>
    )

    private fun readParsedArchive(stagingDir: File): ParsedArchive {
        val manifest = json.decodeFromString<ArchiveManifestV1>(File(stagingDir, "manifest.json").readText())
        if (manifest.schemaVersion > 1) {
            throw StickerHubException(StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT, "Unsupported backup schema v${manifest.schemaVersion}")
        }
        return ParsedArchive(
            manifest = manifest,
            assets = json.decodeFromString(File(stagingDir, "metadata/assets.json").readText()),
            packs = json.decodeFromString(File(stagingDir, "metadata/packs.json").readText()),
            stickers = json.decodeFromString(File(stagingDir, "metadata/stickers.json").readText()),
            collections = json.decodeFromString(File(stagingDir, "metadata/collections.json").readText()),
            collectionItems = json.decodeFromString(File(stagingDir, "metadata/collection_items.json").readText()),
            tags = json.decodeFromString(File(stagingDir, "metadata/tags.json").readText())
        )
    }

    private fun writeJsonEntry(
        zos: ZipOutputStream,
        entryName: String,
        content: String,
        checksums: MutableMap<String, String>?
    ) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(bytes)
        zos.closeEntry()
        if (checksums != null) {
            val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            checksums[entryName] = sha
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupBindsModule {
    @Binds
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository
}
