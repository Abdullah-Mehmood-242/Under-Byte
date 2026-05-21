package com.madirwx.underbyte.utils

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File
import java.io.IOException

class AudioRecorderHelper(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    var outputFile: File? = null
        private set

    fun startRecording() {
        if (mediaRecorder != null) {
            stopRecording()
        }

        // Create a temporary file in the cache directory
        outputFile = File.createTempFile("voice_record_", ".m4a", context.cacheDir)

        mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }.apply {
            try {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(outputFile?.absolutePath)
                prepare()
                start()
                Log.d("AudioRecorderHelper", "Started recording to ${outputFile?.absolutePath}")
            } catch (e: IOException) {
                Log.e("AudioRecorderHelper", "prepare() failed", e)
                releaseRecorder()
            } catch (e: IllegalStateException) {
                Log.e("AudioRecorderHelper", "start() failed", e)
                releaseRecorder()
            }
        }
    }

    fun stopRecording(): File? {
        try {
            mediaRecorder?.stop()
        } catch (e: RuntimeException) {
            // This can happen if stop is called immediately after start
            Log.e("AudioRecorderHelper", "stop() failed (recorded too short?)", e)
            outputFile?.delete()
            outputFile = null
        } finally {
            releaseRecorder()
        }
        return outputFile
    }

    private fun releaseRecorder() {
        mediaRecorder?.release()
        mediaRecorder = null
    }
}
