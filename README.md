# MARAN AI (மாறன்) — Personal Android Assistant (Phase 1)

[![Build Android APK](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-purple.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg)](https://developer.android.com/jetpack/compose)
[![Security](https://img.shields.io/badge/Database-SQLCipher%20AES--256-green.svg)](https://www.zetetic.net/sqlcipher/)

**MARAN AI** is a native personal AI assistant for Android built with **Kotlin**, **Jetpack Compose**, and **Material 3**. It features client-side **SQLCipher database encryption**, a **Biometric & PIN security lock screen**, real-time **Tamil & Tanglish voice recognition**, and automated **GitHub Actions cloud APK compilation** (no local Android Studio required).

---

## 🌟 Key Features

### 1. 🛡️ Military-Grade Security
- **App Lock Screen**: Enforces authentication on launch and whenever the app resumes from background.
- **BiometricPrompt Integration**: Uses hardware fingerprint / face unlock with automatic launch.
- **4-Digit PIN Fallback**: PIN is salted with a cryptographically secure 16-byte random salt and hashed with SHA-256 (`MessageDigest.isEqual` comparison to prevent timing attacks).
- **Keystore-Backed Storage**: Stored in `EncryptedSharedPreferences` backed by the Android Keystore (AES-256 GCM).
- **SQLCipher Encrypted Room Database**: All tables (`memories` and `reminders`) are encrypted at rest with an AES-256 key generated and stored inside the secure enclave.

### 2. 🧠 Loyal AI Brain with Gemini REST API
- **Model**: `gemini-3.5-flash-lite` (cleanly configurable via `GeminiServiceConfig.GEMINI_MODEL`).
- **Trilingual Fluency**: Speaks English, Tamil (தமிழ்), and Tanglish (*"Vanakkam nanba! Kandippa pandren"*).
- **Context Injection**: Recent memories from your encrypted vault are grounded in the system prompt.
- **Zero Hardcoded Secrets**: Reads `GEMINI_API_KEY` securely from `local.properties` or environment variables into `BuildConfig`.

### 3. 🎙️ Tamil & Tanglish Voice Assistant
- **Tap-to-Talk Voice Input**: Uses Android `SpeechRecognizer` configured for Tamil (`ta-IN`) with English (`en-IN` / `en-US`) fallback.
- **Voice Pulse Wave Animation**: Live RMS visual audio level indicator during speech.
- **Instant Language Toggle**: One-tap switch between Tamil/Tanglish and English.

### 4. 💾 Encrypted Memory Vault & AlarmManager Reminders
- **Smart Intent Extraction**: When the user says *"Remember that I like black coffee"* or *"Remind me to call Mom at 5 PM"*, Gemini returns structured JSON actions:
  - `SAVE_MEMORY`: Persisted to Room `memories` table with category tags (`preference`, `personal`, `work`, `contact`, `general`).
  - `SET_REMINDER`: Scheduled via Android `AlarmManager.setExactAndAllowWhileIdle` with a high-priority notification channel.
- **Reboot Resilience**: `ReminderReceiver` catches `BOOT_COMPLETED` and automatically restores upcoming alarms.

---

## 📱 Navigation & UI Architecture

The app adopts a modern Material 3 bottom navigation bar with 3 primary destinations:
1. **Chat Screen**: Conversational thread, voice mic button, language switch, and actionable memory/reminder badges.
2. **Reminders Screen**: Tabs for Active and Completed reminders, toggle checkboxes, delete action, and manual quick-add dialog.
3. **Memory Vault Screen**: Searchable encrypted fact store with category filters and manual add dialog.

---

## 🏗️ Project Architecture

```
com.maran.ai/
├── MaranApplication.kt                 # SQLCipher library loader & singleton init
├── security/
│   └── SecurityManager.kt             # EncryptedSharedPreferences, PIN hash & DB key
├── data/
│   ├── model/
│   │   ├── Memory.kt                  # Room entity for 'memories' table
│   │   ├── Reminder.kt                # Room entity for 'reminders' table
│   │   └── ChatMessage.kt             # UI message model with action metadata
│   ├── db/
│   │   ├── AppDatabase.kt             # SQLCipher RoomDatabase with SupportFactory
│   │   ├── MemoryDao.kt               # Memory CRUD & search queries
│   │   └── ReminderDao.kt             # Reminder scheduling & completion queries
│   ├── gemini/
│   │   ├── GeminiModels.kt            # Gemini API DTOs & parsed actions
│   │   └── GeminiService.kt           # OkHttp REST client for gemini-3.5-flash-lite
│   ├── reminder/
│   │   ├── ReminderReceiver.kt        # AlarmManager BroadcastReceiver & notifications
│   │   └── ReminderScheduler.kt       # Exact alarm scheduling & notification channel
│   └── voice/
│       └── SpeechRecognizerHelper.kt   # SpeechRecognizer wrapper (ta-IN / en)
└── ui/
    ├── MainActivity.kt                # Lifecycle, App Lock gate, FragmentActivity
    ├── navigation/
    │   ├── BottomNavBar.kt            # Material 3 NavigationBar
    │   └── Screen.kt                  # Routes & Icons
    ├── screens/
    │   ├── chat/                      # ChatScreen & ChatViewModel
    │   ├── lock/                      # LockScreen (Biometrics + PIN Keypad)
    │   ├── reminders/                 # RemindersScreen
    │   └── vault/                     # MemoryVaultScreen
    └── theme/                         # Material 3 Color, Theme, Typography
```

---

## ⚙️ Cloud CI/CD Build (GitHub Actions)

No local Android Studio installation is required to build an APK! Every commit automatically triggers `.github/workflows/build-apk.yml`:

1. Uses `ubuntu-latest` with Eclipse Temurin JDK 17.
2. Runs `./gradlew assembleDebug --stacktrace`.
3. Uploads the generated APK as a downloadable artifact `maran-ai-debug-apk`.

### Configuring your Gemini API Key for GitHub Builds:
1. In your GitHub repository, navigate to **Settings** > **Secrets and variables** > **Actions**.
2. Click **New repository secret**.
3. Name: `GEMINI_API_KEY`
4. Value: `<Your Gemini API Key>`

---

## 🚀 Local Development Setup

If running locally:
1. Clone the repository:
   ```bash
   git clone https://github.com/pugazhmara956-blip/maran-ai-android.git
   cd maran-ai-android
   ```
2. Copy `local.properties.example` to `local.properties`:
   ```properties
   sdk.dir=/path/to/android/sdk
   GEMINI_API_KEY=your_gemini_api_key_here
   ```
3. Assemble debug APK:
   ```bash
   ./gradlew assembleDebug
   ```

---

*MARAN AI — Built with loyalty, security, and pride.*
