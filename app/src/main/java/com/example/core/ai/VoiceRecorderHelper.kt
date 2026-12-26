package com.example.core.ai

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Lightweight local voice-note recorder producing compact MPEG-4 AAC audio in cacheDir.
 * Audio is deleted immediately after bytes are read — never persisted long-term on disk.
 */
class VoiceRecorderHelper(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    fun startRecording(): Result<Unit> = runCatching {
        cancelAndCleanup()
        val outFile = File(context.cacheDir, "rd_vn_${System.currentTimeMillis()}.m4a")
        currentFile = outFile

        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        r.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioChannels(1)
            setAudioSamplingRate(16_000)
            setAudioEncodingBitRate(48_000)
            setMaxDuration(60_000)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = r
    }.onFailure {
        cancelAndCleanup()
    }

    /** Stops recording, reads raw audio bytes, and immediately deletes the temporary file. */
    fun stopAndReadBytes(): Result<ByteArray> = runCatching {
        val r = recorder ?: error("Tidak ada rekaman aktif.")
        val file = currentFile ?: error("File rekaman tidak ditemukan.")
        try {
            r.stop()
        } finally {
            runCatching { r.reset() }
            runCatching { r.release() }
            recorder = null
        }
        val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
        runCatching { file.delete() }
        currentFile = null
        if (bytes.isEmpty()) error("Rekaman terlalu singkat atau suara tidak tertangkap.")
        bytes
    }.onFailure {
        cancelAndCleanup()
    }

    fun cancelAndCleanup() {
        recorder?.let { r ->
            runCatching { r.stop() }
            runCatching { r.reset() }
            runCatching { r.release() }
        }
        recorder = null
        currentFile?.let { runCatching { it.delete() } }
        currentFile = null
    }
}
