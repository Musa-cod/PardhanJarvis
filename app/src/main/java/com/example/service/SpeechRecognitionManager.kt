package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Manages Android SpeechRecognizer on the main thread with tap-to-listen and Wake Word modes
class SpeechRecognitionManager(
    private val context: Context,
    private val onTranscript: (String) -> Unit,
    private val onPermissionDenied: () -> Unit,
    private val onErrorMessage: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private var wakeWordMode = false
    private var shouldKeepRestarting = false
    private var pausedForSpeechOutput = false

    fun setWakeWordMode(enabled: Boolean) {
        wakeWordMode = enabled
        shouldKeepRestarting = enabled
    }

    fun pauseForTts() {
        pausedForSpeechOutput = true
        stopInternal(keepWakeRestartFlag = true)
    }

    fun resumeAfterTtsIfWakeWordActive() {
        pausedForSpeechOutput = false
        if (wakeWordMode && shouldKeepRestarting) {
            scheduleRestart(delayMs = 350L)
        }
    }

    fun startListening() {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onErrorMessage("Is phone mein Speech Recognition available nahi hai.")
                return@post
            }
            pausedForSpeechOutput = false
            shouldKeepRestarting = wakeWordMode
            startRecognizerNow()
        }
    }

    fun stopListening(disableRestart: Boolean = true) {
        mainHandler.post {
            if (disableRestart) {
                shouldKeepRestarting = false
            }
            stopInternal(keepWakeRestartFlag = !disableRestart)
        }
    }

    private fun stopInternal(keepWakeRestartFlag: Boolean) {
        mainHandler.removeCallbacksAndMessages(null)
        if (!keepWakeRestartFlag) {
            shouldKeepRestarting = false
        }
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        _isListening.value = false
        _partialText.value = ""
    }

    private fun startRecognizerNow() {
        try {
            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(listener)
                }
            } else {
                recognizer?.cancel()
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _partialText.value = ""
            _isListening.value = true
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            _isListening.value = false
            onErrorMessage("Mic shuru karne mein error aaya. Dobara try karein.")
        }
    }

    private fun scheduleRestart(delayMs: Long = 450L) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (wakeWordMode && shouldKeepRestarting && !pausedForSpeechOutput) {
                startRecognizerNow()
            }
        }, delayMs)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _isListening.value = false
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _partialText.value = ""

            when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    shouldKeepRestarting = false
                    onPermissionDenied()
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                -> {
                    if (wakeWordMode && shouldKeepRestarting && !pausedForSpeechOutput) {
                        scheduleRestart(300L)
                    }
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    if (wakeWordMode && shouldKeepRestarting && !pausedForSpeechOutput) {
                        scheduleRestart(600L)
                    }
                }
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                -> {
                    if (!wakeWordMode) {
                        onErrorMessage("Internet ya speech service connect nahi ho rahi.")
                    } else if (shouldKeepRestarting && !pausedForSpeechOutput) {
                        scheduleRestart(1500L)
                    }
                }
                SpeechRecognizer.ERROR_CLIENT -> {
                    // Normal cancellation; restart only if wake word is active
                    if (wakeWordMode && shouldKeepRestarting && !pausedForSpeechOutput) {
                        scheduleRestart(500L)
                    }
                }
                else -> {
                    if (!wakeWordMode) {
                        onErrorMessage("Awaaz samajh nahi aayi, dobara bolein.")
                    } else if (shouldKeepRestarting && !pausedForSpeechOutput) {
                        scheduleRestart(800L)
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _partialText.value = ""
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim().orEmpty()

            if (text.isNotEmpty()) {
                onTranscript(text)
            }

            if (wakeWordMode && shouldKeepRestarting && !pausedForSpeechOutput) {
                scheduleRestart(400L)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                _partialText.value = text
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun destroy() {
        mainHandler.removeCallbacksAndMessages(null)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }
}
