package com.stickerhub.core.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.repository.StickerRepositoryImpl
import com.stickerhub.core.data.storage.FileStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class StickerRepositoryLifecycleTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var db: StickerHubDatabase
    private lateinit var fileStore: FileStore
    private lateinit var repo: StickerRepositoryImpl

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
        repo = StickerRepositoryImpl(db, fileStore)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `full sticker lifecycle tags collections favourites fts5 and orphan gc`() = runTest {
        val tmp = tempFolder.newFile("cat.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val sha = FileStore.sha256Hex(tmp)
        val relPath = fileStore.promoteToOriginal(tmp, sha, "png")
        val now = "2026-12-13T00:00:00Z"

        db.stickerDao().insertAsset(AssetEntity("a1", sha, relPath, "image/png", 4L, 64, 64, createdAt = now))
        db.stickerDao().insertSticker(StickerEntity("s1", "a1", null, "Cat", createdAt = now, updatedAt = now))
        repo.syncFtsRow("s1")

        // Rename & Tags update FTS5
        repo.renameSticker("s1", "Happy Cat")
        repo.addTag("s1", "reaction")
        assertEquals(1, repo.searchStickers("happy").size)
        assertEquals(1, repo.searchStickers("reaction").size)

        repo.removeTag("s1", "reaction")
        assertEquals(0, repo.searchStickers("reaction").size)

        // Favourite & Recents
        repo.toggleFavourite("s1")
        assertTrue(repo.getStickerById("s1")!!.sticker.isFavourite)
        repo.recordUsage("s1")
        assertEquals(1, repo.observeRecents(10).first().size)

        // Collections add & remove
        val col = repo.createCollection("Work", "Office memes")
        repo.addStickerToCollection(col.id, "s1")
        assertEquals(setOf(col.id), repo.getCollectionIdsForSticker("s1").toSet())
        assertEquals(1, repo.observeCollectionStickers(col.id).first().size)
        assertEquals(1, repo.searchStickers("work").size)

        repo.removeStickerFromCollection(col.id, "s1")
        assertTrue(repo.getCollectionIdsForSticker("s1").isEmpty())
        assertEquals(0, repo.observeCollectionStickers(col.id).first().size)

        // Soft delete + Orphan GC
        repo.softDeleteSticker("s1")
        assertEquals(0, repo.searchStickers("happy").size)
        assertTrue(fileStore.originalFile(relPath).exists())

        val collected = repo.emptyTrashAndCollectOrphans()
        assertEquals(1, collected)
        assertFalse(fileStore.originalFile(relPath).exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `fileStore blocks path traversal outside canonical directory`() {
        fileStore.originalFile("../../etc/passwd")
    }
}
