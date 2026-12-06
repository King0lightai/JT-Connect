package com.connectcompanion.app.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class AudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var startedAt = 0L

    val isRecording get() = recorder != null

    fun start(output: File) {
        stopQuietly()
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        // Mono 64 kbps AAC: clear for speech, ~29 MB per hour so long sessions stay small.
        r.setAudioChannels(1)
        r.setAudioSamplingRate(44_100)
        r.setAudioEncodingBitRate(64_000)
        r.setOutputFile(output.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        startedAt = System.currentTimeMillis()
    }

    /** 0f..1f loudness since the last call. */
    fun level(): Float = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0f)

    fun pause() = runCatching { recorder?.pause() }
    fun resume() = runCatching { recorder?.resume() }

    /** Returns the recorded duration in ms. */
    fun stop(): Long {
        val elapsed = System.currentTimeMillis() - startedAt
        stopQuietly()
        return elapsed
    }

    private fun stopQuietly() {
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
    }
}
