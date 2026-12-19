package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.model.LanguageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface VoiceListenState {
    data object Idle : VoiceListenState
    data class Listening(val partialText: String = "", val rmsNormalized: Float = 0.15f) : VoiceListenState
    data class Error(val message: String) : VoiceListenState
}

class VoiceRecognizerManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var lastPartial: String = ""

    private val _state = MutableStateFlow<VoiceListenState>(VoiceListenState.Idle)
    val state: StateFlow<VoiceListenState> = _state.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageMode: LanguageMode) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.value = VoiceListenState.Error(
                    "Voice recognition service is unavailable on this device. You can type commands below."
                )
                return@post
            }

            stopInternal()
            lastPartial = ""

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = VoiceListenState.Listening(partialText = "", rmsNormalized = 0.18f)
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val current = _state.value
                    if (current is VoiceListenState.Listening) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.1f, 1f)
                        _state.value = current.copy(rmsNormalized = normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during voice recognition."
                        SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that. Please try speaking again."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Try again in a moment."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_CLIENT -> ""
                        else -> "Voice recognition could not complete."
                    }
                    stopInternal()
                    if (lastPartial.isNotBlank() && error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        val text = lastPartial.trim()
                        lastPartial = ""
                        _state.value = VoiceListenState.Idle
                        onFinalTranscript(text)
                    } else if (message.isNotEmpty()) {
                        _state.value = VoiceListenState.Error(message)
                    } else {
                        _state.value = VoiceListenState.Idle
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim().orEmpty().ifBlank { lastPartial.trim() }
                    lastPartial = ""
                    stopInternal()
                    _state.value = VoiceListenState.Idle
                    if (spoken.isNotBlank()) {
                        onFinalTranscript(spoken)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        lastPartial = partial
                        val rms = (_state.value as? VoiceListenState.Listening)?.rmsNormalized ?: 0.3f
                        _state.value = VoiceListenState.Listening(partialText = partial, rmsNormalized = rms)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageMode.speechLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageMode.speechLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }

            speechRecognizer = recognizer
            _state.value = VoiceListenState.Listening()
            recognizer.startListening(intent)
        }
    }

    fun stopListening() {
        mainHandler.post {
            stopInternal()
            _state.value = VoiceListenState.Idle
        }
    }

    fun clearError() {
        if (_state.value is VoiceListenState.Error) {
            _state.value = VoiceListenState.Idle
        }
    }

    fun destroy() {
        mainHandler.post {
            stopInternal()
            _state.value = VoiceListenState.Idle
        }
    }

    private fun stopInternal() {
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }
}
