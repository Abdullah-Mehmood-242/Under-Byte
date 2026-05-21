package com.madirwx.underbyte.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream

/**
 * LSB (Least Significant Bit) Steganography Helper.
 *
 * Encoding scheme:
 *   - Header marker: "STGN:" (5 bytes × 8 bits = 40 bits → 40 pixels)
 *   - Message length: 4 bytes Big-Endian (32 bits → 32 pixels)
 *   - Message body: UTF-8 encoded bytes (N bytes × 8 bits → N×8 pixels)
 *
 * Each bit is stored in the LSB of the Red channel of consecutive pixels
 * (left-to-right, top-to-bottom). Blue and Green channels are untouched,
 * so the visual change per pixel is at most ±1 in the R channel — imperceptible.
 *
 * Capacity scales with image resolution (more pixels ⇒ more bytes). A hard cap
 * avoids huge allocations on decode if a file claims an absurd length.
 */
object SteganographyHelper {

    private const val MARKER = "STGN:"
    private val MARKER_BYTES = MARKER.toByteArray(Charsets.UTF_8)

    /** Marker + 4-byte big-endian length field. */
    private const val HEADER_OVERHEAD_BYTES = 5 + 4

    /**
     * Maximum UTF-8 payload size we allow for encode/decode regardless of resolution
     * (prevents OOM / UI freezes on corrupt or hostile images).
     */
    const val MAX_HIDDEN_MESSAGE_UTF8_BYTES: Int = 96 * 1024

    // ──────────────────────────────────────────────────────────────────────────
    // Public API
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Max UTF-8 message body size (bytes) this width/height can store, capped by
     * [MAX_HIDDEN_MESSAGE_UTF8_BYTES]. Larger images allow longer secrets.
     */
    fun maxHiddenUtf8BytesForDimensions(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return 0
        val pixelBits = width.toLong() * height.toLong()
        val capacity = pixelBits / 8L - HEADER_OVERHEAD_BYTES
        if (capacity <= 0L) return 0
        return minOf(capacity.toInt(), MAX_HIDDEN_MESSAGE_UTF8_BYTES)
    }

    fun maxHiddenUtf8BytesForBitmap(bitmap: Bitmap): Int =
        maxHiddenUtf8BytesForDimensions(bitmap.width, bitmap.height)

    /**
     * Conservative character budget for UI hints (worst case UTF-8: 4 bytes/code point).
     */
    fun maxHiddenCharsHintForDimensions(width: Int, height: Int): Int =
        maxOf(0, maxHiddenUtf8BytesForDimensions(width, height) / 4)

    /** Trims the end of [text] until its UTF-8 size is ≤ [maxBytes]. */
    fun truncateUtf8ToByteLimit(text: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        var t = text
        while (t.isNotEmpty() && t.toByteArray(Charsets.UTF_8).size > maxBytes) {
            t = t.dropLast(1)
        }
        return t
    }

    /**
     * Encodes [message] into [source] bitmap using LSB steganography.
     * Returns a new mutable ARGB_8888 bitmap with the message embedded,
     * or null if the image is too small or the message exceeds the safe limit.
     */
    fun encode(source: Bitmap, message: String): Bitmap? {
        val msgBytes = message.toByteArray(Charsets.UTF_8)
        val w = source.width
        val h = source.height
        val maxMsg = maxHiddenUtf8BytesForDimensions(w, h)
        if (msgBytes.size > maxMsg) return null

        val allBytes = buildPayload(msgBytes) ?: return null
        val totalBits = allBytes.size * 8

        if (w * h < totalBits) return null

        val result = source.copy(Bitmap.Config.ARGB_8888, true)

        var bitIndex = 0
        outer@ for (y in 0 until h) {
            for (x in 0 until w) {
                if (bitIndex >= totalBits) break@outer

                val byteIdx = bitIndex / 8
                val bitPos = 7 - (bitIndex % 8)
                val bit = (allBytes[byteIdx].toInt() ushr bitPos) and 1

                val pixel = result.getPixel(x, y)
                val a = (pixel ushr 24) and 0xFF
                val r = ((pixel ushr 16) and 0xFF and 0xFE) or bit
                val g = (pixel ushr 8) and 0xFF
                val b = pixel and 0xFF
                result.setPixel(x, y, (a shl 24) or (r shl 16) or (g shl 8) or b)

                bitIndex++
            }
        }
        return result
    }

    /**
     * Returns true if [bitmap] contains a hidden LSB steganography message.
     */
    fun hasHiddenMessage(bitmap: Bitmap): Boolean = decode(bitmap) != null

    /**
     * Decodes and returns the hidden message from [bitmap],
     * or null if no valid message is found.
     */
    fun decode(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        val totalPixels = w * h

        val headerBits = HEADER_OVERHEAD_BYTES * 8
        if (totalPixels < headerBits) return null

        val pixels = IntArray(totalPixels)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        fun readBytes(startBit: Int, count: Int): ByteArray {
            val out = ByteArray(count)
            for (i in 0 until count) {
                var byte = 0
                for (b in 0 until 8) {
                    val idx = startBit + i * 8 + b
                    if (idx >= pixels.size) return out
                    val r = (pixels[idx] ushr 16) and 0xFF
                    byte = (byte shl 1) or (r and 1)
                }
                out[i] = byte.toByte()
            }
            return out
        }

        val markerCandidate = readBytes(0, MARKER_BYTES.size)
        if (!markerCandidate.contentEquals(MARKER_BYTES)) return null

        val lengthBytes = readBytes(MARKER_BYTES.size * 8, 4)
        val msgLen = ((lengthBytes[0].toInt() and 0xFF) shl 24) or
            ((lengthBytes[1].toInt() and 0xFF) shl 16) or
            ((lengthBytes[2].toInt() and 0xFF) shl 8) or
            (lengthBytes[3].toInt() and 0xFF)

        val maxByImage = (totalPixels / 8) - HEADER_OVERHEAD_BYTES
        val maxAllowed = minOf(MAX_HIDDEN_MESSAGE_UTF8_BYTES, maxOf(0, maxByImage))

        if (msgLen <= 0 || msgLen > maxAllowed) return null
        val startBit = HEADER_OVERHEAD_BYTES * 8
        if (totalPixels < startBit + msgLen * 8) return null

        val msgBytes = readBytes(startBit, msgLen)
        return runCatching { msgBytes.toString(Charsets.UTF_8) }.getOrNull()
    }

    /**
     * Encodes [source] bitmap with [message], saves the result as a PNG [File].
     * Returns the output [File] or null on failure.
     */
    fun encodeToFile(source: Bitmap, message: String, outputFile: File): File? {
        val encoded = encode(source, message) ?: return null
        return try {
            FileOutputStream(outputFile).use { fos ->
                encoded.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            outputFile
        } catch (_: Throwable) {
            null
        } finally {
            encoded.recycle()
        }
    }

    /**
     * Loads a bitmap from [file] and checks if it has a hidden message.
     */
    fun fileHasHiddenMessage(file: File): Boolean {
        val bm = BitmapFactory.decodeFile(file.absolutePath) ?: return false
        return hasHiddenMessage(bm)
    }

    /**
     * Loads a bitmap from [file] and decodes the hidden message.
     */
    fun decodeFromFile(file: File): String? {
        val bm = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        return decode(bm)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ──────────────────────────────────────────────────────────────────────────

    private fun buildPayload(msgBytes: ByteArray): ByteArray? {
        if (msgBytes.size > Int.MAX_VALUE - MARKER_BYTES.size - 4) return null
        if (msgBytes.size > MAX_HIDDEN_MESSAGE_UTF8_BYTES) return null
        val len = msgBytes.size
        return MARKER_BYTES +
            byteArrayOf(
                ((len ushr 24) and 0xFF).toByte(),
                ((len ushr 16) and 0xFF).toByte(),
                ((len ushr 8) and 0xFF).toByte(),
                (len and 0xFF).toByte()
            ) +
            msgBytes
    }
}
