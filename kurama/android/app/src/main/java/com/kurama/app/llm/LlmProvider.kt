package com.kurama.app.llm

/** One turn in the conversation. */
data class ChatMessage(
    val role: Role,
    val text: String,
) {
    enum class Role { USER, ASSISTANT }
}

/**
 * Provider abstraction. Gemini, OpenAI or a local model (llama.cpp / Ollama)
 * plug in behind this interface, so the reasoning core never imports a vendor SDK.
 */
interface LlmProvider {
    /** Stable machine id, stored in settings. */
    val id: String

    /** Name shown in the settings screen. */
    val displayName: String

    /** Returns the assistant reply for the full history (last item is the user's latest message). */
    suspend fun reply(history: List<ChatMessage>): Result<String>
}
