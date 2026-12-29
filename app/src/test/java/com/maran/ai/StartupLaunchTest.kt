package com.maran.ai

import com.maran.ai.crash.CrashLogger
import com.maran.ai.data.action.ActionStatuses
import com.maran.ai.data.action.ActionTypes
import com.maran.ai.data.action.EmailPayload
import com.maran.ai.data.action.EventPayload
import com.maran.ai.data.action.NotePayload
import com.maran.ai.data.action.PendingAction
import com.maran.ai.data.action.TaskPayload
import com.maran.ai.data.call.CallLogItem
import com.maran.ai.data.call.CallLogsResponse
import com.maran.ai.ui.navigation.Screen
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

/**
 * StartupLaunchTest: Validates navigation structure, data serialization,
 * and crash report diagnostic formatting to guarantee safe startup.
 */
class StartupLaunchTest {

    @Test
    fun testAllSevenNavigationScreensAreConfigured() {
        val screens = Screen.items
        assertEquals("There must be exactly 7 navigation screens", 7, screens.size)

        val expectedRoutes = setOf("chat", "calls", "approvals", "avatar", "reminders", "vault", "settings")
        val actualRoutes = screens.map { it.route }.toSet()
        assertEquals("All expected routes must be registered", expectedRoutes, actualRoutes)

        val uniqueRoutes = screens.map { it.route }.distinct()
        assertEquals("All screen routes must be unique", 7, uniqueRoutes.size)

        val uniqueTitles = screens.map { it.title }.distinct()
        assertEquals("All screen titles must be unique", 7, uniqueTitles.size)
    }

    @Test
    fun testCrashLoggerFormatsDiagnosticsCorrectly() {
        val rootCause = IllegalStateException("Native library failed to load")
        val topException = RuntimeException("MainActivity startup crash", rootCause)

        val formatted = CrashLogger.getFormattedCrashDetails(topException, "main")

        assertTrue("Report must contain header", formatted.contains("MARAN AI STARTUP & RUNTIME CRASH REPORT"))
        assertTrue("Report must contain top exception", formatted.contains("MainActivity startup crash"))
        assertTrue("Report must contain root cause", formatted.contains("Native library failed to load"))
        assertTrue("Report must contain cause hierarchy", formatted.contains("Caused by: java.lang.IllegalStateException"))
        assertTrue("Report must contain stack trace section", formatted.contains("----------------- STACK TRACE -----------------"))
    }

    @Test
    fun testCallLogSerialization() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val rawJson = """
            {
              "success": true,
              "count": 1,
              "data": [
                {
                  "id": "11111111-2222-3333-4444-555555555555",
                  "caller_number": "919876543210",
                  "caller_name": "Suresh",
                  "transcript": "Urgent meeting at 4 PM",
                  "matter": "Discuss project deadline",
                  "urgency": "High",
                  "audio_recording_url": "https://example.com/recording.mp3",
                  "created_at": "2026-12-29T10:00:00Z"
                }
              ]
            }
        """.trimIndent()

        val response = json.decodeFromString<CallLogsResponse>(rawJson)
        assertTrue("Response success flag must be true", response.success)
        assertEquals("Must contain 1 call log item", 1, response.data.size)

        val item = response.data[0]
        assertEquals("11111111-2222-3333-4444-555555555555", item.id)
        assertEquals("919876543210", item.callerNumber)
        assertEquals("Suresh", item.callerName)
        assertEquals("High", item.urgency)
    }

    @Test
    fun testPendingActionPayloadParsing() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }

        val emailPayloadJson = buildJsonObject {
            put("to", "pugazh@example.com")
            put("subject", "Budget Review")
            put("body", "Please find the attached Q1 budget.")
        }

        val action = PendingAction(
            id = "act-101",
            actionType = ActionTypes.SEND_EMAIL,
            title = "Send email to pugazh",
            payload = emailPayloadJson,
            status = ActionStatuses.PENDING,
            createdAt = "2026-12-29T09:00:00Z"
        )

        val parsedEmail = action.parseEmailPayload()
        assertNotNull("Email payload must be parsed correctly", parsedEmail)
        assertEquals("pugazh@example.com", parsedEmail?.to)
        assertEquals("Budget Review", parsedEmail?.subject)
        assertEquals("Please find the attached Q1 budget.", parsedEmail?.body)
    }

    @Test
    fun testActionStatusesAndTypes() {
        assertEquals("SEND_EMAIL", ActionTypes.SEND_EMAIL)
        assertEquals("DRAFT_EMAIL", ActionTypes.DRAFT_EMAIL)
        assertEquals("CREATE_EVENT", ActionTypes.CREATE_EVENT)
        assertEquals("CREATE_TASK", ActionTypes.CREATE_TASK)
        assertEquals("SAVE_NOTE", ActionTypes.SAVE_NOTE)

        assertEquals("PENDING", ActionStatuses.PENDING)
        assertEquals("APPROVED", ActionStatuses.APPROVED)
        assertEquals("REJECTED", ActionStatuses.REJECTED)
        assertEquals("EXECUTED", ActionStatuses.EXECUTED)
        assertEquals("FAILED", ActionStatuses.FAILED)
    }
}
