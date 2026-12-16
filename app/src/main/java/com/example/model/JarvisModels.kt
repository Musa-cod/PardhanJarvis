package com.example.model

import java.util.UUID

enum class AssistantStatus {
    READY,
    LISTENING,
    THINKING,
    SPEAKING,
}

enum class MessageSender {
    USER,
    JARVIS,
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
)

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class ActiveTimer(
    val totalSeconds: Long,
    val remainingSeconds: Long,
)
