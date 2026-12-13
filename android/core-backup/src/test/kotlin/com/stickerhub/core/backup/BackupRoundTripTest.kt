package com.stickerhub.core.backup

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.CollectionEntity
import com.stickerhub.core.data.db.entity.CollectionItemEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.db.entity.StickerPackEntity
import com.stickerhub.core.data.repository.StickerRepositoryImpl
import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class BackupRoundTripTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: StickerHubDatabase
    private lateinit var fileStore: FileStore
    private lateinit var backupRepo: BackupRepositoryImpl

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
        val stickerRepo = StickerRepositoryImpl(db, fileStore)
        backupRepo = BackupRepositoryImpl(context, db, fileStore, stickerRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `export and non-destructive merge restore preserves sha256 and collections`() = runTest {
        val tmp = tempFolder.newFile("sample.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val sha = FileStore.sha256Hex(tmp)
        val relPath = fileStore.promoteToOriginal(tmp, sha, "png")
        val now = "2026-12-13T11:00:00Z"

        val dao = db.stickerDao()
        dao.insertAsset(AssetEntity("a1", sha, relPath, "image/png", 4L, 64, 64, createdAt = now))
        dao.insertPack(StickerPackEntity("p1", "Cozy Cats", "zip", createdAt = now, updatedAt = now))
        dao.insertSticker(StickerEntity("s1", "a1", "p1", "Cat Happy", createdAt = now, updatedAt = now))
        dao.insertCollection(CollectionEntity("c1", "Favorites", createdAt = now, updatedAt = now))
        dao.insertCollectionItem(CollectionItemEntity("c1", "s1", 0, now))

        val baos = ByteArrayOutputStream()
        backupRepo.exportToStream(baos)

        val preview = backupRepo.previewFromStream(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(1, preview.existingDuplicatesCount)
        assertEquals(0, preview.newStickersCount)
        assertEquals(1, preview.collectionsCount)

        // Restore into a brand-new device DB & FileStore (cross-device round-trip)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val targetFileStore = FileStore(tempFolder.newFolder("target_stickerhub")).apply { ensureLayout() }
        val targetDb = Room.inMemoryDatabaseBuilder(context, StickerHubDatabase::class.java)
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
        try {
            val targetBackupRepo = BackupRepositoryImpl(context, targetDb, targetFileStore, StickerRepositoryImpl(targetDb, targetFileStore))
            val restoreResult = targetBackupRepo.restoreFromStream(ByteArrayInputStream(baos.toByteArray()))
            assertEquals(1, restoreResult.newStickersCount)
            assertEquals(1, targetDb.stickerDao().countAssets())
            assertTrue(targetFileStore.originalFile(relPath).exists())
        } finally {
            targetDb.close()
        }
    }

    @Test
    fun `tampered backup zip fails checksum verification before touching database`() = runTest {
        val tmp = tempFolder.newFile("orig.png").apply { writeBytes(byteArrayOf(10, 20, 30, 40)) }
        val sha = FileStore.sha256Hex(tmp)
        val relPath = fileStore.promoteToOriginal(tmp, sha, "png")
        val now = "2026-12-13T11:00:00Z"

        db.stickerDao().insertAsset(AssetEntity("a1", sha, relPath, "image/png", 4L, 64, 64, createdAt = now))
        db.stickerDao().insertSticker(StickerEntity("s1", "a1", null, "Orig", createdAt = now, updatedAt = now))

        val baos = ByteArrayOutputStream()
        backupRepo.exportToStream(baos)

        // Tamper 1 byte in assets/originals/ inside the ZIP
        val tamperedBaos = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(baos.toByteArray())).use { zis ->
            ZipOutputStream(tamperedBaos).use { zos ->
                var entry = zis.nextEntry
                while (entry != null) {
                    zos.putNextEntry(ZipEntry(entry.name))
                    val bytes = zis.readBytes()
                    if (entry.name.startsWith("assets/originals/") && bytes.isNotEmpty()) {
                        bytes[0] = (bytes[0].toInt() xor 0xFF).toByte()
                    }
                    zos.write(bytes)
                    zos.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        try {
            backupRepo.previewFromStream(ByteArrayInputStream(tamperedBaos.toByteArray()))
            fail("Expected ERR_CORRUPT_MEDIA on tampered backup")
        } catch (e: StickerHubException) {
            assertEquals(StickerHubErrorCode.ERR_CORRUPT_MEDIA, e.code)
        }
    }
}
