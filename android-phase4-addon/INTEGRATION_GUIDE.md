# MARAN AI Phase 4 ("Avatar Companion") Integration Guide

This guide details the integration and customization of the **Animated Avatar Companion** (`android-phase4-addon/`) in the MARAN AI Android app.

---

## 🎨 1. Architecture Overview

The Avatar Companion is an interactive, animated 2D AI mascot (inspired by Muse/Panda) that lives on the Home, Chat, and Lock screens of MARAN AI.

- **Zero-Asset 2D Vector Canvas Engine (`AvatarRenderer.kt`)**: Procedural Compose Canvas vector rendering that requires no external `.lottie` or `.riv` file downloads, ensures zero network latency, 60–90 FPS fluid rendering on modern AMOLED displays (like Maran's Vivo Y100), and eliminates asset bloat.
- **Battery Optimization Modes**:
  1. `FULL_60FPS`: Smooth motion with breathing cycles, blinking, and dynamic auras.
  2. `BATTERY_SAVER_15FPS`: Throttled rendering rate to conserve power during long voice sessions.
  3. `STATIC_OFF`: Disables all continuous rendering loops completely for maximum battery conservation.
- **Real-Time Lip Sync (`AvatarSpeechManager.kt`)**: Driven by Android `TextToSpeech` and an `UtteranceProgressListener`. Automatically modulates mouth viseme openness (`CLOSED`, `SLIGHTLY_OPEN`, `OPEN`, `WIDE`, `ROUND`) in rhythm with spoken Tamil (`ta-IN`) and English (`en-IN`).

---

## 🎭 2. Avatar States & Event Reactivity

| State | Expression / Visual Hallmark | Trigger Condition |
|---|---|---|
| `IDLE` | Gentle breathing, periodic eye blinking every 3–5s, neutral resting smile | Default standby state when waiting for user |
| `LISTENING` | Head tilted forward (+4°), alert pupils, acoustic pulse aura | When SpeechRecognizer is listening (`voiceState is Listening`) |
| `THINKING` | Head tilted sideways (-7°), eyes looking up, orbiting thought sparkles | When Gemini LLM or Agent Planner is computing (`isLoading == true`) |
| `SPEAKING` | Dynamic lip visemes opening/closing with speech cadence, head bobbing | When Text-To-Speech reads aloud an answer or reminder |
| `HAPPY` | Crescent smiling eyes (^_^), wide grin, celebration stars, joyful bounce | When an action is approved, reminder completed, or avatar tapped |
| `ALERT` | Wide eyes, red alert pulse aura, floating exclamation mark badge | When a high-urgency missed call or reminder alarm triggers |
| `LOCKED` | Padlock badge, guarded expression, masked gaze | When app is secured behind Biometric or 4-digit PIN lock screen |
| `SLEEPING` | Closed eye lashes, slow deep breathing, floating "Zzz" particles | When standby sleep mode is active or during night hours |

---

## 📁 3. File Layout

| Addon File | Purpose |
|---|---|
| `model/AvatarState.kt` | Enum defining the 8 companion behavior states |
| `model/AvatarCustomization.kt` | Enums for Characters, Outfits, Eyewear, Backgrounds, and Battery Modes |
| `model/MouthShape.kt` | Phoneme viseme definitions for real-time mouth openness |
| `data/AvatarPreferencesRepository.kt` | SharedPreferences storage for avatar custom styles and settings |
| `manager/AvatarStateManager.kt` | Reactive singleton managing state transitions, timers, and speech bubbles |
| `tts/AvatarSpeechManager.kt` | Android Text-To-Speech manager with speech viseme modulation |
| `ui/AvatarRenderer.kt` | High-performance 2D vector Compose canvas rendering engine |
| `ui/AvatarCompanionView.kt` | Interactive composable with speech bubble, state badge, and tap physics |
| `ui/AvatarCustomizationScreen.kt` | Full-featured customization screen with live preview and voice sliders |

---

## 🛠️ 4. Integration Steps

### Step A: Initialize in `MaranApplication.kt`
```kotlin
class MaranApplication : Application() {
    lateinit var avatarPreferencesRepository: AvatarPreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        avatarPreferencesRepository = AvatarPreferencesRepository(this)
    }
}
```

### Step B: Lock Screen Integration (`LockScreen.kt`)
Display the companion in `LOCKED` mode:
```kotlin
val config by MaranApplication.instance.avatarPreferencesRepository.config.collectAsState()
val stateManager = remember { AvatarStateManager.getInstance() }

LaunchedEffect(Unit) {
    stateManager.setLocked(true)
}

AvatarCompanionView(
    config = config,
    stateManager = stateManager,
    size = 110.dp,
    showSpeechBubble = true,
    showStateBadge = true
)
```
Upon successful biometric or PIN unlock:
```kotlin
stateManager.setLocked(false) // Wakes up and celebrates "Welcome back, Maran!"
```

### Step C: Chat Screen Integration (`ChatScreen.kt`)
1. Sync listening and thinking states:
```kotlin
LaunchedEffect(voiceState) {
    when (voiceState) {
        is VoiceState.Listening -> avatarStateManager.setListening()
        is VoiceState.Processing -> avatarStateManager.setThinking()
        else -> if (!isLoading) avatarStateManager.setIdle()
    }
}

LaunchedEffect(isLoading) {
    if (isLoading) avatarStateManager.setThinking()
    else if (voiceState !is VoiceState.Listening) avatarStateManager.setIdle()
}
```
2. Display the live companion header bar and hero empty state.
3. Add the speaker icon to `MessageBubble` to read messages aloud with lip-sync:
```kotlin
MessageBubble(
    message = msg,
    onSpeakMessage = { speechManager.speak(it) }
)
```

### Step D: Customization Screen Navigation (`MainActivity.kt`)
Add `Screen.Avatar` to bottom navigation and `NavHost`:
```kotlin
composable(Screen.Avatar.route) {
    val app = LocalContext.current.applicationContext as MaranApplication
    AvatarCustomizationScreen(preferencesRepository = app.avatarPreferencesRepository)
}
```

---

## 🧪 5. Acceptance Test Checklist

1. **Listening State**: Tap the microphone on Chat screen. Verify avatar tilts forward, pupils widen, and acoustic pulse aura pulses.
2. **Thinking State**: Send a prompt to Gemini. Verify avatar tilts head upward and floating thought sparkles appear while `isLoading` is true.
3. **Speaking & Lip Movement**: Tap the speaker icon on any assistant message. Verify companion opens and closes mouth dynamically to the spoken words in Tamil or English.
4. **Locked / Sleeping State**: Lock the app or launch it fresh. Verify avatar displays padlock badge and guarded/sleepy expression until PIN/Biometrics verify.
5. **Animation Can Be Turned Off**: Go to the **Avatar** tab -> select **Turn Off Animations (Static)**. Verify all continuous animations pause, preserving battery on Vivo Y100.
