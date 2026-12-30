package com.kurama.app.settings

import android.content.Context
import com.kurama.app.llm.EchoProvider
import com.kurama.app.llm.LlmProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * User-chosen settings.
 *
 * Plain SharedPreferences for now. It stores only non-secret values.
 * API keys must move to Android Keystore-backed storage
 * (EncryptedSharedPreferences or similar) before a cloud provider is added.
 */
class AppSettings(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val providers: List<LlmProvider> = listOf(EchoProvider())

    private val _providerId = MutableStateFlow(
        prefs.getString(KEY_PROVIDER_ID, null)
            ?.takeIf { saved -> providers.any { it.id == saved } }
            ?: providers.first().id
    )

    /** Id of the provider the user selected. */
    val providerId: StateFlow<String> = _providerId.asStateFlow()

    /** Every provider the app knows about, for the settings list. */
    val availableProviders: List<LlmProvider>
        get() = providers

    fun selectProvider(id: String) {
        if (providers.none { it.id == id }) return
        prefs.edit().putString(KEY_PROVIDER_ID, id).apply()
        _providerId.value = id
    }

    fun currentProvider(): LlmProvider =
        providers.firstOrNull { it.id == _providerId.value } ?: providers.first()

    private companion object {
        const val PREFS_NAME = "kurama_settings"
        const val KEY_PROVIDER_ID = "provider_id"
    }
}
