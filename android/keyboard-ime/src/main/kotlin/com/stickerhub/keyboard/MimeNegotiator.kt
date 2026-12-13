package com.stickerhub.keyboard

import com.stickerhub.core.domain.model.StickerWithAsset

/**
 * Selects the best deliverable MIME type matching the host editor's declared `contentMimeTypes`.
 */
object MimeNegotiator {
    fun selectAcceptedMimeType(sticker: StickerWithAsset, acceptedMimes: Array<String>): String? {
        if (acceptedMimes.isEmpty()) return null
        val preferredOrder = if (sticker.asset.isAnimated) {
            listOf(sticker.asset.mimeType, "image/webp", "image/gif", "image/png")
        } else {
            listOf(sticker.asset.mimeType, "image/webp", "image/png", "image/jpeg")
        }

        for (candidate in preferredOrder.distinct()) {
            val match = acceptedMimes.any { accepted ->
                accepted.equals(candidate, ignoreCase = true) ||
                    accepted.equals("image/*", ignoreCase = true) ||
                    accepted.equals("*/*", ignoreCase = true)
            }
            if (match) return candidate
        }
        return null
    }
}
