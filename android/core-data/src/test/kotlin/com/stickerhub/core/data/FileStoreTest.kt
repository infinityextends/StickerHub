package com.stickerhub.core.data

import com.stickerhub.core.data.storage.FileStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `cache cleanup never touches immutable originals or db`() {
        val root = tempFolder.newFolder("stickerhub")
        val store = FileStore(root).apply { ensureLayout() }

        val staged = store.stagingFile("job1", "item1")
        staged.writeText("sticker-bytes")
        val sha = FileStore.sha256Hex(staged)
        val relPath = store.promoteToOriginal(staged, sha, "png")

        val dbFile = store.databaseFile.apply { writeText("sqlite-placeholder") }
        val thumb = store.thumbnailFile("t1.webp").apply { writeText("thumb") }
        val rendition = store.renditionFile("r1.webp").apply { writeText("rendition") }

        val freed = store.clearRegenerableCaches()
        assertTrue(freed > 0L)
        assertFalse(thumb.exists())
        assertFalse(rendition.exists())
        assertTrue(store.originalFile(relPath).exists())
        assertTrue(dbFile.exists())
    }
}
