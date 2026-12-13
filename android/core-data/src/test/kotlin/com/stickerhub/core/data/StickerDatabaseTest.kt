package com.stickerhub.core.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.stickerhub.core.data.db.StickerHubDatabase
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class StickerDatabaseTest {
    private lateinit var db: StickerHubDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StickerHubDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(object : RoomDatabaseCallbackHelper() {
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

    @Test(expected = SQLiteConstraintException::class)
    fun `deleting referenced asset fails with ON DELETE RESTRICT`() = runTest {
        val dao = db.stickerDao()
        dao.insertAsset(
            AssetEntity(
                id = "a1",
                sha256 = "0".repeat(64),
                internalPath = "00/${"0".repeat(64)}.png",
                mimeType = "image/png",
                fileSize = 123,
                width = 64,
                height = 64,
                createdAt = "2026-12-13T00:00:00Z"
            )
        )
        dao.insertSticker(
            StickerEntity(
                id = "s1",
                assetId = "a1",
                displayName = "Test Cat",
                createdAt = "2026-12-13T00:00:00Z",
                updatedAt = "2026-12-13T00:00:00Z"
            )
        )
        assertEquals(1, dao.countStickersForAsset("a1"))
        dao.deleteAssetById("a1")
    }

    private abstract class RoomDatabaseCallbackHelper : androidx.room.RoomDatabase.Callback()
}
