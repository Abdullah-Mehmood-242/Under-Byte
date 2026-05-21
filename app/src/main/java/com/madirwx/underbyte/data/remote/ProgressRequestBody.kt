package com.madirwx.underbyte.data.remote

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.File
import java.io.FileInputStream
import kotlin.math.roundToInt

class ProgressRequestBody(
    private val contentType: MediaType?,
    private val file: File,
    private val onProgress: (Int) -> Unit
) : RequestBody() {

    override fun contentType(): MediaType? = contentType

    override fun contentLength(): Long = file.length()

    override fun writeTo(sink: BufferedSink) {
        val buffer = ByteArray(8192)
        var uploaded: Long = 0
        var read: Int
        
        val totalBytes = contentLength()
        FileInputStream(file).use { input ->
            while (input.read(buffer).also { read = it } != -1) {
                sink.write(buffer, 0, read)
                uploaded += read
                val progress = if (totalBytes > 0L) {
                    ((uploaded.toDouble() / totalBytes.toDouble()) * 100.0)
                        .roundToInt()
                        .coerceIn(0, 100)
                } else {
                    0
                }
                onProgress(progress)
            }
        }
    }
}
