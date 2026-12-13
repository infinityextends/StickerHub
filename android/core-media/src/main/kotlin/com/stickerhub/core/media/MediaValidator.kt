package com.stickerhub.core.media

import com.stickerhub.core.data.storage.FileStore
import com.stickerhub.core.domain.model.MediaFormat
import com.stickerhub.core.domain.model.MediaMetadata
import com.stickerhub.core.domain.model.ResourceBudgets
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Validates untrusted staged media files using header-only bounds checks before
 * any full bitmap decode (preventing pixel-flood OOMs) and enforces Section 17 budgets.
 */
@Singleton
class MediaValidator @Inject constructor() {

    fun validate(file: File): MediaMetadata {
        if (!file.exists() || file.length() <= 0L) {
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        }
        val fileSize = file.length()
        val format = MagicByteSniffer.sniff(file)

        val maxBytes = when (format) {
            MediaFormat.PNG -> ResourceBudgets.MAX_PNG_BYTES
            MediaFormat.WEBP -> ResourceBudgets.MAX_WEBP_BYTES
            MediaFormat.JPEG -> ResourceBudgets.MAX_JPEG_BYTES
            MediaFormat.GIF -> ResourceBudgets.MAX_GIF_BYTES
        }
        if (fileSize > maxBytes) {
            throw StickerHubException(StickerHubErrorCode.ERR_EXCEEDS_RESOURCE_BUDGET)
        }

        val parsed = when (format) {
            MediaFormat.PNG -> parsePngHeader(file)
            MediaFormat.WEBP -> parseWebpHeader(file)
            MediaFormat.JPEG -> parseJpegHeader(file)
            MediaFormat.GIF -> parseGifHeader(file)
        }

        val maxDim = if (format == MediaFormat.GIF) {
            ResourceBudgets.MAX_GIF_DIMENSION_PX
        } else {
            ResourceBudgets.MAX_STATIC_DIMENSION_PX
        }

        if (parsed.width <= 0 || parsed.height <= 0) {
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        }
        if (parsed.width > maxDim || parsed.height > maxDim || parsed.frameCount > ResourceBudgets.MAX_ANIMATED_FRAMES) {
            throw StickerHubException(StickerHubErrorCode.ERR_EXCEEDS_RESOURCE_BUDGET)
        }

        val sha256 = FileStore.sha256Hex(file)
        return MediaMetadata(
            format = format,
            width = parsed.width,
            height = parsed.height,
            fileSize = fileSize,
            isAnimated = parsed.isAnimated,
            frameCount = parsed.frameCount,
            durationMs = parsed.durationMs,
            sha256 = sha256
        )
    }

    private data class ParsedHeader(
        val width: Int,
        val height: Int,
        val isAnimated: Boolean,
        val frameCount: Int,
        val durationMs: Int
    )

    private fun parsePngHeader(file: File): ParsedHeader {
        if (file.length() < 33) {
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        }
        RandomAccessFile(file, "r").use { raf ->
            val buf = ByteArray(24)
            raf.seek(8)
            if (raf.read(buf) < 24) throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
            // Chunk type at offset 4..7 must be IHDR
            if (buf[4] != 'I'.code.toByte() || buf[5] != 'H'.code.toByte() ||
                buf[6] != 'D'.code.toByte() || buf[7] != 'R'.code.toByte()
            ) {
                throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
            }
            val bb = ByteBuffer.wrap(buf, 8, 8).order(ByteOrder.BIG_ENDIAN)
            val width = bb.int
            val height = bb.int

            // Verify IEND chunk exists at end or within file
            raf.seek(file.length() - 12)
            val tail = ByteArray(12)
            raf.readFully(tail)
            val hasIend = tail[4] == 'I'.code.toByte() && tail[5] == 'E'.code.toByte() &&
                tail[6] == 'N'.code.toByte() && tail[7] == 'D'.code.toByte()
            if (!hasIend) {
                throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
            }
            return ParsedHeader(width, height, isAnimated = false, frameCount = 1, durationMs = 0)
        }
    }

    private fun parseWebpHeader(file: File): ParsedHeader {
        val bytes = file.readBytes()
        if (bytes.size < 20) throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        var offset = 12
        var width = 0
        var height = 0
        var isAnimated = false
        var frameCount = 0
        var durationMs = 0

        while (offset + 8 <= bytes.size) {
            val fourCc = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (chunkSize < 0 || offset + 8 + chunkSize > bytes.size) {
                throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
            }
            val dataOffset = offset + 8
            when (fourCc) {
                "VP8X" -> {
                    if (chunkSize < 10) throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
                    val flags = bytes[dataOffset].toInt() and 0xFF
                    isAnimated = (flags and 0x02) != 0
                    width = 1 + ((bytes[dataOffset + 4].toInt() and 0xFF) or
                        ((bytes[dataOffset + 5].toInt() and 0xFF) shl 8) or
                        ((bytes[dataOffset + 6].toInt() and 0xFF) shl 16))
                    height = 1 + ((bytes[dataOffset + 7].toInt() and 0xFF) or
                        ((bytes[dataOffset + 8].toInt() and 0xFF) shl 8) or
                        ((bytes[dataOffset + 9].toInt() and 0xFF) shl 16))
                }
                "VP8L" -> {
                    if (width == 0 && chunkSize >= 5) {
                        val b0 = bytes[dataOffset + 1].toInt() and 0xFF
                        val b1 = bytes[dataOffset + 2].toInt() and 0xFF
                        val b2 = bytes[dataOffset + 3].toInt() and 0xFF
                        val b3 = bytes[dataOffset + 4].toInt() and 0xFF
                        val bits = b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
                        width = (bits and 0x3FFF) + 1
                        height = ((bits ushr 14) and 0x3FFF) + 1
                    }
                }
                "VP8 " -> {
                    if (width == 0 && chunkSize >= 10) {
                        val w = (bytes[dataOffset + 6].toInt() and 0xFF) or
                            ((bytes[dataOffset + 7].toInt() and 0x3F) shl 8)
                        val h = (bytes[dataOffset + 8].toInt() and 0xFF) or
                            ((bytes[dataOffset + 9].toInt() and 0x3F) shl 8)
                        width = w
                        height = h
                    }
                }
                "ANMF" -> {
                    frameCount++
                    if (chunkSize >= 15) {
                        val frameDur = (bytes[dataOffset + 12].toInt() and 0xFF) or
                            ((bytes[dataOffset + 13].toInt() and 0xFF) shl 8) or
                            ((bytes[dataOffset + 14].toInt() and 0xFF) shl 16)
                        durationMs += frameDur
                    }
                }
            }
            val padded = chunkSize + (chunkSize and 1)
            offset += 8 + padded
        }
        return ParsedHeader(
            width = width,
            height = height,
            isAnimated = isAnimated || frameCount > 1,
            frameCount = if (frameCount > 0) frameCount else 1,
            durationMs = durationMs
        )
    }

    private fun parseJpegHeader(file: File): ParsedHeader {
        val bytes = file.readBytes()
        var i = 2
        while (i + 4 < bytes.size) {
            if (bytes[i] != 0xFF.toByte()) {
                i++
                continue
            }
            val marker = bytes[i + 1].toInt() and 0xFF
            if (marker == 0xD9 || marker == 0xDA) break
            if (marker == 0x00 || marker in 0xD0..0xD8) {
                i += 2
                continue
            }
            val segLen = ((bytes[i + 2].toInt() and 0xFF) shl 8) or (bytes[i + 3].toInt() and 0xFF)
            if (segLen < 2 || i + 2 + segLen > bytes.size) {
                throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
            }
            if (marker in listOf(0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB)) {
                if (i + 9 >= bytes.size) throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
                val height = ((bytes[i + 5].toInt() and 0xFF) shl 8) or (bytes[i + 6].toInt() and 0xFF)
                val width = ((bytes[i + 7].toInt() and 0xFF) shl 8) or (bytes[i + 8].toInt() and 0xFF)
                return ParsedHeader(width, height, isAnimated = false, frameCount = 1, durationMs = 0)
            }
            i += 2 + segLen
        }
        throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
    }

    private fun parseGifHeader(file: File): ParsedHeader {
        val bytes = file.readBytes()
        if (bytes.size < 13) throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        val width = (bytes[6].toInt() and 0xFF) or ((bytes[7].toInt() and 0xFF) shl 8)
        val height = (bytes[8].toInt() and 0xFF) or ((bytes[9].toInt() and 0xFF) shl 8)
        var frames = 0
        var idx = 13
        // Count Graphic Control Extension / Image Descriptor markers conservatively
        while (idx < bytes.size) {
            when (bytes[idx]) {
                0x2C.toByte() -> {
                    frames++
                    idx += 10
                }
                else -> idx++
            }
        }
        val count = maxOf(1, frames)
        return ParsedHeader(width, height, isAnimated = count > 1, frameCount = count, durationMs = count * 100)
    }
}
