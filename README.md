# MARAN AI (மாறன்) — Monorepo (Phase 1 & Phase 2: The Guardian)

[![Build Android APK](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-purple.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg)](https://developer.android.com/jetpack/compose)
[![Security](https://img.shields.io/badge/Database-SQLCipher%20AES--256-green.svg)](https://www.zetetic.net/sqlcipher/)
[![Backend](https://img.shields.io/badge/Guardian%20Backend-Node.js%2020%20%2B%20TypeScript-blue.svg)](maran-ai-guardian/)
[![Telephony](https://img.shields.io/badge/Telephony-Exotel%20Cloud-orange.svg)](https://exotel.com)
[![Database](https://img.shields.io/badge/Cloud%20DB-Supabase%20Postgres-emerald.svg)](https://supabase.com)

**MARAN AI** is an end-to-end personal AI assistant and autonomous communication system.

- **Phase 1 (Android Client)**: Native Kotlin + Jetpack Compose app with hardware-backed SQLCipher encryption, BiometricPrompt + PIN security lock screen, trilingual Tamil/Tanglish/English voice chat, and Gemini 3.5 Flash Lite cognitive engine.
- **Phase 2 (The Guardian)**: Autonomous missed-call voice agent backend with Exotel cloud telephony, Gemini audio intelligence, Supabase real-time storage, Meta WhatsApp Cloud API alert dispatch, and a native Android Call Summary Log screen.

---

## 📁 Monorepo Layout

```text
├── app/                                 # Phase 1: Native Android App (Kotlin + Compose + Material 3)
│   ├── src/main/java/com/maran/ai/
│   │   ├── MaranApplication.kt         # SQLCipher library loader & app singletons
│   │   ├── security/                   # SecurityManager (Biometrics, PIN hash, DB key)
│   │   ├── data/                       # Room entities (memories, reminders), DAOs, Gemini REST client
│   │   └── ui/                         # MainActivity, LockScreen, Chat, Reminders, Memory Vault
│   └── build.gradle.kts                # BuildConfig, Room KSP, SQLCipher, Biometrics dependencies
│
├── maran-ai-guardian/                   # Phase 2: Missed-Call Voice Agent Backend (Deployable on Render/Railway)
│   ├── src/
│   │   ├── server.ts                   # Express server with Exotel form-body parser & health endpoint
│   │   ├── routes/
│   │   │   ├── telephony.ts            # Exotel XML greeting & async process-speech webhook
│   │   │   └── calls.ts                # Protected GET /api/calls endpoint (Bearer Auth)
│   │   ├── services/
│   │   │   ├── geminiService.ts        # Bilingual speech transcription & structured JSON extraction
│   │   │   ├── supabaseService.ts      # Supabase call_logs persistence
│   │   │   └── whatsappService.ts      # Meta WhatsApp Cloud API structured alerts
│   │   └── types/index.ts              # TypeScript interfaces & Zod schemas
│   ├── supabase/schema.sql             # SQL table migration & RLS policies
│   ├── render.yaml                     # Render.com blueprint deployment configuration
│   ├── package.json                    # Dependencies & build scripts (tsc -> dist/)
│   └── README.md                       # Complete backend setup, curl test suite & dialer codes
│
├── android-phase2-addon/                # Phase 2: Plug-and-Play Android Call Summary Log Screen
│   ├── CallLogItem.kt                  # Kotlinx serialization data model
│   ├── CallLogsRepository.kt           # OkHttp repository connecting to Guardian backend
│   ├── CallLogsViewModel.kt            # StateFlow ViewModel with urgency filters (High/Medium/Low)
│   ├── CallSummaryScreen.kt            # Compose UI with color-coded badges, Call Back & WhatsApp intents
│   └── INTEGRATION_GUIDE.md            # Step-by-step instructions to plug into Phase 1 MainActivity
│
├── .github/workflows/build-apk.yml     # Automated cloud APK builds on push to main
├── build.gradle.kts                    # Root Gradle Kotlin DSL
├── settings.gradle.kts                 # Subproject definitions
└── gradle/libs.versions.toml           # Version Catalog
```

---

## 🛡️ Phase 2: The Guardian Overview

When your phone is busy, unanswered, or unreachable, Indian telecom conditional call forwarding routes the caller to your **Exotel Virtual Number**. The Guardian:
1. Answers and plays a polite **Tamil / Tanglish greeting**: *"வணக்கம். மாறன் இப்போது அழைப்பை ஏற்க இயலவில்லை..."*
2. Records the caller's message for up to 30 seconds.
3. Automatically downloads the audio via Exotel API.
4. Uses **Gemini 3.5 Flash Lite** to transcribe Tamil, Tanglish, and English faithfully.
5. Extracts:
   - **`caller_name`**: Automatically identifies who is calling.
   - **`transcript`**: Full verbatim speech text.
   - **`matter`**: Crisp 1-2 sentence executive summary of the call.
   - **`urgency`**: Categorized as `High` 🔴, `Medium` 🟡, or `Low` 🟢.
6. Persists the structured record into **Supabase (`public.call_logs`)**.
7. Sends an instant alert to your **WhatsApp** via Meta WhatsApp Cloud API.
8. Displays the missed call in your **Android Call Summary Log** screen with one-tap **Call Back** and **WhatsApp** buttons.

---

## 📞 Indian Telecom Forwarding Codes

Dial these MMI codes from your SIM (Airtel / Jio / Vi / BSNL) to forward missed calls to your Exotel Guardian number:

- **Unanswered (25s)**: `*61*+91<EXOTEL_NUMBER>#`
- **When Busy / Declined**: `*67*+91<EXOTEL_NUMBER>#`
- **When Unreachable / Switched Off**: `*62*+91<EXOTEL_NUMBER>#`
- **Activate All 3 (Conditional)**: `*004*+91<EXOTEL_NUMBER>#`
- **Cancel All Forwarding**: `##002#`

---

## 🚀 Quick Start & Deployment

- **Backend Setup & Testing**: See [`maran-ai-guardian/README.md`](maran-ai-guardian/README.md).
- **Android App Integration**: See [`android-phase2-addon/INTEGRATION_GUIDE.md`](android-phase2-addon/INTEGRATION_GUIDE.md).
- **Cloud APK Builds**: Download the latest debug APK from [GitHub Actions](https://github.com/pugazhmara956-blip/maran-ai-android/actions).
