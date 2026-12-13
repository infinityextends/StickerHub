package com.stickerhub.core.domain

import com.stickerhub.core.domain.model.ResourceBudgets
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.usecase.SanitizeFtsQueryUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainModelsTest {
    @Test
    fun `fts query sanitizer builds safe prefix tokens`() {
        assertEquals("cat* laugh*", SanitizeFtsQueryUseCase("cat laugh!"))
        assertEquals("work* reaction*", SanitizeFtsQueryUseCase("  work: (reaction)* "))
        assertEquals("", SanitizeFtsQueryUseCase("   !!!   "))
    }

    @Test
    fun `error taxonomy retryability matches spec`() {
        assertFalse(StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL.retryable)
        assertFalse(StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT.retryable)
        assertFalse(StickerHubErrorCode.ERR_ARCHIVE_ENCRYPTED.retryable)
        assertFalse(StickerHubErrorCode.ERR_EXCEEDS_RESOURCE_BUDGET.retryable)
        assertTrue(StickerHubErrorCode.ERR_STORAGE_FULL.retryable)
        assertTrue(StickerHubErrorCode.ERR_PERMISSION_REVOKED.retryable)
    }

    @Test
    fun `resource budgets match section 17 limits`() {
        assertEquals(4096, ResourceBudgets.MAX_STATIC_DIMENSION_PX)
        assertEquals(2048, ResourceBudgets.MAX_GIF_DIMENSION_PX)
        assertEquals(300, ResourceBudgets.MAX_ANIMATED_FRAMES)
        assertEquals(500, ResourceBudgets.MAX_ZIP_ENTRIES)
        assertEquals(250L * 1024 * 1024, ResourceBudgets.MAX_ZIP_DECOMPRESSED_BYTES)
        assertEquals(100.0, ResourceBudgets.MAX_ZIP_COMPRESSION_RATIO, 0.0)
    }
}
