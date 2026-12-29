package com.maran.ai.avatar.data

import android.content.Context
import android.content.SharedPreferences
import com.maran.ai.avatar.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AvatarPreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<AvatarConfig> = _config.asStateFlow()

    private fun loadConfig(): AvatarConfig {
        val charName = prefs.getString(KEY_CHARACTER, CompanionCharacter.PANDA.name)
        val character = runCatching { CompanionCharacter.valueOf(charName ?: CompanionCharacter.PANDA.name) }
            .getOrDefault(CompanionCharacter.PANDA)

        val outfitName = prefs.getString(KEY_OUTFIT, AvatarOutfit.HOODIE.name)
        val outfit = runCatching { AvatarOutfit.valueOf(outfitName ?: AvatarOutfit.HOODIE.name) }
            .getOrDefault(AvatarOutfit.HOODIE)

        val eyewearName = prefs.getString(KEY_EYEWEAR, AvatarEyewear.NONE.name)
        val eyewear = runCatching { AvatarEyewear.valueOf(eyewearName ?: AvatarEyewear.NONE.name) }
            .getOrDefault(AvatarEyewear.NONE)

        val bgName = prefs.getString(KEY_BACKGROUND, AvatarBackground.STUDIO_DARK.name)
        val background = runCatching { AvatarBackground.valueOf(bgName ?: AvatarBackground.STUDIO_DARK.name) }
            .getOrDefault(AvatarBackground.STUDIO_DARK)

        val modeName = prefs.getString(KEY_BATTERY_MODE, AnimationBatteryMode.FULL_60FPS.name)
        val batteryMode = runCatching { AnimationBatteryMode.valueOf(modeName ?: AnimationBatteryMode.FULL_60FPS.name) }
            .getOrDefault(AnimationBatteryMode.FULL_60FPS)

        val pitch = prefs.getFloat(KEY_VOICE_PITCH, 1.0f)
        val rate = prefs.getFloat(KEY_VOICE_RATE, 1.0f)
        val lang = prefs.getString(KEY_VOICE_LANG, "ta-IN") ?: "ta-IN"
        val bubbleEnabled = prefs.getBoolean(KEY_SPEECH_BUBBLE, true)

        return AvatarConfig(
            character = character,
            outfit = outfit,
            eyewear = eyewear,
            background = background,
            batteryMode = batteryMode,
            voiceSettings = AvatarVoiceSettings(pitch, rate, lang),
            speechBubbleEnabled = bubbleEnabled
        )
    }

    fun updateCharacter(character: CompanionCharacter) {
        prefs.edit().putString(KEY_CHARACTER, character.name).apply()
        _config.value = _config.value.copy(character = character)
    }

    fun updateOutfit(outfit: AvatarOutfit) {
        prefs.edit().putString(KEY_OUTFIT, outfit.name).apply()
        _config.value = _config.value.copy(outfit = outfit)
    }

    fun updateEyewear(eyewear: AvatarEyewear) {
        prefs.edit().putString(KEY_EYEWEAR, eyewear.name).apply()
        _config.value = _config.value.copy(eyewear = eyewear)
    }

    fun updateBackground(background: AvatarBackground) {
        prefs.edit().putString(KEY_BACKGROUND, background.name).apply()
        _config.value = _config.value.copy(background = background)
    }

    fun updateBatteryMode(mode: AnimationBatteryMode) {
        prefs.edit().putString(KEY_BATTERY_MODE, mode.name).apply()
        _config.value = _config.value.copy(batteryMode = mode)
    }

    fun updateVoiceSettings(settings: AvatarVoiceSettings) {
        prefs.edit()
            .putFloat(KEY_VOICE_PITCH, settings.pitch)
            .putFloat(KEY_VOICE_RATE, settings.speechRate)
            .putString(KEY_VOICE_LANG, settings.languageCode)
            .apply()
        _config.value = _config.value.copy(voiceSettings = settings)
    }

    fun updateSpeechBubble(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SPEECH_BUBBLE, enabled).apply()
        _config.value = _config.value.copy(speechBubbleEnabled = enabled)
    }

    companion object {
        private const val PREFS_NAME = "maran_avatar_preferences"
        private const val KEY_CHARACTER = "character"
        private const val KEY_OUTFIT = "outfit"
        private const val KEY_EYEWEAR = "eyewear"
        private const val KEY_BACKGROUND = "background"
        private const val KEY_BATTERY_MODE = "battery_mode"
        private const val KEY_VOICE_PITCH = "voice_pitch"
        private const val KEY_VOICE_RATE = "voice_rate"
        private const val KEY_VOICE_LANG = "voice_lang"
        private const val KEY_SPEECH_BUBBLE = "speech_bubble"
    }
}
