package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JarvisStorage
import com.example.model.ActiveTimer
import com.example.model.AssistantStatus
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.NoteItem
import com.example.service.GeminiResult
import com.example.service.GeminiService
import com.example.service.LocalCommandProcessor
import com.example.service.LocalCommandResult
import com.example.service.NotificationHelper
import com.example.service.SpeechRecognitionManager
import com.example.service.TextToSpeechManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

data class JarvisUiState(
    val apiKey: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val wakeWordEnabled: Boolean = false,
    val showSettings: Boolean = false,
    val showNotesDrawer: Boolean = false,
    val activeTimer: ActiveTimer? = null,
    val inputText: String = "",
)

sealed class JarvisUiEvent {
    data object RequestNotificationPermission : JarvisUiEvent()
    data class OpenUrl(val url: String) : JarvisUiEvent()
}

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val storage = JarvisStorage(appContext)
    private val geminiService = GeminiService(appContext)

    private val _uiState = MutableStateFlow(
        JarvisUiState(
            apiKey = storage.getApiKey(),
            messages = storage.loadChatHistory(),
            notes = storage.loadNotes(),
            wakeWordEnabled = storage.isWakeWordEnabled(),
            showSettings = storage.getApiKey().isBlank(),
        ),
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<JarvisUiEvent>()
    val events = _events.asSharedFlow()

    private val isThinking = MutableStateFlow(false)

    private val ttsManager = TextToSpeechManager(
        context = appContext,
        onSpeechFinished = {
            speechManager.resumeAfterTtsIfWakeWordActive()
        },
    )

    private val speechManager = SpeechRecognitionManager(
        context = appContext,
        onTranscript = { transcript -> handleSpokenTranscript(transcript) },
        onPermissionDenied = { onMicPermissionDenied() },
        onErrorMessage = { msg -> appendJarvisMessage(msg, isError = true, speakAloud = false) },
    )

    val partialTranscript: StateFlow<String> = speechManager.partialText

    val assistantStatus: StateFlow<AssistantStatus> = combine(
        isThinking,
        ttsManager.isSpeaking,
        speechManager.isListening,
    ) { thinking, speaking, listening ->
        when {
            thinking -> AssistantStatus.THINKING
            speaking -> AssistantStatus.SPEAKING
            listening -> AssistantStatus.LISTENING
            else -> AssistantStatus.READY
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantStatus.READY)

    private var timerJob: Job? = null

    init {
        NotificationHelper.ensureChannel(appContext)
        speechManager.setWakeWordMode(_uiState.value.wakeWordEnabled)
    }

    fun onPermissionGrantedForMic(startWakeOrListen: Boolean) {
        if (startWakeOrListen) {
            speechManager.startListening()
        }
    }

    fun onMicPermissionDenied() {
        _uiState.update { it.copy(wakeWordEnabled = false) }
        storage.setWakeWordEnabled(false)
        speechManager.setWakeWordMode(false)
        speechManager.stopListening(disableRestart = true)
        appendJarvisMessage(
            text = "Microphone permission nahi mili. Allow karne ke liye Android Settings > Apps > Pardhan Jarvis > Permissions mein ja kar Microphone ko Allow karein.",
            isError = true,
            speakAloud = false,
        )
    }

    fun toggleListening() {
        if (_uiState.value.apiKey.isBlank()) {
            _uiState.update { it.copy(showSettings = true) }
            return
        }
        if (speechManager.isListening.value) {
            speechManager.stopListening(disableRestart = !_uiState.value.wakeWordEnabled)
        } else {
            ttsManager.stop()
            speechManager.startListening()
        }
    }

    fun setWakeWordEnabled(enabled: Boolean, hasMicPermission: Boolean) {
        _uiState.update { it.copy(wakeWordEnabled = enabled) }
        storage.setWakeWordEnabled(enabled)
        speechManager.setWakeWordMode(enabled)

        if (enabled) {
            if (_uiState.value.apiKey.isBlank()) {
                _uiState.update { it.copy(wakeWordEnabled = false, showSettings = true) }
                storage.setWakeWordEnabled(false)
                speechManager.setWakeWordMode(false)
                return
            }
            if (hasMicPermission) {
                speechManager.startListening()
            }
        } else {
            speechManager.stopListening(disableRestart = true)
        }
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun updateInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendTypedInput() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(inputText = "") }
        processUserCommand(text)
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettings = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettings = false) }
    }

    fun saveApiKey(key: String) {
        storage.saveApiKey(key)
        _uiState.update { it.copy(apiKey = key.trim()) }
    }

    fun clearApiKey() {
        storage.clearApiKey()
        _uiState.update { it.copy(apiKey = "", wakeWordEnabled = false) }
        storage.setWakeWordEnabled(false)
        speechManager.setWakeWordMode(false)
        speechManager.stopListening(disableRestart = true)
    }

    fun openNotesDrawer() {
        _uiState.update { it.copy(showNotesDrawer = true) }
    }

    fun closeNotesDrawer() {
        _uiState.update { it.copy(showNotesDrawer = false) }
    }

    fun deleteNote(id: String) {
        val updated = _uiState.value.notes.filterNot { it.id == id }
        _uiState.update { it.copy(notes = updated) }
        storage.saveNotes(updated)
    }

    fun clearAllNotes() {
        _uiState.update { it.copy(notes = emptyList()) }
        storage.saveNotes(emptyList())
    }

    fun clearChat() {
        _uiState.update { it.copy(messages = emptyList()) }
        storage.clearChatHistory()
    }

    fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
        _uiState.update { it.copy(activeTimer = null) }
        appendJarvisMessage("Timer band kar diya hai.", isError = false, speakAloud = true)
    }

    private fun handleSpokenTranscript(transcript: String) {
        if (_uiState.value.wakeWordEnabled) {
            val extracted = extractCommandAfterWakeWord(transcript) ?: return
            if (extracted.isBlank()) {
                appendJarvisMessage("Ji boliye, main sun raha hoon.", isError = false, speakAloud = true)
                return
            }
            processUserCommand(extracted)
        } else {
            processUserCommand(transcript)
        }
    }

    private fun extractCommandAfterWakeWord(transcript: String): String? {
        val wakeRegex = Regex("""\bjarvis\b""", RegexOption.IGNORE_CASE)
        val match = wakeRegex.find(transcript) ?: return null
        return transcript.substring(match.range.last + 1)
            .trimStart(',', '.', ':', ';', '-', '!', '?', ' ')
            .trim()
    }

    private fun processUserCommand(command: String) {
        appendUserMessage(command)

        when (val local = LocalCommandProcessor.process(command)) {
            is LocalCommandResult.ReplyOnly -> {
                appendJarvisMessage(local.reply, isError = false, speakAloud = true)
            }
            is LocalCommandResult.StartTimer -> {
                startCountdownTimer(local.minutes)
                appendJarvisMessage(local.reply, isError = false, speakAloud = true)
            }
            is LocalCommandResult.ScheduleReminder -> {
                scheduleReminder(local.reminderText, local.delayMinutes)
                appendJarvisMessage(local.reply, isError = false, speakAloud = true)
            }
            is LocalCommandResult.SaveNote -> {
                val newNote = NoteItem(text = local.noteText)
                val updated = listOf(newNote) + _uiState.value.notes
                _uiState.update { it.copy(notes = updated) }
                storage.saveNotes(updated)
                appendJarvisMessage(local.reply, isError = false, speakAloud = true)
            }
            is LocalCommandResult.OpenNotes -> {
                _uiState.update { it.copy(showNotesDrawer = true) }
                appendJarvisMessage(local.reply, isError = false, speakAloud = true)
            }
            is LocalCommandResult.OpenWebsite -> {
                appendJarvisMessage(local.reply, isError = false, speakAloud = true)
                viewModelScope.launch {
                    _events.emit(JarvisUiEvent.OpenUrl(local.url))
                }
            }
            LocalCommandResult.NotHandled -> {
                queryGemini(command)
            }
        }
    }

    private fun queryGemini(prompt: String) {
        val apiKey = _uiState.value.apiKey
        if (apiKey.isBlank()) {
            appendJarvisMessage(
                text = "Pehle Settings mein apni Gemini API key add karein.",
                isError = true,
                speakAloud = false,
            )
            _uiState.update { it.copy(showSettings = true) }
            return
        }

        val historySnapshot = _uiState.value.messages
        viewModelScope.launch {
            isThinking.value = true
            val result = geminiService.generateReply(
                apiKey = apiKey,
                history = historySnapshot,
                userPrompt = prompt,
            )
            isThinking.value = false

            when (result) {
                is GeminiResult.Success -> {
                    appendJarvisMessage(result.reply, isError = false, speakAloud = true)
                }
                is GeminiResult.Error -> {
                    appendJarvisMessage(result.message, isError = true, speakAloud = false)
                }
            }
        }
    }

    private fun startCountdownTimer(minutes: Double) {
        timerJob?.cancel()
        val totalSeconds = (minutes * 60.0).roundToLong().coerceAtLeast(1L)
        timerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining >= 0) {
                _uiState.update {
                    it.copy(activeTimer = ActiveTimer(totalSeconds = totalSeconds, remainingSeconds = remaining))
                }
                if (remaining == 0L) break
                delay(1000L)
                remaining--
            }
            _uiState.update { it.copy(activeTimer = null) }
            NotificationHelper.showReminderNotification(
                context = appContext,
                title = "Pardhan Jarvis Timer",
                body = "Timer khatam ho gaya!",
            )
            appendJarvisMessage("Timer khatam ho gaya! Time up, Boss.", isError = false, speakAloud = true)
        }
    }

    private fun scheduleReminder(reminderText: String, delayMinutes: Double) {
        viewModelScope.launch {
            if (!NotificationHelper.hasNotificationPermission(appContext)) {
                _events.emit(JarvisUiEvent.RequestNotificationPermission)
            }
            val delayMillis = (delayMinutes * 60_000.0).roundToLong().coerceAtLeast(1000L)
            delay(delayMillis)
            NotificationHelper.showReminderNotification(
                context = appContext,
                title = "Pardhan Jarvis Yaad Dahani",
                body = reminderText,
            )
            appendJarvisMessage("Yaad dahani: $reminderText", isError = false, speakAloud = true)
        }
    }

    private fun appendUserMessage(text: String) {
        val message = ChatMessage(sender = MessageSender.USER, text = text)
        val updated = _uiState.value.messages + message
        _uiState.update { it.copy(messages = updated) }
        storage.saveChatHistory(updated)
    }

    private fun appendJarvisMessage(text: String, isError: Boolean, speakAloud: Boolean) {
        val message = ChatMessage(sender = MessageSender.JARVIS, text = text, isError = isError)
        val updated = _uiState.value.messages + message
        _uiState.update { it.copy(messages = updated) }
        storage.saveChatHistory(updated)

        if (speakAloud) {
            speechManager.pauseForTts()
            ttsManager.speak(text)
        }
    }

    fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (_: Exception) {
            appendJarvisMessage("Website kholne mein masla aaya.", isError = true, speakAloud = false)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        speechManager.destroy()
        ttsManager.shutdown()
    }
}
