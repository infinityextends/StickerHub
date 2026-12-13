package com.stickerhub.core.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode
import kotlin.system.measureTimeMillis

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class FtsSearchBenchmarkTest {
    private lateinit var db: StickerHubDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `fts5 search over 10000 stickers completes under 100ms budget`() = runTest {
        val dao = db.stickerDao()
        val now = "2026-12-13T00:00:00Z"
        db.withTransaction {
            dao.insertAsset(
                AssetEntity("a0", "0".repeat(64), "00/${"0".repeat(64)}.png", "image/png", 100, 64, 64, createdAt = now)
            )
            for (i in 1..10_000) {
                val sid = "s$i"
                val name = if (i % 50 == 0) "Cat Laugh $i" else "Reaction Sticker $i"
                dao.insertSticker(StickerEntity(sid, "a0", null, name, createdAt = now, updatedAt = now))
                dao.executeRaw(
                    SimpleSQLiteQuery(
                        "INSERT INTO sticker_fts(sticker_id, display_name, pack_name, tags, collections) VALUES (?, ?, '', 'funny', '')",
                        arrayOf(sid, name)
                    )
                )
            }
        }

        var resultCount = 0
        val elapsedMs = measureTimeMillis {
            val ids = dao.searchStickerIdsFts(
                SimpleSQLiteQuery("SELECT sticker_id FROM sticker_fts WHERE sticker_fts MATCH ? LIMIT 100", arrayOf("cat* laugh*"))
            )
            resultCount = ids.size
        }
        assertTrue("Expected FTS5 matches, got $resultCount", resultCount > 0)
        assertTrue("Expected < 100ms, took ${elapsedMs}ms", elapsedMs < 100L)
    }
}
