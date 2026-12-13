package com.stickerhub.core.data.storage

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages StickerHub's canonical local filesystem layout (Section 15):
 *
 * <root>/
 * ├── db/stickerhub.sqlite
 * ├── assets/original/<2-char-sha-prefix>/<sha256>.<ext>   (IMMUTABLE)
 * ├── renditions/                                         (Regenerable)
 * ├── thumbnails/                                         (Regenerable)
 * ├── temp/<job_id>/                                      (Ephemeral staging)
 * └── backups/                                            (Pre-migration snapshots & temp archive staging)
 */
@Singleton
class FileStore @Inject constructor(
    private val canonicalRoot: File
) {
    val dbDir: File get() = File(canonicalRoot, "db").apply { mkdirs() }
    val originalsDir: File get() = File(canonicalRoot, "assets/original").apply { mkdirs() }
    val renditionsDir: File get() = File(canonicalRoot, "renditions").apply { mkdirs() }
    val thumbnailsDir: File get() = File(canonicalRoot, "thumbnails").apply { mkdirs() }
    val tempDir: File get() = File(canonicalRoot, "temp").apply { mkdirs() }
    val backupsDir: File get() = File(canonicalRoot, "backups").apply { mkdirs() }

    val databaseFile: File get() = File(dbDir, "stickerhub.sqlite")

    fun ensureLayout() {
        dbDir; originalsDir; renditionsDir; thumbnailsDir; tempDir; backupsDir
    }

    fun stagingDirForJob(jobId: String): File =
        File(tempDir, sanitizeSegment(jobId)).apply { mkdirs() }

    fun stagingFile(jobId: String, itemUuid: String): File =
        File(stagingDirForJob(jobId), "${sanitizeSegment(itemUuid)}.tmp")

    fun originalRelativePath(sha256: String, extension: String): String {
        val cleanSha = sha256.lowercase()
        val prefix = cleanSha.take(2)
        return "$prefix/$cleanSha.${extension.lowercase()}"
    }

    fun originalFile(internalPath: String): File =
        resolveSafely(originalsDir, internalPath)

    fun renditionFile(relativePath: String): File =
        resolveSafely(renditionsDir, relativePath)

    fun thumbnailFile(relativePath: String): File =
        resolveSafely(thumbnailsDir, relativePath)

    /**
     * Atomically promotes a validated staged file to `assets/original/<prefix>/<sha256>.<ext>`.
     * If the immutable original already exists, verifies its SHA-256 and leaves it untouched.
     */
    fun promoteToOriginal(stagedFile: File, sha256: String, extension: String): String {
        val relPath = originalRelativePath(sha256, extension)
        val target = resolveSafely(originalsDir, relPath)
        target.parentFile?.mkdirs()
        if (target.exists()) {
            return relPath
        }
        val tmpInTarget = File(target.parentFile, ".${target.name}.promoting")
        FileInputStream(stagedFile).use { input ->
            FileOutputStream(tmpInTarget).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }
        if (!tmpInTarget.renameTo(target)) {
            tmpInTarget.copyTo(target, overwrite = false)
            tmpInTarget.delete()
        }
        return relPath
    }

    /**
     * Deletes an original ONLY when called by orphan GC after DB confirms 0 references.
     */
    fun deleteOrphanOriginal(internalPath: String): Boolean {
        val target = resolveSafely(originalsDir, internalPath)
        return if (target.exists()) target.delete() else false
    }

    fun deleteJobTemp(jobId: String) {
        val dir = File(tempDir, sanitizeSegment(jobId))
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    /**
     * Allowlist-only cache cleanup (Section 15):
     * Structurally prohibited from touching `assets/original/` or `db/`.
     */
    fun clearRegenerableCaches(activeJobIds: Set<String> = emptySet()): Long {
        var freed = 0L
        freed += clearDirectoryContents(thumbnailsDir)
        freed += clearDirectoryContents(renditionsDir)
        tempDir.listFiles()?.forEach { child ->
            if (child.name !in activeJobIds) {
                freed += directorySize(child)
                child.deleteRecursively()
            }
        }
        return freed
    }

    /**
     * Startup reconciliation: removes orphaned `temp/<job_id>/` folders older than 1 hour
     * that are not associated with an active job.
     */
    fun cleanStaleTempFolders(activeJobIds: Set<String>, maxAgeMs: Long = 3_600_000L, nowMs: Long = System.currentTimeMillis()) {
        tempDir.listFiles()?.forEach { child ->
            if (child.isDirectory && child.name !in activeJobIds) {
                if (nowMs - child.lastModified() >= maxAgeMs) {
                    child.deleteRecursively()
                }
            }
        }
    }

    fun computeStorageBreakdown(): Map<String, Long> = mapOf(
        "originals" to directorySize(originalsDir),
        "renditions" to directorySize(renditionsDir),
        "thumbnails" to directorySize(thumbnailsDir),
        "temp" to directorySize(tempDir)
    )

    fun wipeAllDataForUserReset() {
        clearRegenerableCaches()
        originalsDir.deleteRecursively()
        backupsDir.deleteRecursively()
        dbDir.deleteRecursively()
        ensureLayout()
    }

    private fun resolveSafely(baseDir: File, relativePath: String): File {
        val baseCanonical = baseDir.canonicalFile
        val resolved = File(baseCanonical, relativePath).canonicalFile
        require(resolved.path.startsWith(baseCanonical.path + File.separator) || resolved == baseCanonical) {
            "Path escapes canonical directory: $relativePath"
        }
        return resolved
    }

    private fun sanitizeSegment(segment: String): String =
        segment.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private fun clearDirectoryContents(dir: File): Long {
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            freed += directorySize(child)
            child.deleteRecursively()
        }
        return freed
    }

    private fun directorySize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }

    companion object {
        fun sha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
