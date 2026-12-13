package com.stickerhub.core.domain.usecase

import com.stickerhub.core.domain.model.StickerWithAsset
import com.stickerhub.core.domain.repository.StickerRepository

/**
 * Sanitizes user input into a safe SQLite FTS5 prefix query (`token*`),
 * stripping special FTS5 operators so arbitrary punctuation never throws syntax errors.
 */
object SanitizeFtsQueryUseCase {
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]")

    operator fun invoke(rawQuery: String): String {
        val cleaned = NON_ALNUM_REGEX.replace(rawQuery.trim(), " ")
        val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" ") { "$it*" }
    }
}

class SearchStickersUseCase(private val repository: StickerRepository) {
    suspend operator fun invoke(rawQuery: String, animatedOnly: Boolean = false, limit: Int = 100): List<StickerWithAsset> {
        val sanitized = SanitizeFtsQueryUseCase(rawQuery)
        return repository.searchStickers(sanitized, animatedOnly, limit)
    }
}

class ToggleFavouriteUseCase(private val repository: StickerRepository) {
    suspend operator fun invoke(stickerId: String) = repository.toggleFavourite(stickerId)
}

class RecordStickerUsageUseCase(private val repository: StickerRepository) {
    suspend operator fun invoke(stickerId: String) = repository.recordUsage(stickerId)
}
