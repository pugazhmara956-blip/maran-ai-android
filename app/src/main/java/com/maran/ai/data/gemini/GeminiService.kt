package com.maran.ai.data.gemini

import com.maran.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object GeminiServiceConfig {
    /**
     * Primary Gemini model configured as a single constant.
     * Easy to switch between models (e.g., gemini-3.5-flash-lite, gemini-2.5-flash, gemini-1.5-flash).
     */
    const val GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
}

class GeminiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build(),
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }
) {

    /**
     * Sends conversation messages to Gemini REST API and extracts natural speech text + any structured actions.
     */
    suspend fun generateResponse(
        history: List<Pair<String, String>>, // role to message text
        currentVaultMemories: List<String> = emptyList(),
        apiKeyOverride: String? = null
    ): AssistantReply = withContext(Dispatchers.IO) {
        val savedKey = try {
            com.maran.ai.MaranApplication.instance.securityManager.getGeminiApiKey()
        } catch (_: Throwable) {
            ""
        }

        val apiKey = apiKeyOverride?.takeIf { it.isNotBlank() }
            ?: savedKey.takeIf { it.isNotBlank() }
            ?: BuildConfig.GEMINI_API_KEY

        if (apiKey.isBlank()) {
            return@withContext AssistantReply(
                messageText = "Vanakkam! Gemini API Key is not configured yet. Go to Settings tab to enter your Gemini API key (or set GEMINI_API_KEY in build)."
            )
        }

        val currentTime = System.currentTimeMillis()
        val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy, hh:mm a (z)", Locale.getDefault())
        val formattedTime = sdf.format(Date(currentTime))

        val systemPrompt = buildSystemPrompt(formattedTime, currentTime, currentVaultMemories)

        val contents = history.map { (role, text) ->
            Content(
                role = if (role == "USER") "user" else "model",
                parts = listOf(Part(text = text))
            )
        }

        val geminiRequest = GeminiRequest(
            contents = contents,
            systemInstruction = Content(
                parts = listOf(Part(text = systemPrompt))
            ),
            generationConfig = GenerationConfig(
                temperature = 0.7f,
                maxOutputTokens = 1200
            )
        )

        val requestBodyJson = json.encodeToString(geminiRequest)
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = requestBodyJson.toRequestBody(mediaType)

        val url = "${GeminiServiceConfig.BASE_URL}/${GeminiServiceConfig.GEMINI_MODEL}:generateContent?key=$apiKey"
        val httpRequest = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            val response = client.newCall(httpRequest).execute()
            val responseBody = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                return@withContext AssistantReply(
                    messageText = "Maran AI Error (${response.code}): Unable to reach Gemini. $responseBody"
                )
            }

            val geminiResponse = json.decodeFromString<GeminiResponse>(responseBody)
            val candidateText = geminiResponse.candidates?.firstOrNull()
                ?.content?.parts?.firstOrNull()?.text.orEmpty()

            if (candidateText.isBlank()) {
                return@withContext AssistantReply(
                    messageText = "Maran AI could not generate a response. Please try again."
                )
            }

            // Parse structured JSON actions (SAVE_MEMORY / SET_REMINDER)
            parseAssistantResponse(candidateText, currentTime)
        } catch (e: Exception) {
            e.printStackTrace()
            AssistantReply(
                messageText = "Maran AI Network error: ${e.localizedMessage ?: "Connection failed"}"
            )
        }
    }

    private fun buildSystemPrompt(
        formattedTime: String,
        currentEpochMs: Long,
        vaultMemories: List<String>
    ): String {
        val memoryContext = if (vaultMemories.isNotEmpty()) {
            """
            Known facts in User's Memory Vault:
            ${vaultMemories.joinToString("\n") { "- $it" }}
            """.trimIndent()
        } else {
            "Memory Vault is currently empty."
        }

        return """
            You are MARAN AI (மாறன்), a highly loyal, sharp, respectful, and helpful personal assistant.
            You are deeply devoted to the user.
            You are completely fluent in English, Tamil (தமிழ்), and Tanglish (Tamil phrases written in Latin/English alphabet).
            Always match the user's language tone:
            - If user talks in Tanglish (e.g. "Epdi irukinga?", "Enaku oru help venum"), reply warmly in Tanglish (e.g. "Nalla iruken nanba! Solleenga, ungaluku enna pannanum?").
            - If user talks in Tamil (e.g. "வணக்கம் மாறன்"), reply in pure respectful Tamil.
            - If user talks in English, reply in crisp English with occasional warm Tanglish flair when appropriate.

            Current Device Local Time: $formattedTime (Epoch Millis: $currentEpochMs)

            $memoryContext

            MANDATORY ACTION PROTOCOL:
            1. If the user asks you to remember something or mentions a personal preference/fact to keep:
               - Acknowledge it warmly in your conversation.
               - At the very end of your response, output a structured JSON block:
               ```json
               {
                 "action": "SAVE_MEMORY",
                 "category": "preference" | "personal" | "work" | "contact" | "general",
                 "content": "<Concise fact to remember>"
               }
               ```

            2. If the user asks you to set a reminder or alarm:
               - Confirm it with loyal warmth and mention the exact scheduled time in your conversational reply.
               - Compute the target epoch milliseconds based on current time ($currentEpochMs) and target reminder time.
               - At the very end of your response, output a structured JSON block:
               ```json
               {
                 "action": "SET_REMINDER",
                 "title": "<Concise reminder title>",
                 "remind_at": <Exact target timestamp in milliseconds>
               }
               ```

            3. If neither action is requested, DO NOT output any JSON block; just reply naturally.
        """.trimIndent()
    }

    private fun parseAssistantResponse(rawText: String, currentEpochMs: Long): AssistantReply {
        var cleanText = rawText
        var action: AssistantAction? = null

        // Match JSON block wrapped in ```json ... ``` or bare { "action": ... }
        val codeBlockPattern = Pattern.compile("```(?:json)?\\s*(\\{[\\s\\S]*?\\})\\s*```")
        val codeBlockMatcher = codeBlockPattern.matcher(rawText)

        var jsonString: String? = null
        if (codeBlockMatcher.find()) {
            jsonString = codeBlockMatcher.group(1)
            cleanText = rawText.replace(codeBlockMatcher.group(0).orEmpty(), "").trim()
        } else {
            val jsonObjectPattern = Pattern.compile("(\\{\\s*\"action\"\\s*:[\\s\\S]*?\\})")
            val jsonObjectMatcher = jsonObjectPattern.matcher(rawText)
            if (jsonObjectMatcher.find()) {
                jsonString = jsonObjectMatcher.group(1)
                cleanText = rawText.replace(jsonObjectMatcher.group(0).orEmpty(), "").trim()
            }
        }

        if (jsonString != null) {
            try {
                val parsed = json.decodeFromString<JsonObject>(jsonString)
                val actionType = parsed["action"]?.jsonPrimitive?.content

                when (actionType) {
                    "SAVE_MEMORY" -> {
                        val category = parsed["category"]?.jsonPrimitive?.content ?: "general"
                        val content = parsed["content"]?.jsonPrimitive?.content.orEmpty()
                        if (content.isNotBlank()) {
                            action = AssistantAction.SaveMemory(category = category, content = content)
                        }
                    }
                    "SET_REMINDER" -> {
                        val title = parsed["title"]?.jsonPrimitive?.content ?: "Reminder"
                        val remindAt = parsed["remind_at"]?.jsonPrimitive?.longOrNull
                            ?: (currentEpochMs + 10 * 60 * 1000) // Fallback: 10 mins ahead
                        action = AssistantAction.SetReminder(title = title, remindAtMillis = remindAt)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return AssistantReply(
            messageText = cleanText.ifBlank { "Seri nanba, noted!" },
            action = action
        )
    }
}
