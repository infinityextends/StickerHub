package com.stickerhub.core.importer

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.repository.StickerRepositoryImpl
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.ImportJobStatus
import com.stickerhub.core.media.MediaValidator
import com.stickerhub.core.media.RenditionGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode
import java.io.File
import java.io.FileInputStream

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ImportPipelineIntegrationTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: StickerHubDatabase
    private lateinit var fileStore: FileStore
    private lateinit var stickerRepo: StickerRepositoryImpl
    private lateinit var pipeline: ImportPipeline

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fileStore = FileStore(tempFolder.newFolder("stickerhub")).apply { ensureLayout() }
        db = Room.inMemoryDatabaseBuilder(context, StickerHubDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : androidx.room.RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    StickerHubDatabase.ensureFtsTable(db)
                }
                override fun onOpen(db: SupportSQLiteDatabase) {
                    db.setForeignKeyConstraintsEnabled(true)
                }
            })
            .build()
        stickerRepo = StickerRepositoryImpl(db, fileStore)
        pipeline = ImportPipeline(
            db = db,
            fileStore = fileStore,
            mediaValidator = MediaValidator(),
            renditionGenerator = RenditionGenerator(fileStore),
            stickerRepository = stickerRepo
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun corpusFile(name: String): File {
        val candidates = listOf(
            File("../spec/test_corpus/$name"),
            File("../../spec/test_corpus/$name"),
            File("spec/test_corpus/$name")
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `import isolates corrupt item, deduplicates sha256, and cleans temp`() = runTest {
        val validPng = corpusFile("valid_static.png")
        val corruptPng = corpusFile("corrupt_header.png")

        val jobId = pipeline.runImportJob(
            sourceType = "zip",
            packName = "Cozy Cats",
            inputs = listOf(
                StagedImportInput("cat_one.png") { FileInputStream(validPng) },
                StagedImportInput("cat_dup.png") { FileInputStream(validPng) },
                StagedImportInput("broken.png") { FileInputStream(corruptPng) }
            )
        )

        val job = db.importJobDao().observeJob(jobId).first()!!
        assertEquals(ImportJobStatus.PARTIAL.name, job.status)
        assertEquals(2, job.processedItems)
        assertEquals(1, job.failedItems)

        // Deduplicated to 1 physical asset, 2 sticker entries
        assertEquals(1, db.stickerDao().countAssets())
        assertEquals(2, db.stickerDao().countActiveStickers())

        // Temp folder cleaned up after commit
        assertTrue(fileStore.tempDir.listFiles().isNullOrEmpty())

        // FTS5 search finds imported sticker
        val results = stickerRepo.searchStickers("cat")
        assertEquals(2, results.size)
    }
}
