# MARAN AI (மாறன்) — Monorepo (Phases 1, 2 & 3)

[![Build Android APK](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-purple.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg)](https://developer.android.com/jetpack/compose)
[![Security](https://img.shields.io/badge/Database-SQLCipher%20AES--256-green.svg)](https://www.zetetic.net/sqlcipher/)
[![Backend](https://img.shields.io/badge/Guardian%20%26%20Integrator-Node.js%2020%20%2B%20TypeScript-blue.svg)](maran-ai-guardian/)
[![Telephony](https://img.shields.io/badge/Telephony-Exotel%20Cloud-orange.svg)](https://exotel.com)
[![Google Workspace](https://img.shields.io/badge/Google%20Workspace-Gmail%20%7C%20Calendar%20%7C%20Tasks-red.svg)](https://developers.google.com/workspace)
[![Database](https://img.shields.io/badge/Cloud%20DB-Supabase%20Postgres-emerald.svg)](https://supabase.com)

**MARAN AI** is an end-to-end autonomous executive AI assistant and communication intelligence platform:

- **Phase 1 (Android Client)**: Native Kotlin + Jetpack Compose app with hardware-backed SQLCipher encryption, BiometricPrompt + PIN security lock screen, trilingual Tamil/Tanglish/English voice chat, and Gemini 3.5 Flash Lite cognitive engine.
- **Phase 2 (The Guardian)**: Autonomous missed-call voice agent backend with Exotel cloud telephony, Gemini audio intelligence, Supabase real-time storage, Meta WhatsApp Cloud API alert dispatch, and a native Android Call Summary Log screen.
- **Phase 3 (The Integrator)**: Google Workspace integration (Gmail, Google Calendar, Google Tasks) + personal Notes + Human-in-the-Loop Approval UI ensuring **no external write executes until Maran taps "Approve"**.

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
├── maran-ai-guardian/                   # Backend (Phases 2 & 3: Guardian Voice Agent & Workspace Integrator)
│   ├── src/
│   │   ├── server.ts                   # Express server with Exotel webhooks, Google OAuth & Actions routes
│   │   ├── routes/
│   │   │   ├── telephony.ts            # Exotel XML greeting & async speech processing webhook
│   │   │   ├── calls.ts                # Protected GET /api/calls endpoint (Bearer Auth)
│   │   │   ├── auth.ts                 # Google OAuth consent redirect, callback & status check
│   │   │   └── actions.ts              # Agent plan (/api/agent/plan), actions queue & Notes CRUD
│   │   ├── services/
│   │   │   ├── geminiService.ts        # Bilingual voicemail audio transcription & structured extraction
│   │   │   ├── plannerService.ts       # Gemini 3.5 Flash Lite action planner (stages PENDING actions)
│   │   │   ├── googleAuthService.ts    # Google OAuth2 client & AES-256-GCM token storage
│   │   │   ├── googleActionsService.ts # Gmail v1, Calendar v3, Tasks v1 & upcoming context
│   │   │   ├── supabaseService.ts      # Supabase call_logs, google_tokens, pending_actions, notes
│   │   │   └── whatsappService.ts      # Meta WhatsApp Cloud API structured alerts
│   │   ├── utils/crypto.ts             # AES-256-GCM cryptographic encryption for tokens
│   │   ├── middlewares/authMiddleware.ts # Shared Bearer token authorization
│   │   └── types/index.ts              # TypeScript interfaces & Zod schemas
│   ├── supabase/
│   │   ├── schema.sql                  # Phase 2 call_logs migration
│   │   └── phase3_schema.sql           # Phase 3 google_tokens, pending_actions, notes migration
│   ├── render.yaml                     # Render.com blueprint deployment configuration
│   ├── package.json                    # Dependencies & build scripts (tsc -> dist/)
│   └── README.md                       # Phase 2 backend setup, curl test suite & dialer codes
│
├── android-phase2-addon/                # Phase 2: Android Call Summary Log Screen
│   ├── CallLogItem.kt                  # Kotlinx serialization data model
│   ├── CallLogsRepository.kt           # OkHttp repository connecting to Guardian backend
│   ├── CallLogsViewModel.kt            # StateFlow ViewModel with urgency filters (High/Medium/Low)
│   ├── CallSummaryScreen.kt            # Compose UI with color-coded badges, Call Back & WhatsApp intents
│   └── INTEGRATION_GUIDE.md            # Step-by-step instructions to plug into Phase 1 MainActivity
│
├── android-phase3-addon/                # Phase 3: Android Approvals Queue & Action Cards
│   ├── PendingAction.kt                # Action models & JSON payload decoders (Email, Event, Task, Note)
│   ├── ActionsRepository.kt            # OkHttp client for approval queue, auth check, agent plan
│   ├── ApprovalsViewModel.kt           # StateFlow ViewModel for approvals, filtering, execution
│   ├── ApprovalsScreen.kt              # Compose UI: Google status, action cards, safety confirmation dialog
│   └── INTEGRATION_GUIDE.md            # Wiring instructions into Phase 1 MainActivity & Chat
│
├── PHASE3_README.md                    # Google OAuth console guide, token encryption & curl test suite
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

## ⚡ Phase 3: The Integrator & Approvals Overview

Phase 3 introduces Google Workspace integration (Gmail, Google Calendar, Google Tasks) and personal Notes with a **Zero Direct Writes** guarantee:
1. **Context-Aware Trilingual Planning**: Understands requests in English, Tamil, or Tanglish (*"Suresh ku mail anupu"*, *"Nalaikku 10 AM meeting schedule pannu"*).
2. **Strict Approval Queue**: Every action is saved into Supabase `public.pending_actions` with status `PENDING`. **The planner never directly executes write APIs**.
3. **Android Approval Hub**: Visual cards with action badges (`SEND_EMAIL`, `DRAFT_EMAIL`, `CREATE_EVENT`, `CREATE_TASK`, `SAVE_NOTE`), payload inspectors, and an email confirmation dialog.
4. **Token Security**: Google refresh tokens are encrypted at rest with **AES-256-GCM**.

See [**`PHASE3_README.md`**](PHASE3_README.md) for Google Cloud Console setup, encryption key generation, and full `curl` test commands.

---

## 📞 Indian Telecom Forwarding Codes

Dial these MMI codes from your SIM (Airtel / Jio / Vi / BSNL) to forward missed calls to your Exotel Guardian number:

- **Unanswered (25s)**: `*61*+91<EXOTEL_NUMBER>#`
- **When Busy / Declined**: `*67*+91<EXOTEL_NUMBER>#`
- **When Unreachable / Switched Off**: `*62*+91<EXOTEL_NUMBER>#`
- **Activate All 3 (Conditional)**: `*004*+91<EXOTEL_NUMBER>#`
- **Cancel All Forwarding**: `##002#`

---

## 🚀 Quick Links & Guides

- **Phase 3 Setup & Curl Tests**: See [`PHASE3_README.md`](PHASE3_README.md).
- **Phase 3 Android Integration**: See [`android-phase3-addon/INTEGRATION_GUIDE.md`](android-phase3-addon/INTEGRATION_GUIDE.md).
- **Phase 2 Backend Setup**: See [`maran-ai-guardian/README.md`](maran-ai-guardian/README.md).
- **Phase 2 Android Integration**: See [`android-phase2-addon/INTEGRATION_GUIDE.md`](android-phase2-addon/INTEGRATION_GUIDE.md).
- **Cloud APK Builds**: Download latest debug APK from [GitHub Actions](https://github.com/pugazhmara956-blip/maran-ai-android/actions).
