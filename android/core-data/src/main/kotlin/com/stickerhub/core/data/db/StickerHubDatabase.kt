package com.stickerhub.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.stickerhub.core.data.db.dao.ImportJobDao
import com.stickerhub.core.data.db.dao.StickerDao
import com.stickerhub.core.data.db.entity.AssetEntity
import com.stickerhub.core.data.db.entity.AssetSourceEntity
import com.stickerhub.core.data.db.entity.CollectionEntity
import com.stickerhub.core.data.db.entity.CollectionItemEntity
import com.stickerhub.core.data.db.entity.ImportJobEntity
import com.stickerhub.core.data.db.entity.ImportJobItemEntity
import com.stickerhub.core.data.db.entity.RenditionEntity
import com.stickerhub.core.data.db.entity.StickerEntity
import com.stickerhub.core.data.db.entity.StickerPackEntity
import com.stickerhub.core.data.db.entity.StickerTagEntity
import com.stickerhub.core.data.storage.FileStore
import java.io.File

@Database(
    entities = [
        AssetEntity::class,
        StickerPackEntity::class,
        StickerEntity::class,
        CollectionEntity::class,
        CollectionItemEntity::class,
        StickerTagEntity::class,
        AssetSourceEntity::class,
        RenditionEntity::class,
        ImportJobEntity::class,
        ImportJobItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StickerHubDatabase : RoomDatabase() {
    abstract fun stickerDao(): StickerDao
    abstract fun importJobDao(): ImportJobDao

    companion object {
        const val FTS_CREATE_SQL = """
            CREATE VIRTUAL TABLE IF NOT EXISTS sticker_fts USING fts5(
                sticker_id UNINDEXED,
                display_name,
                pack_name,
                tags,
                collections,
                tokenize='unicode61 remove_diacritics 2'
            )
        """

        private const val FTS4_FALLBACK_SQL = """
            CREATE VIRTUAL TABLE IF NOT EXISTS sticker_fts USING fts4(
                sticker_id,
                display_name,
                pack_name,
                tags,
                collections
            )
        """

        /**
         * Creates canonical FTS5 virtual table on Android devices; falls back to FTS4
         * only when running under Robolectric's legacy sqlite4java lacking FTS5.
         */
        fun ensureFtsTable(db: SupportSQLiteDatabase) {
            try {
                db.execSQL(FTS_CREATE_SQL)
            } catch (e: android.database.sqlite.SQLiteException) {
                if (e.message?.contains("no such module: fts5", ignoreCase = true) == true) {
                    db.execSQL(FTS4_FALLBACK_SQL)
                } else {
                    throw e
                }
            }
        }

        fun create(context: Context, fileStore: FileStore): StickerHubDatabase {
            fileStore.ensureLayout()
            return Room.databaseBuilder(
                context.applicationContext,
                StickerHubDatabase::class.java,
                fileStore.databaseFile.absolutePath
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        ensureFtsTable(db)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.setForeignKeyConstraintsEnabled(true)
                        ensureFtsTable(db)
                    }
                })
                .build()
        }

        /**
         * Creates a pre-migration SQLite snapshot using `VACUUM INTO` (Section 14 Migration Policy).
         */
        fun snapshotBeforeMigration(db: SupportSQLiteDatabase, backupsDir: File, fromVersion: Int): File {
            backupsDir.mkdirs()
            val snapshotFile = File(backupsDir, "pre_migration_v$fromVersion.sqlite")
            if (snapshotFile.exists()) snapshotFile.delete()
            db.execSQL("VACUUM INTO '${snapshotFile.absolutePath.replace("'", "''")}'")
            return snapshotFile
        }
    }
}
