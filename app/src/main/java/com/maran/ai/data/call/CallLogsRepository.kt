package com.maran.ai.data.call

import android.util.Log
import com.maran.ai.BuildConfig
import com.maran.ai.MaranApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class CallLogsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {

    /**
     * Reads Guardian backend URL from SecurityManager encrypted preferences,
     * falling back to BuildConfig or default Render URL.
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
     * Fetches recent call logs from Guardian backend.
     */
    suspend fun fetchRecentCallLogs(limit: Int = 50): Result<List<CallLogItem>> = withContext(Dispatchers.IO) {
        val endpoint = "${baseUrl.trimEnd('/')}/api/calls?limit=$limit"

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
                    IOException("Server returned HTTP ${response.code}: $bodyString")
                )
            }

            val parsedResponse = json.decodeFromString<CallLogsResponse>(bodyString)
            if (parsedResponse.success) {
                Result.success(parsedResponse.data)
            } else {
                Result.failure(IOException(parsedResponse.error ?: "Failed to retrieve call logs"))
            }
        } catch (e: Exception) {
            Log.w("CallLogsRepository", "Failed to fetch call logs: ${e.message}")
            Result.failure(e)
        }
    }
}
