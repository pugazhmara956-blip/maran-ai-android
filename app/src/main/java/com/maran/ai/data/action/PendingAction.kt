package com.maran.ai.data.action

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Supported Action Types in MARAN AI Integrator.
 */
object ActionTypes {
    const val SEND_EMAIL = "SEND_EMAIL"
    const val DRAFT_EMAIL = "DRAFT_EMAIL"
    const val CREATE_EVENT = "CREATE_EVENT"
    const val CREATE_TASK = "CREATE_TASK"
    const val SAVE_NOTE = "SAVE_NOTE"
}

/**
 * Action execution lifecycle states.
 */
object ActionStatuses {
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val REJECTED = "REJECTED"
    const val EXECUTED = "EXECUTED"
    const val FAILED = "FAILED"
}

@Serializable
data class EmailPayload(
    val to: String = "",
    val subject: String = "",
    val body: String = ""
)

@Serializable
data class EventPayload(
    val summary: String = "",
    val start: String = "",
    val end: String = "",
    val location: String? = null,
    val description: String? = null
)

@Serializable
data class TaskPayload(
    val title: String = "",
    val due: String? = null,
    val notes: String? = null
)

@Serializable
data class NotePayload(
    val title: String = "",
    val content: String = "",
    val tags: List<String> = emptyList()
)

/**
 * Core PendingAction entity reflecting the Supabase public.pending_actions record.
 */
@Serializable
data class PendingAction(
    val id: String,
    @SerialName("action_type")
    val actionType: String,
    val title: String,
    val payload: JsonElement,
    val status: String = ActionStatuses.PENDING,
    @SerialName("execution_result")
    val executionResult: JsonElement? = null,
    @SerialName("error_message")
    val errorMessage: String? = null,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("decided_at")
    val decidedAt: String? = null
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    }

    fun parseEmailPayload(): EmailPayload? = runCatching {
        json.decodeFromJsonElement<EmailPayload>(payload)
    }.getOrNull()

    fun parseEventPayload(): EventPayload? = runCatching {
        json.decodeFromJsonElement<EventPayload>(payload)
    }.getOrNull()

    fun parseTaskPayload(): TaskPayload? = runCatching {
        json.decodeFromJsonElement<TaskPayload>(payload)
    }.getOrNull()

    fun parseNotePayload(): NotePayload? = runCatching {
        json.decodeFromJsonElement<NotePayload>(payload)
    }.getOrNull()
}

@Serializable
data class ActionsResponse(
    val success: Boolean,
    val count: Int? = null,
    val data: List<PendingAction> = emptyList(),
    val error: String? = null
)

@Serializable
data class ActionDetailResponse(
    val success: Boolean,
    val status: String? = null,
    val action: PendingAction? = null,
    val error: String? = null
)

@Serializable
data class GoogleAuthStatus(
    val connected: Boolean = false,
    val email: String? = null
)

@Serializable
data class GoogleStatusResponse(
    val success: Boolean,
    val data: GoogleAuthStatus? = null,
    val error: String? = null
)

@Serializable
data class AgentPlanRequest(
    val message: String
)

@Serializable
data class AgentPlanResponse(
    val success: Boolean,
    val reply: String? = null,
    val actions: List<PendingAction> = emptyList(),
    val error: String? = null
)
