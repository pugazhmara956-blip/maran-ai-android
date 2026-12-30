package com.kurama.app.llm

import kotlinx.coroutines.delay

/**
 * Offline stand-in so the chat flow can be tested end-to-end
 * before any real AI provider is wired in.
 */
class EchoProvider : LlmProvider {

    override val id: String = "echo"
    override val displayName: String = "Echo (offline test)"

    override suspend fun reply(history: List<ChatMessage>): Result<String> {
        delay(400) // simulate network latency
        val lastUserText = history.lastOrNull { it.role == ChatMessage.Role.USER }?.text
            ?: return Result.failure(IllegalArgumentException("No user message in history"))
        return Result.success(
            "Neenga sonnadhu: \"$lastUserText\". Real AI provider innum connect aagala."
        )
    }
}
