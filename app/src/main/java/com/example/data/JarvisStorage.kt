package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.NoteItem
import org.json.JSONArray
import org.json.JSONObject

// Local persistence backed by SharedPreferences (Android equivalent of localStorage)
class JarvisStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiKey(): String = prefs.getString(KEY_API_KEY, "")?.trim().orEmpty()

    fun saveApiKey(apiKey: String) {
        prefs.edit().putString(KEY_API_KEY, apiKey.trim()).apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    fun isWakeWordEnabled(): Boolean = prefs.getBoolean(KEY_WAKE_WORD, false)

    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WAKE_WORD, enabled).apply()
    }

    fun loadChatHistory(): List<ChatMessage> {
        val raw = prefs.getString(KEY_CHAT_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val senderStr = obj.optString("sender", MessageSender.JARVIS.name)
                    val sender = runCatching { MessageSender.valueOf(senderStr) }
                        .getOrDefault(MessageSender.JARVIS)
                    add(
                        ChatMessage(
                            id = obj.optString("id"),
                            sender = sender,
                            text = obj.optString("text"),
                            isError = obj.optBoolean("isError", false),
                            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveChatHistory(messages: List<ChatMessage>) {
        // Persist the recent conversation (up to 40 messages for UI, last 10 sent to Gemini)
        val trimmed = messages.takeLast(40)
        val array = JSONArray()
        trimmed.forEach { msg ->
            array.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("sender", msg.sender.name)
                    put("text", msg.text)
                    put("isError", msg.isError)
                    put("timestampMillis", msg.timestampMillis)
                }
            )
        }
        prefs.edit().putString(KEY_CHAT_HISTORY, array.toString()).apply()
    }

    fun clearChatHistory() {
        prefs.edit().remove(KEY_CHAT_HISTORY).apply()
    }

    fun loadNotes(): List<NoteItem> {
        val raw = prefs.getString(KEY_NOTES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        NoteItem(
                            id = obj.optString("id"),
                            text = obj.optString("text"),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveNotes(notes: List<NoteItem>) {
        val array = JSONArray()
        notes.forEach { note ->
            array.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("text", note.text)
                    put("createdAtMillis", note.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_NOTES, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "pardhan_jarvis_prefs"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_CHAT_HISTORY = "chat_history_json"
        private const val KEY_NOTES = "notes_json"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
    }
}
