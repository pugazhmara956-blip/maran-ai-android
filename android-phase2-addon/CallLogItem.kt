package com.maran.ai.data.call

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data model representing a missed-call log entry returned by Guardian backend GET /api/calls.
 */
@Serializable
data class CallLogItem(
    val id: String,
    @SerialName("caller_number")
    val callerNumber: String,
    @SerialName("caller_name")
    val callerName: String? = null,
    val transcript: String? = null,
    val matter: String? = null,
    val urgency: String = "Medium",
    @SerialName("audio_recording_url")
    val audioRecordingUrl: String? = null,
    @SerialName("created_at")
    val createdAt: String
)

@Serializable
data class CallLogsResponse(
    val success: Boolean,
    val count: Int? = null,
    val data: List<CallLogItem> = emptyList(),
    val error: String? = null
)
