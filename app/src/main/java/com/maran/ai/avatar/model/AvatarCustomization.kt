package com.maran.ai.avatar.model

import androidx.compose.ui.graphics.Color

/**
 * Available companion characters.
 */
enum class CompanionCharacter(
    val title: String,
    val description: String,
    val primaryColor: Color,
    val secondaryColor: Color
) {
    PANDA(
        title = "Maran Panda",
        description = "Cute, intelligent panda companion inspired by Muse.",
        primaryColor = Color(0xFF1E293B),
        secondaryColor = Color(0xFFF8FAFC)
    ),
    VENGAI(
        title = "Vengai (Tiger)",
        description = "Brave Tamil royal tiger with golden fur and proud warrior spirit.",
        primaryColor = Color(0xFFF59E0B),
        secondaryColor = Color(0xFF78350F)
    ),
    ROBO(
        title = "Robo-Maran",
        description = "Sleek futuristic cybernetic droid with neon blue optical visor.",
        primaryColor = Color(0xFF0284C7),
        secondaryColor = Color(0xFF38BDF8)
    ),
    MARAN_CLASSIC(
        title = "Maran Classic",
        description = "Smart, approachable executive personal assistant.",
        primaryColor = Color(0xFF8B5CF6),
        secondaryColor = Color(0xFFF3E8FF)
    )
}

/**
 * Available outfits for the companion.
 */
enum class AvatarOutfit(val title: String, val baseColor: Color, val accentColor: Color) {
    HOODIE("Tech Hoodie", Color(0xFF334155), Color(0xFF38BDF8)),
    CASUAL("Casual Graphic Tee", Color(0xFF2563EB), Color(0xFFF8FAFC)),
    BLAZER("Executive Blazer", Color(0xFF0F172A), Color(0xFFE2E8F0)),
    KURTA_VESHTI("Traditional Kurta & Zari", Color(0xFFF8FAFC), Color(0xFFEAB308))
}

/**
 * Eyewear and sunglasses customizations.
 */
enum class AvatarEyewear(val title: String) {
    NONE("No Eyewear"),
    AVIATOR_SUNGLASSES("Aviator Sunglasses"),
    CYBER_VISOR("Neon Cyber Visor"),
    GEEK_SPECS("Round Geek Specs")
}

/**
 * Avatar background atmosphere.
 */
enum class AvatarBackground(val title: String, val startColor: Color, val endColor: Color) {
    CYBERPUNK("Neon Cyberpunk", Color(0xFF0F172A), Color(0xFF1E1B4B)),
    ZEN_GARDEN("Zen Garden", Color(0xFF064E3B), Color(0xFF022C22)),
    DEEP_SPACE("Deep Space Orbit", Color(0xFF090D16), Color(0xFF172554)),
    STUDIO_DARK("Minimalist Studio Dark", Color(0xFF18181B), Color(0xFF09090B))
}

/**
 * Battery and performance settings tailored for Vivo Y100 and low-battery scenarios.
 */
enum class AnimationBatteryMode(val title: String, val fps: Int, val description: String) {
    FULL_60FPS("Full Animation (60 FPS)", 60, "Ultra-smooth motion with dynamic particles and continuous breathing."),
    BATTERY_SAVER_15FPS("Battery Saver (15 FPS)", 15, "Reduces animation rate to conserve power during long chats."),
    STATIC_OFF("Turn Off Animations (Static)", 0, "Disables all continuous rendering loops for maximum battery life.")
}

/**
 * Text-to-speech voice customization parameters.
 */
data class AvatarVoiceSettings(
    val pitch: Float = 1.0f,
    val speechRate: Float = 1.0f,
    val languageCode: String = "ta-IN" // "ta-IN" (Tamil) or "en-IN" (Indian English)
)

/**
 * Immutable configuration snapshot for the Avatar Companion.
 */
data class AvatarConfig(
    val character: CompanionCharacter = CompanionCharacter.PANDA,
    val outfit: AvatarOutfit = AvatarOutfit.HOODIE,
    val eyewear: AvatarEyewear = AvatarEyewear.NONE,
    val background: AvatarBackground = AvatarBackground.STUDIO_DARK,
    val batteryMode: AnimationBatteryMode = AnimationBatteryMode.FULL_60FPS,
    val voiceSettings: AvatarVoiceSettings = AvatarVoiceSettings(),
    val speechBubbleEnabled: Boolean = true
)
