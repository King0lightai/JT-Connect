package com.connectcompanion.app.audio

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import com.connectcompanion.app.data.UserRepository
import com.connectcompanion.app.data.db.RecordingEntity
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

sealed interface RecState {
    data object Idle : RecState
    data class Active(
        val id: String,
        val conferenceId: String,
        val noteId: String?,
        val sessionId: String?,
        val title: String,
        val paused: Boolean,
        val elapsedMs: Long,
        val level: Float,
        val levels: List<Float>,
    ) : RecState
}

/**
 * App-wide recorder. Lives in the AppContainer (not a screen) so a recording survives
 * navigation and the screen turning off; [RecordingService] keeps it in the foreground
 * with notification controls.
 */
class RecordingController(private val app: Application, private val repo: UserRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val recorder = AudioRecorder(app)
    private var file: File? = null
    private var segmentStart = 0L
    private var accumulated = 0L
    private var ticker: Job? = null
    private var createdAt = 0L

    private val _state = MutableStateFlow<RecState>(RecState.Idle)
    val state: StateFlow<RecState> = _state.asStateFlow()

    val isActive get() = _state.value is RecState.Active

    /** Starts recording. Caller must already hold RECORD_AUDIO. */
    fun start(conferenceId: String, noteId: String?, sessionId: String?, title: String) {
        if (isActive) return
        val id = repo.newId()
        val f = repo.newRecordingFile(id)
        recorder.start(f)
        file = f
        createdAt = System.currentTimeMillis()
        accumulated = 0
        segmentStart = System.currentTimeMillis()
        _state.value = RecState.Active(id, conferenceId, noteId, sessionId, title, false, 0, 0f, emptyList())
        ContextCompat.startForegroundService(app, Intent(app, RecordingService::class.java))
        startTicker()
    }

    fun pause() {
        val s = _state.value as? RecState.Active ?: return
        if (s.paused) return
        recorder.pause()
        accumulated += System.currentTimeMillis() - segmentStart
        _state.value = s.copy(paused = true, elapsedMs = accumulated, level = 0f)
    }

    fun resume() {
        val s = _state.value as? RecState.Active ?: return
        if (!s.paused) return
        recorder.resume()
        segmentStart = System.currentTimeMillis()
        _state.value = s.copy(paused = false)
    }

    fun togglePause() {
        val s = _state.value as? RecState.Active ?: return
        if (s.paused) resume() else pause()
    }

    /** Stops and saves. */
    fun stop() {
        val s = _state.value as? RecState.Active ?: return
        val duration = elapsed(s)
        recorder.stop()
        finish()
        val f = file ?: return
        scope.launch {
            repo.saveRecording(RecordingEntity(s.id, s.conferenceId, s.noteId, s.sessionId, f.name, s.title, duration, createdAt))
        }
    }

    fun discard() {
        if (!isActive) return
        recorder.stop()
        file?.delete()
        finish()
    }

    private fun finish() {
        ticker?.cancel()
        _state.value = RecState.Idle
        app.stopService(Intent(app, RecordingService::class.java))
    }

    private fun elapsed(s: RecState.Active) =
        if (s.paused) accumulated else accumulated + (System.currentTimeMillis() - segmentStart)

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                delay(100)
                val s = _state.value as? RecState.Active ?: break
                if (s.paused) continue
                val level = recorder.level()
                _state.value = s.copy(elapsedMs = elapsed(s), level = level, levels = (s.levels + level).takeLast(60))
            }
        }
    }
}
