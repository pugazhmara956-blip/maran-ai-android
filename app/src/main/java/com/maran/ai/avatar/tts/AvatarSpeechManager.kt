package com.maran.ai.avatar.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.maran.ai.avatar.manager.AvatarStateManager
import com.maran.ai.avatar.model.AvatarVoiceSettings
import com.maran.ai.avatar.model.MouthShape
import kotlinx.coroutines.*
import java.util.*

class AvatarSpeechManager(
    private val context: Context,
    private val stateManager: AvatarStateManager = AvatarStateManager.getInstance()
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var lipSyncJob: Job? = null

    private var isInitializing = false
    private var currentVoiceSettings = AvatarVoiceSettings()

    private fun ensureTtsInitialized() {
        if (tts != null || isInitializing) return
        isInitializing = true
        tts = runCatching {
            TextToSpeech(context.applicationContext, this)
        }.onFailure {
            isInitializing = false
            android.util.Log.e("AvatarSpeechManager", "TextToSpeech init failed: ${it.message}", it)
        }.getOrNull()
    }

    override fun onInit(status: Int) {
        isInitializing = false
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            applyVoiceSettings(currentVoiceSettings)
            setupUtteranceListener()
        }
    }

    fun applyVoiceSettings(settings: AvatarVoiceSettings) {
        currentVoiceSettings = settings
        if (!isInitialized || tts == null) return

        tts?.setPitch(settings.pitch)
        tts?.setSpeechRate(settings.speechRate)

        val locale = when (settings.languageCode) {
            "ta-IN", "ta" -> Locale("ta", "IN")
            "en-IN" -> Locale("en", "IN")
            else -> Locale("ta", "IN")
        }

        val result = tts?.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.ENGLISH)
        }
    }

    private fun setupUtteranceListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                startLipSyncCadence()
            }

            override fun onDone(utteranceId: String?) {
                stopLipSyncCadence()
                scope.launch {
                    stateManager.setIdle()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                stopLipSyncCadence()
                scope.launch {
                    stateManager.setIdle()
                }
            }
        })
    }

    /**
     * Synthesizes text aloud while driving the companion's lip sync in real time.
     */
    fun speak(text: String, onComplete: () -> Unit = {}) {
        ensureTtsInitialized()
        if (!isInitialized || tts == null || text.isBlank()) {
            return
        }

        try {
            // Notify state manager that speech is beginning
            stateManager.setSpeaking(text)

            val params = Bundle().apply {
                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "avatar_utterance_${System.currentTimeMillis()}")
            }

            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, params.getString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID))
        } catch (t: Throwable) {
            android.util.Log.e("AvatarSpeechManager", "Error in speak: ${t.message}", t)
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Throwable) {}
        stopLipSyncCadence()
        stateManager.setIdle()
    }

    /**
     * Rhythmic viseme modulation simulating human/companion speech mouth shapes
     * with varied openness for vowels, semi-vowels, and consonant pauses.
     */
    private fun startLipSyncCadence() {
        lipSyncJob?.cancel()
        lipSyncJob = scope.launch {
            val speechVisemeSequence = listOf(
                MouthShape.SLIGHTLY_OPEN,
                MouthShape.OPEN,
                MouthShape.WIDE,
                MouthShape.ROUND,
                MouthShape.SLIGHTLY_OPEN,
                MouthShape.OPEN,
                MouthShape.CLOSED,
                MouthShape.WIDE,
                MouthShape.ROUND,
                MouthShape.OPEN,
                MouthShape.SLIGHTLY_OPEN,
                MouthShape.CLOSED
            )

            var index = 0
            while (isActive) {
                val shape = speechVisemeSequence[index % speechVisemeSequence.size]
                stateManager.setMouthShape(shape)
                index++

                // Natural syllabic cadence between 70ms and 140ms
                val duration = when (shape) {
                    MouthShape.WIDE, MouthShape.OPEN -> 110L
                    MouthShape.ROUND -> 130L
                    MouthShape.SLIGHTLY_OPEN -> 80L
                    MouthShape.CLOSED -> 60L
                }
                delay(duration)
            }
        }
    }

    private fun stopLipSyncCadence() {
        lipSyncJob?.cancel()
        lipSyncJob = null
        stateManager.setMouthShape(MouthShape.CLOSED)
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
    }
}
