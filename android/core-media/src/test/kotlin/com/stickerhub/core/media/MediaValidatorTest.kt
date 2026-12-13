package com.stickerhub.core.media

import com.stickerhub.core.domain.model.MediaFormat
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class MediaValidatorTest {
    private val validator = MediaValidator()

    private fun corpusFile(name: String): File {
        val candidates = listOf(
            File("../spec/test_corpus/$name"),
            File("../../spec/test_corpus/$name"),
            File("spec/test_corpus/$name")
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `valid static and animated corpus files pass validation`() {
        val png = validator.validate(corpusFile("valid_static.png"))
        assertEquals(MediaFormat.PNG, png.format)
        assertEquals(64, png.width)
        assertFalse(png.isAnimated)

        val webp = validator.validate(corpusFile("valid_static.webp"))
        assertEquals(MediaFormat.WEBP, webp.format)

        val animWebp = validator.validate(corpusFile("valid_animated.webp"))
        assertEquals(MediaFormat.WEBP, animWebp.format)
        assertTrue(animWebp.isAnimated)
        assertEquals(2, animWebp.frameCount)

        val jpg = validator.validate(corpusFile("valid_photo.jpg"))
        assertEquals(MediaFormat.JPEG, jpg.format)

        val gif = validator.validate(corpusFile("valid_animated.gif"))
        assertEquals(MediaFormat.GIF, gif.format)
        assertTrue(gif.isAnimated)
    }

    @Test
    fun `corrupt header, truncated png, and pixel flood are rejected with typed codes`() {
        assertErrorCode(StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT) {
            validator.validate(corpusFile("corrupt_header.png"))
        }
        assertErrorCode(StickerHubErrorCode.ERR_CORRUPT_MEDIA) {
            validator.validate(corpusFile("truncated_file.png"))
        }
        assertErrorCode(StickerHubErrorCode.ERR_EXCEEDS_RESOURCE_BUDGET) {
            validator.validate(corpusFile("pixel_flood_10000x10000.png"))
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
