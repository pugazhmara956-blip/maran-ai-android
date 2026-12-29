package com.maran.ai.avatar.model

/**
 * Mouth viseme shapes for real-time lip movement synchronization during Text-To-Speech.
 */
enum class MouthShape(val openness: Float, val widthScale: Float) {
    /** Lips together (resting, consonants 'm', 'p', 'b') */
    CLOSED(openness = 0.05f, widthScale = 1.0f),

    /** Slight opening (consonants 't', 'd', 's', 'z', neutral vowels) */
    SLIGHTLY_OPEN(openness = 0.35f, widthScale = 1.05f),

    /** Medium open mouth (vowels 'e', 'eh', 'ah') */
    OPEN(openness = 0.65f, widthScale = 1.15f),

    /** Wide open mouth (vowel 'aa', excitement, broad vocalization) */
    WIDE(openness = 0.95f, widthScale = 1.25f),

    /** Rounded lips (vowels 'o', 'oo', 'u', 'w') */
    ROUND(openness = 0.70f, widthScale = 0.75f)
}
