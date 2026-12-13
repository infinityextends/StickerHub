package com.stickerhub.core.importer

import com.stickerhub.core.domain.model.ResourceBudgets
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedZipEntry(
    val sanitizedLabel: String,
    val stagedFile: File
)

/**
 * Hardened ZIP extractor enforcing Section 17 security budgets:
 * - Max 500 entries
 * - Max total decompressed bytes: 250 MB
 * - Max compression ratio: 100:1
 * - Rejects `..`, leading `/`, backslashes, nested `.zip` archives, and encrypted entries.
 */
@Singleton
class ZipSecurityValidator @Inject constructor() {

    fun extractSafely(zipFile: File, stagingDir: File): List<ExtractedZipEntry> {
        if (!zipFile.exists() || zipFile.length() == 0L) {
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        }
        if (hasEncryptedEntryFlag(zipFile)) {
            throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_ENCRYPTED)
        }
        return FileInputStream(zipFile).use { fis ->
            extractStreamSafely(fis, stagingDir)
        }
    }

    fun extractStreamSafely(inputStream: InputStream, stagingDir: File): List<ExtractedZipEntry> {
        stagingDir.mkdirs()
        val baseCanonical = stagingDir.canonicalFile
        val results = mutableListOf<ExtractedZipEntry>()
        var entryCount = 0
        var totalDecompressedBytes = 0L

        try {
            ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    if (entry.isDirectory) {
                        entry = zis.nextEntry
                        continue
                    }
                    entryCount++
                    if (entryCount > ResourceBudgets.MAX_ZIP_ENTRIES) {
                        throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT)
                    }

                    val rawName = entry.name
                    validateEntryPath(rawName)

                    // Reject nested ZIPs (max nesting depth = 1)
                    if (rawName.lowercase().endsWith(".zip")) {
                        throw StickerHubException(StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT)
                    }

                    val safeLabel = File(rawName).name.take(120).ifBlank { "sticker_$entryCount" }
                    val outFile = File(baseCanonical, "${UUID.randomUUID()}.tmp").canonicalFile
                    if (!outFile.path.startsWith(baseCanonical.path + File.separator)) {
                        throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL)
                    }

                    var entryBytes = 0L
                    val buffer = ByteArray(8192)
                    FileOutputStream(outFile).use { out ->
                        var read: Int
                        while (zis.read(buffer).also { read = it } != -1) {
                            entryBytes += read
                            totalDecompressedBytes += read
                            if (totalDecompressedBytes > ResourceBudgets.MAX_ZIP_DECOMPRESSED_BYTES ||
                                entryBytes > ResourceBudgets.MAX_GIF_BYTES
                            ) {
                                throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT)
                            }
                            val compressedSize = entry.compressedSize
                            if (compressedSize > 0L &&
                                (entryBytes.toDouble() / compressedSize.toDouble()) > ResourceBudgets.MAX_ZIP_COMPRESSION_RATIO
                            ) {
                                throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT)
                            }
                            out.write(buffer, 0, read)
                        }
                    }

                    results.add(ExtractedZipEntry(sanitizedLabel = safeLabel, stagedFile = outFile))
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (e: StickerHubException) {
            throw e
        } catch (e: ZipException) {
            val msg = e.message?.lowercase().orEmpty()
            if ("encrypted" in msg) {
                throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_ENCRYPTED, cause = e)
            }
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA, cause = e)
        }
        return results
    }

    private fun validateEntryPath(rawName: String) {
        if (rawName.startsWith("/") || rawName.startsWith("\\") || rawName.contains(":")) {
            throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL)
        }
        val segments = rawName.split('/', '\\')
        if (segments.any { it == ".." }) {
            throw StickerHubException(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL)
        }
    }

    /**
     * Checks local file header general-purpose bit flag bit 0 (0x0001) for encrypted ZIPs.
     */
    private fun hasEncryptedEntryFlag(zipFile: File): Boolean {
        val bytes = zipFile.inputStream().use { input ->
            val buf = ByteArray(minOf(zipFile.length().toInt(), 65536))
            val n = input.read(buf)
            if (n > 0) buf.copyOf(n) else ByteArray(0)
        }
        var idx = 0
        while (idx + 8 < bytes.size) {
            if (bytes[idx] == 0x50.toByte() &&
                bytes[idx + 1] == 0x4B.toByte() &&
                bytes[idx + 2] == 0x03.toByte() &&
                bytes[idx + 3] == 0x04.toByte()
            ) {
                val flags = (bytes[idx + 6].toInt() and 0xFF) or ((bytes[idx + 7].toInt() and 0xFF) shl 8)
                if ((flags and 0x0001) != 0) return true
            }
            idx++
        }
        return false
    }
}
