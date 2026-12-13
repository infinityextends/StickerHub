package com.stickerhub.core.media

import com.stickerhub.core.domain.model.MediaFormat
import com.stickerhub.core.domain.model.StickerHubErrorCode
import com.stickerhub.core.domain.model.StickerHubException
import java.io.File
import java.io.FileInputStream

/**
 * Verifies file headers by magic bytes (Section 17), never trusting filename extensions.
 */
object MagicByteSniffer {
    private val PNG_SIG = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun sniff(file: File): MediaFormat {
        val header = ByteArray(16)
        val read = FileInputStream(file).use { it.read(header) }
        if (read < 3) {
            throw StickerHubException(StickerHubErrorCode.ERR_CORRUPT_MEDIA)
        }
        return sniffBytes(header, read)
    }

    fun sniffBytes(header: ByteArray, length: Int = header.size): MediaFormat {
        if (length >= 8 && header.sliceArray(0 until 8).contentEquals(PNG_SIG)) {
            return MediaFormat.PNG
        }
        if (length >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()
        ) {
            return MediaFormat.WEBP
        }
        if (length >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) {
            return MediaFormat.JPEG
        }
        if (length >= 6 &&
            header[0] == 'G'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == '8'.code.toByte() &&
            (header[4] == '7'.code.toByte() || header[4] == '9'.code.toByte()) &&
            header[5] == 'a'.code.toByte()
        ) {
            return MediaFormat.GIF
        }
        throw StickerHubException(StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT)
    }
}
