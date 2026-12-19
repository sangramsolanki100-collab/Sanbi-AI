package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class VoiceSpeakerManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var pendingSpeak: Triple<String, String, Long?>? = null
    private var currentSpeechRate: Float = 1.0f

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                tts?.setSpeechRate(currentSpeechRate)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        _speakingMessageId.value = null
                    }
                })
                pendingSpeak?.let { (text, lang, msgId) ->
                    pendingSpeak = null
                    speak(text, lang, msgId)
                }
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        currentSpeechRate = rate.coerceIn(0.75f, 1.5f)
        if (isReady) {
            tts?.setSpeechRate(currentSpeechRate)
        }
    }

    fun speak(text: String, languageCode: String = "en", messageId: Long? = null) {
        val clean = text
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .trim()
        if (clean.isEmpty()) return

        if (!isReady) {
            pendingSpeak = Triple(clean, languageCode, messageId)
            return
        }

        val engine = tts ?: return
        val hasDevanagari = clean.any { it in '\u0900'..'\u097F' }
        val locale = if (languageCode == "hi" || hasDevanagari) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.forLanguageTag("en-IN")
        }

        val availability = engine.setLanguage(locale)
        if (availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            engine.setLanguage(if (locale.language == "hi") Locale.forLanguageTag("hi") else Locale.US)
        }

        engine.setSpeechRate(currentSpeechRate)
        _speakingMessageId.value = messageId
        _isSpeaking.value = true
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        _speakingMessageId.value = null
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
    }
}
