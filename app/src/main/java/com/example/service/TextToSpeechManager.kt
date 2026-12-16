package com.example.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

// Manages Android TextToSpeech playback preferring en-IN or ur-PK voices
class TextToSpeechManager(
    context: Context,
    private val onSpeechFinished: () -> Unit,
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            val enIn = Locale("en", "IN")
            val urPk = Locale("ur", "PK")

            when {
                isLocaleSupported(engine, enIn) -> engine.language = enIn
                isLocaleSupported(engine, urPk) -> engine.language = urPk
                else -> engine.language = Locale.US
            }

            engine.setSpeechRate(1.02f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    onSpeechFinished()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    onSpeechFinished()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                    onSpeechFinished()
                }
            })
            isReady = true
        }
    }

    private fun isLocaleSupported(engine: TextToSpeech, locale: Locale): Boolean {
        val result = engine.isLanguageAvailable(locale)
        return result == TextToSpeech.LANG_AVAILABLE ||
            result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
    }

    fun speak(text: String) {
        val cleanText = text
            .replace("*", "")
            .replace("#", "")
            .trim()
        if (!isReady || cleanText.isEmpty()) {
            onSpeechFinished()
            return
        }
        val utteranceId = UUID.randomUUID().toString()
        _isSpeaking.value = true
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        val wasSpeaking = _isSpeaking.value
        _isSpeaking.value = false
        if (wasSpeaking) {
            onSpeechFinished()
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isReady = false
        _isSpeaking.value = false
    }
}
