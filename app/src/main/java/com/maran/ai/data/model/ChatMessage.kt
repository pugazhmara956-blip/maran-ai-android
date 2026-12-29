package com.maran.ai.data.model

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: ActionType? = null,
    val actionDetail: String? = null
)

enum class MessageSender {
    USER,
    ASSISTANT
}

enum class ActionType {
    SAVE_MEMORY,
    SET_REMINDER
}
