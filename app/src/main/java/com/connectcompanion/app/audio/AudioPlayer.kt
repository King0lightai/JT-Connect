package com.connectcompanion.app.audio

import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlayerState(
    val id: String? = null,
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

/** App-wide single player so only one recording plays at a time. */
class AudioPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    fun toggle(id: String, file: File) {
        val current = _state.value
        if (current.id == id && player != null) {
            if (current.playing) pause() else resume()
            return
        }
        stop()
        if (!file.exists()) return
        val p = MediaPlayer()
        runCatching {
            p.setDataSource(file.absolutePath)
            p.prepare()
        }.onFailure { p.release(); return }
        p.setOnCompletionListener { stop() }
        p.start()
        player = p
        _state.value = PlayerState(id, true, 0, p.duration.toLong())
        startTicker()
    }

    fun seekTo(fraction: Float) {
        val p = player ?: return
        p.seekTo((p.duration * fraction).toInt())
        _state.value = _state.value.copy(positionMs = p.currentPosition.toLong())
    }

    private fun pause() {
        player?.pause()
        _state.value = _state.value.copy(playing = false)
    }

    private fun resume() {
        player?.start()
        _state.value = _state.value.copy(playing = true)
        startTicker()
    }

    fun stop() {
        ticker?.cancel()
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        _state.value = PlayerState()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                val p = player ?: break
                _state.value = _state.value.copy(positionMs = p.currentPosition.toLong())
                if (!_state.value.playing) break
                delay(200)
            }
        }
    }
}
