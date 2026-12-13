package com.stickerhub.keyboard

import com.stickerhub.core.domain.model.Asset
import com.stickerhub.core.domain.model.Sticker
import com.stickerhub.core.domain.model.StickerWithAsset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MimeNegotiatorTest {
    private fun sampleSticker(mime: String, animated: Boolean) = StickerWithAsset(
        sticker = Sticker("s1", "a1", null, "Cat", createdAt = "2026-12-13T00:00:00Z", updatedAt = "2026-12-13T00:00:00Z"),
        asset = Asset("a1", "0".repeat(64), "00/0.png", mime, 100, 64, 64, animated, 1, 0, "2026-12-13T00:00:00Z")
    )

    @Test
    fun `negotiates exact or wildcard mime and returns null when empty`() {
        val staticPng = sampleSticker("image/png", animated = false)
        assertEquals("image/png", MimeNegotiator.selectAcceptedMimeType(staticPng, arrayOf("image/png", "image/webp")))
        assertNull(MimeNegotiator.selectAcceptedMimeType(staticPng, emptyArray()))

        val animGif = sampleSticker("image/gif", animated = true)
        assertEquals("image/gif", MimeNegotiator.selectAcceptedMimeType(animGif, arrayOf("image/gif")))
    }
}
