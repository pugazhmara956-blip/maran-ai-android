package com.maran.ai.ui.screens.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maran.ai.MaranApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MaranApplication
    private val securityManager = app.securityManager

    private val _geminiApiKey = MutableStateFlow(securityManager.getGeminiApiKey())
    val geminiApiKey: StateFlow<String> = _geminiApiKey.asStateFlow()

    private val _guardianBackendUrl = MutableStateFlow(
        securityManager.getGuardianBackendUrl().ifBlank { "https://maran-ai-guardian.onrender.com" }
    )
    val guardianBackendUrl: StateFlow<String> = _guardianBackendUrl.asStateFlow()

    private val _guardianApiToken = MutableStateFlow(securityManager.getGuardianApiToken())
    val guardianApiToken: StateFlow<String> = _guardianApiToken.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _connectionResult = MutableStateFlow<String?>(null)
    val connectionResult: StateFlow<String?> = _connectionResult.asStateFlow()

    private val _saveStatusMessage = MutableStateFlow<String?>(null)
    val saveStatusMessage: StateFlow<String?> = _saveStatusMessage.asStateFlow()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun updateGeminiApiKey(key: String) {
        _geminiApiKey.value = key
    }

    fun updateGuardianBackendUrl(url: String) {
        _guardianBackendUrl.value = url
    }

    fun updateGuardianApiToken(token: String) {
        _guardianApiToken.value = token
    }

    fun saveAllSettings() {
        val keySaved = securityManager.setGeminiApiKey(_geminiApiKey.value)
        val urlSaved = securityManager.setGuardianBackendUrl(_guardianBackendUrl.value)
        val tokenSaved = securityManager.setGuardianApiToken(_guardianApiToken.value)

        _saveStatusMessage.value = if (keySaved && urlSaved && tokenSaved) {
            "Settings safely saved and encrypted on device."
        } else {
            "Settings saved with local fallbacks."
        }
    }

    fun testBackendConnection() {
        val targetUrl = _guardianBackendUrl.value.trim().removeSuffix("/")
        if (targetUrl.isBlank()) {
            _connectionResult.value = "Error: Guardian URL cannot be blank."
            return
        }

        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionResult.value = null

            val result = withContext(Dispatchers.IO) {
                try {
                    val requestBuilder = Request.Builder()
                        .url("$targetUrl/health")
                        .get()

                    val token = _guardianApiToken.value.trim()
                    if (token.isNotBlank()) {
                        requestBuilder.addHeader("Authorization", "Bearer $token")
                    }

                    val response = okHttpClient.newCall(requestBuilder.build()).execute()
                    if (response.isSuccessful) {
                        "Success: Guardian backend is online (HTTP ${response.code})"
                    } else {
                        "Connected with warning: Server returned HTTP ${response.code}"
                    }
                } catch (t: Throwable) {
                    "Failed to connect: ${t.localizedMessage ?: t.javaClass.simpleName}"
                }
            }

            _connectionResult.value = result
            _isTestingConnection.value = false
        }
    }

    fun clearStatusMessages() {
        _saveStatusMessage.value = null
        _connectionResult.value = null
    }
}
