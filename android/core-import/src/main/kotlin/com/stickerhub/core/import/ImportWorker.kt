package com.stickerhub.core.importer

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.stickerhub.core.data.storage.FileStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.FileInputStream
import java.util.UUID

@HiltWorker
class ImportWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val importPipeline: ImportPipeline,
    private val zipSecurityValidator: ZipSecurityValidator,
    private val fileStore: FileStore
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uriStrings = inputData.getStringArray(KEY_URIS)?.toList().orEmpty()
        val treeUriString = inputData.getString(KEY_TREE_URI)
        val onlyToday = inputData.getBoolean(KEY_ONLY_TODAY, false)
        val sourceType = inputData.getString(KEY_SOURCE_TYPE) ?: "files"
        val packName = inputData.getString(KEY_PACK_NAME) ?: "Imported Stickers"
        if (uriStrings.isEmpty() && treeUriString.isNullOrBlank()) return Result.failure()

        val startOfTodayMs = java.time.LocalDate.now()
            .atStartOfDay(java.time.ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val stagingJob = "work_${UUID.randomUUID()}"
        return try {
            val inputs = mutableListOf<StagedImportInput>()
            if (!treeUriString.isNullOrBlank()) {
                val treeUri = Uri.parse(treeUriString)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri)
                )
                appContext.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: "sticker"
                        val mime = cursor.getString(2) ?: ""
                        val lastModified = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                        if (onlyToday && lastModified < startOfTodayMs) continue
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        inputs.add(
                            StagedImportInput(name) {
                                appContext.contentResolver.openInputStream(docUri)
                                    ?: error("Unable to open document: $name")
                            }
                        )
                    }
                }
            }
            for (uriStr in uriStrings) {
                val uri = Uri.parse(uriStr)
                val label = resolveDisplayName(uri)
                if (sourceType == "zip" || label.lowercase().endsWith(".zip")) {
                    val tempDir = fileStore.stagingDirForJob(stagingJob)
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val extracted = zipSecurityValidator.extractStreamSafely(stream, tempDir)
                        extracted.forEach { entry ->
                            inputs.add(
                                StagedImportInput(entry.sanitizedLabel) {
                                    FileInputStream(entry.stagedFile)
                                }
                            )
                        }
                    }
                } else {
                    inputs.add(
                        StagedImportInput(label) {
                            appContext.contentResolver.openInputStream(uri)
                                ?: error("Unable to open URI: $label")
                        }
                    )
                }
            }
            val jobId = importPipeline.runImportJob(sourceType, packName, inputs)
            Result.success(Data.Builder().putString(KEY_JOB_ID, jobId).build())
        } catch (e: Exception) {
            Result.failure()
        } finally {
            fileStore.deleteJobTemp(stagingJob)
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "sticker"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "sticker"
    }

    companion object {
        const val KEY_URIS = "key_uris"
        const val KEY_TREE_URI = "key_tree_uri"
        const val KEY_ONLY_TODAY = "key_only_today"
        const val KEY_SOURCE_TYPE = "key_source_type"
        const val KEY_PACK_NAME = "key_pack_name"
        const val KEY_JOB_ID = "key_job_id"

        fun buildRequest(uris: List<Uri>, sourceType: String, packName: String) =
            OneTimeWorkRequestBuilder<ImportWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(
                    Data.Builder()
                        .putStringArray(KEY_URIS, uris.map { it.toString() }.toTypedArray())
                        .putString(KEY_SOURCE_TYPE, sourceType)
                        .putString(KEY_PACK_NAME, packName)
                        .build()
                )
                .build()

        fun buildTreeRequest(treeUri: Uri, sourceType: String, packName: String, onlyToday: Boolean = false) =
            OneTimeWorkRequestBuilder<ImportWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(
                    Data.Builder()
                        .putString(KEY_TREE_URI, treeUri.toString())
                        .putBoolean(KEY_ONLY_TODAY, onlyToday)
                        .putString(KEY_SOURCE_TYPE, sourceType)
                        .putString(KEY_PACK_NAME, packName)
                        .build()
                )
                .build()
    }
}
