package com.connectcompanion.app.dictation

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class DictationState(
    val listening: Boolean = false,
    val partial: String = "",
    val level: Float = 0f,
    val error: String? = null,
    val onDevice: Boolean = false,
)

/**
 * Continuous dictation on top of Android's SpeechRecognizer. Prefers the private on-device
 * recognizer, restarts itself through pauses, and hands each finished phrase to [onSegment].
 * Must be used from the main thread.
 */
class Dictation(private val context: Context, private val onSegment: (String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var useOnDevice = Build.VERSION.SDK_INT >= 31 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
    private var wanted = false
    private var lastSpeech = 0L

    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state.asStateFlow()

    val available: Boolean get() = useOnDevice || SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        if (!available) {
            _state.value = DictationState(error = "This phone has no speech recognizer.")
            return
        }
        wanted = true
        lastSpeech = System.currentTimeMillis()
        _state.value = DictationState(listening = true, onDevice = useOnDevice)
        listen()
    }

    fun stop() {
        wanted = false
        main.removeCallbacksAndMessages(null)
        recognizer?.let { runCatching { it.stopListening() }; it.destroy() }
        recognizer = null
        _state.value = _state.value.copy(listening = false, partial = "", level = 0f)
    }

    private fun listen() {
        if (!wanted) return
        // Give up after a minute of silence so the mic doesn't stay on by accident.
        if (System.currentTimeMillis() - lastSpeech > 60_000) {
            stop()
            return
        }
        val r = recognizer ?: create().also { recognizer = it }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
        if (Build.VERSION.SDK_INT >= 33) {
            // Punctuation and capitalization where the recognizer supports it.
            intent.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
            intent.putExtra(RecognizerIntent.EXTRA_MASK_OFFENSIVE_WORDS, false)
        }
        runCatching { r.startListening(intent) }.onFailure { fail("Couldn't start listening.") }
    }

    private fun create(): SpeechRecognizer {
        val r = if (useOnDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
        r.setRecognitionListener(listener)
        return r
    }

    private fun restart(delayMs: Long = 0) {
        if (!wanted) return
        main.postDelayed({ listen() }, delayMs)
    }

    private fun fail(message: String) {
        stop()
        _state.value = _state.value.copy(error = message)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { lastSpeech = System.currentTimeMillis() }
        override fun onRmsChanged(rmsdB: Float) {
            _state.value = _state.value.copy(level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) {
                lastSpeech = System.currentTimeMillis()
                _state.value = _state.value.copy(partial = text)
            }
        }

        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            _state.value = _state.value.copy(partial = "")
            if (text.isNotBlank()) {
                lastSpeech = System.currentTimeMillis()
                onSegment(text)
            }
            restart()
        }

        override fun onError(error: Int) {
            _state.value = _state.value.copy(partial = "", level = 0f)
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> restart()
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> {
                    recognizer?.destroy(); recognizer = null; restart(300)
                }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail("Microphone permission is needed to dictate.")
                SpeechRecognizer.ERROR_AUDIO -> fail("The microphone is busy — stop the voice recording to dictate.")
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    fail("Speech needs a connection here. Download your language for offline speech in Android settings.")
                else -> {
                    // The on-device recognizer can lack a language pack (errors 12/13): fall back once.
                    if (useOnDevice) {
                        useOnDevice = false
                        recognizer?.destroy(); recognizer = null
                        _state.value = _state.value.copy(onDevice = false)
                        restart(200)
                    } else fail("Speech recognition stopped (error $error).")
                }
            }
        }
    }
}
