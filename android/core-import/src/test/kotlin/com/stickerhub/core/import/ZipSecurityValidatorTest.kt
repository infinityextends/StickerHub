package com.stickerhub.core.importer

import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ZipSecurityValidatorTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val validator = ZipSecurityValidator()

    private fun corpusFile(name: String): File {
        val candidates = listOf(
            File("../spec/test_corpus/$name"),
            File("../../spec/test_corpus/$name"),
            File("spec/test_corpus/$name")
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `valid pack zip extracts cleanly`() {
        val staging = tempFolder.newFolder("valid")
        val entries = validator.extractSafely(corpusFile("valid_pack.zip"), staging)
        assertEquals(2, entries.size)
    }

    @Test
    fun `zip slip traversal is blocked with ERR_ARCHIVE_PATH_TRAVERSAL`() {
        val staging = tempFolder.newFolder("slip")
        assertErrorCode(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL) {
            validator.extractSafely(corpusFile("zip_slip.zip"), staging)
        }
    }

    @Test
    fun `zip bomb is blocked with ERR_ARCHIVE_BOMB_LIMIT`() {
        val staging = tempFolder.newFolder("bomb")
        assertErrorCode(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT) {
            validator.extractSafely(corpusFile("zip_bomb.zip"), staging)
        }
    }

    @Test
    fun `encrypted zip is blocked with ERR_ARCHIVE_ENCRYPTED`() {
        val staging = tempFolder.newFolder("enc")
        assertErrorCode(StickerHubErrorCode.ERR_ARCHIVE_ENCRYPTED) {
            validator.extractSafely(corpusFile("encrypted.zip"), staging)
        }
    }

    private fun assertErrorCode(expected: StickerHubErrorCode, block: () -> Unit) {
        try {
            block()
            fail("Expected $expected")
        } catch (e: StickerHubException) {
            assertEquals(expected, e.code)
        }
    }
}
