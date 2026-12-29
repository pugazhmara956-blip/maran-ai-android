package com.maran.ai.avatar.model

/**
 * Core behavioral and emotional states for MARAN AI's Avatar Companion.
 */
enum class AvatarState(val displayName: String, val description: String) {
    /**
     * Default state: Gentle breathing, natural blinking every 3-5 seconds, micro-movements.
     */
    IDLE("Idle", "Resting attentively, ready for user commands."),

    /**
     * Speech recognition active: Head tilts forward, ear perks, acoustic listening pulse.
     */
    LISTENING("Listening", "Actively listening to user voice input."),

    /**
     * Gemini LLM processing: Head tilted up/sideways, eyes looking up, thinking aura/sparkles.
     */
    THINKING("Thinking", "Analyzing input and generating intelligent response."),

    /**
     * Text-To-Speech playback: Mouth movements synced with phonemes/amplitude, head cadence.
     */
    SPEAKING("Speaking", "Speaking out loud with real-time lip synchronization."),

    /**
     * Reward / celebration state: Crescent eyes, joyful bounce, celebration stars on completed work.
     */
    HAPPY("Happy", "Delighted expression when tasks or actions are successfully completed."),

    /**
     * Warning / urgent state: Wide eyes, exclamation badge, pulse aura on urgent calls or reminders.
     */
    ALERT("Alert", "Urgent reminder or high-priority missed call needs attention."),

    /**
     * Security lock screen state: Padlock badge, guarded stance until biometrics or PIN pass.
     */
    LOCKED("Locked", "App is secured behind biometric or PIN authentication."),

    /**
     * Idle / night state: Closed eyes, deep slow breathing cycle, floating 'Zzz' particles.
     */
    SLEEPING("Sleeping", "Low-power restful standby mode.")
}
