package com.maran.ai.data.action

import android.util.Log
import com.maran.ai.BuildConfig
import com.maran.ai.MaranApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ActionsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Reads Guardian / Integrator backend URL from SecurityManager encrypted preferences,
     * falling back to BuildConfig or Render host.
     */
    val baseUrl: String
        get() {
            return try {
                val fromSettings = MaranApplication.instance.securityManager.getGuardianBackendUrl()
                if (fromSettings.isNotBlank()) fromSettings else BuildConfig.GUARDIAN_BACKEND_URL
            } catch (_: Throwable) {
                "https://maran-ai-guardian.onrender.com"
            }
        }

    val authToken: String
        get() {
            return try {
                val fromSettings = MaranApplication.instance.securityManager.getGuardianApiToken()
                if (fromSettings.isNotBlank()) fromSettings else BuildConfig.GUARDIAN_AUTH_TOKEN
            } catch (_: Throwable) {
                ""
            }
        }

    /**
     * Fetches actions from backend approval queue.
     * @param status Optional filter: "PENDING", "EXECUTED", "REJECTED", or null for all.
     */
    suspend fun fetchActions(status: String? = null): Result<List<PendingAction>> = withContext(Dispatchers.IO) {
        val endpoint = if (!status.isNullOrBlank()) {
            "${baseUrl.trimEnd('/')}/api/actions?status=$status"
        } else {
            "${baseUrl.trimEnd('/')}/api/actions"
        }

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .get()

        if (authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $authToken")
        }

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            val bodyString = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IOException("HTTP ${response.code}: $bodyString")
                )
            }

            val parsed = json.decodeFromString<ActionsResponse>(bodyString)
            if (parsed.success) {
                Result.success(parsed.data)
            } else {
                Result.failure(IOException(parsed.error ?: "Failed to retrieve actions"))
            }
        } catch (e: Exception) {
            Log.w("ActionsRepository", "fetchActions failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Approves and executes a staged action through the Human-in-the-Loop gateway.
     */
    suspend fun approveAction(actionId: String): Result<PendingAction> = withContext(Dispatchers.IO) {
        val endpoint = "${baseUrl.trimEnd('/')}/api/actions/$actionId/approve"

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .post("{}".toRequestBody(jsonMediaType))

        if (authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $authToken")
        }

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            val bodyString = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IOException("HTTP ${response.code}: $bodyString")
                )
            }

            val parsed = json.decodeFromString<ActionDetailResponse>(bodyString)
            if (parsed.success && parsed.action != null) {
                Result.success(parsed.action)
            } else {
                Result.failure(IOException(parsed.error ?: "Action execution failed."))
            }
        } catch (e: Exception) {
            Log.e("ActionsRepository", "approveAction failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Rejects and cancels a staged action.
     */
    suspend fun rejectAction(actionId: String): Result<PendingAction> = withContext(Dispatchers.IO) {
        val endpoint = "${baseUrl.trimEnd('/')}/api/actions/$actionId/reject"

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .post("{}".toRequestBody(jsonMediaType))

        if (authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $authToken")
        }

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            val bodyString = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IOException("HTTP ${response.code}: $bodyString")
                )
            }

            val parsed = json.decodeFromString<ActionDetailResponse>(bodyString)
            if (parsed.success && parsed.action != null) {
                Result.success(parsed.action)
            } else {
                Result.failure(IOException(parsed.error ?: "Action rejection failed."))
            }
        } catch (e: Exception) {
            Log.e("ActionsRepository", "rejectAction failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Checks whether Google Workspace is linked on the backend.
     */
    suspend fun checkGoogleAuthStatus(): Result<GoogleAuthStatus> = withContext(Dispatchers.IO) {
        val endpoint = "${baseUrl.trimEnd('/')}/api/auth/google/status"

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .get()

        if (authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $authToken")
        }

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            val bodyString = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext Result.success(GoogleAuthStatus(connected = false))
            }

            val parsed = json.decodeFromString<GoogleStatusResponse>(bodyString)
            Result.success(parsed.data ?: GoogleAuthStatus(connected = false))
        } catch (e: Exception) {
            Result.success(GoogleAuthStatus(connected = false))
        }
    }

    /**
     * Sends message to the Agent Planner, receiving conversational reply and created pending actions.
     */
    suspend fun planAgentActions(userMessage: String): Result<AgentPlanResponse> = withContext(Dispatchers.IO) {
        val endpoint = "${baseUrl.trimEnd('/')}/api/agent/plan"
        val requestJson = json.encodeToString(AgentPlanRequest(message = userMessage))

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .post(requestJson.toRequestBody(jsonMediaType))

        if (authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $authToken")
        }

        try {
            val response = client.newCall(requestBuilder.build()).execute()
            val bodyString = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IOException("HTTP ${response.code}: $bodyString")
                )
            }

            val parsed = json.decodeFromString<AgentPlanResponse>(bodyString)
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
