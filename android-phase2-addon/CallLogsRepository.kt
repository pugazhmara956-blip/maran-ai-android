package com.maran.ai.data.call

import com.maran.ai.BuildConfig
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
     * Reads Guardian backend URL and Bearer token from BuildConfig,
     * falling back to local defaults if fields are not yet generated.
     */
    private val baseUrl: String
        get() = try {
            val field = BuildConfig::class.java.getField("GUARDIAN_BACKEND_URL")
            (field.get(null) as? String)?.takeIf { it.isNotBlank() }
                ?: "https://maran-ai-guardian.onrender.com"
        } catch (_: Exception) {
            "https://maran-ai-guardian.onrender.com"
        }

    private val authToken: String
        get() = try {
            val field = BuildConfig::class.java.getField("GUARDIAN_AUTH_TOKEN")
            (field.get(null) as? String)?.takeIf { it.isNotBlank() } ?: ""
        } catch (_: Exception) {
            ""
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
                    IOException("Server error (${response.code}): $bodyString")
                )
            }

            val parsedResponse = json.decodeFromString<CallLogsResponse>(bodyString)
            if (parsedResponse.success) {
                Result.success(parsedResponse.data)
            } else {
                Result.failure(IOException(parsedResponse.error ?: "Failed to retrieve call logs"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
