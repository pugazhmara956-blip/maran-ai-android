# MARAN AI (மாறன்) — Monorepo (Phases 1, 2, 3 & 4)

[![Build Android APK](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/pugazhmara956-blip/maran-ai-android/actions/workflows/build-apk.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.0-purple.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue.svg)](https://developer.android.com/jetpack/compose)
[![Security](https://img.shields.io/badge/Database-SQLCipher%20AES--256-green.svg)](https://www.zetetic.net/sqlcipher/)
[![Avatar](https://img.shields.io/badge/Avatar%20Companion-2D%20Vector%20Canvas%20%7C%20TTS%20Lip--Sync-pink.svg)](#-phase-4-avatar-companion-overview)
[![Backend](https://img.shields.io/badge/Guardian%20%26%20Integrator-Node.js%2020%20%2B%20TypeScript-blue.svg)](maran-ai-guardian/)
[![Telephony](https://img.shields.io/badge/Telephony-Exotel%20Cloud-orange.svg)](https://exotel.com)
[![Google Workspace](https://img.shields.io/badge/Google%20Workspace-Gmail%20%7C%20Calendar%20%7C%20Tasks-red.svg)](https://developers.google.com/workspace)
[![Database](https://img.shields.io/badge/Cloud%20DB-Supabase%20Postgres-emerald.svg)](https://supabase.com)

**MARAN AI** is an end-to-end autonomous executive AI assistant, communication intelligence platform, and animated companion:

- **Phase 1 (Android Client)**: Native Kotlin + Jetpack Compose app with hardware-backed SQLCipher encryption, BiometricPrompt + PIN security lock screen, trilingual Tamil/Tanglish/English voice chat, and Gemini 3.5 Flash Lite cognitive engine.
- **Phase 2 (The Guardian)**: Autonomous missed-call voice agent backend with Exotel cloud telephony, Gemini audio intelligence, Supabase real-time storage, Meta WhatsApp Cloud API alert dispatch, and a native Android Call Summary Log screen.
- **Phase 3 (The Integrator)**: Google Workspace integration (Gmail, Google Calendar, Google Tasks) + personal Notes + Human-in-the-Loop Approval UI ensuring **no external write executes until Maran taps "Approve"**.
- **Phase 4 (Avatar Companion)**: Expressive animated 2D mascot (Panda / Tiger / Robo / Maran) with **real-time TTS lip sync**, 8 behavioral states (`IDLE`, `LISTENING`, `THINKING`, `SPEAKING`, `HAPPY`, `ALERT`, `LOCKED`, `SLEEPING`), dynamic wardrobe/eyewear customization, and battery optimization for Vivo Y100.

---

## 📁 Unified Monorepo Layout

```text
├── app/                                 # Complete Unified Android App (Phases 1, 2, 3 & 4)
│   ├── src/main/java/com/maran/ai/
│   │   ├── MaranApplication.kt         # Safe SQLCipher native loading, multi-tier fallback & exception handler
│   │   ├── security/                   # SecurityManager (Biometrics, PIN hash, DB passphrase, encrypted API keys)
│   │   ├── data/                       # Local DB, Network Repositories & Data Models
│   │   │   ├── db/                     # Encrypted Room DB (memories, reminders) with multi-tier fallback
│   │   │   ├── gemini/                 # Gemini 3.5 Flash Lite client with encrypted key support
│   │   │   ├── reminder/               # AlarmManager ReminderScheduler & notification channel
│   │   │   ├── call/                   # Phase 2 Call Logs data models & OkHttp repository
│   │   │   └── action/                 # Phase 3 Pending Actions models, JSON decoders & repository
│   │   ├── avatar/                     # Phase 4 Avatar Companion Engine
│   │   │   ├── model/                  # AvatarState (8 states), MouthShape (visemes), Customization
│   │   │   ├── data/                   # AvatarPreferencesRepository
│   │   │   ├── manager/                # AvatarStateManager (state transitions & reactive timers)
│   │   │   ├── tts/                    # AvatarSpeechManager (TTS audio & viseme lip-sync)
│   │   │   └── ui/                     # AvatarRenderer (Canvas vector engine), Views & Customization
│   │   └── ui/                         # Navigation & Screens
│   │       ├── MainActivity.kt         # FragmentActivity with 7 destinations & permissions handler
│   │       ├── navigation/             # Screen routes & responsive MaranBottomNavBar
│   │       └── screens/
│   │           ├── lock/               # BiometricPrompt with PIN fallback & crash protection
│   │           ├── chat/               # Trilingual Tamil/Tanglish/English Voice Chat
│   │           ├── calls/              # Phase 2 Call Summary Log with offline setup guidance
│   │           ├── approvals/          # Phase 3 Workspace Approvals Queue with offline setup guidance
│   │           ├── reminders/          # Reminders management & completion
│   │           ├── vault/              # SQLCipher Encrypted Memory Vault
│   │           └── settings/           # Encrypted secret management & backend connection tester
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
│   └── README.md                       # Complete backend setup, curl test suite & dialer codes
│
├── PHASE3_README.md                    # Google OAuth console guide, token encryption & curl test suite
├── PHASE4_README.md                    # Avatar Companion architecture, states, and Maran checklist
├── .github/workflows/build-apk.yml     # Automated cloud APK builds on push to main
├── build.gradle.kts                    # Root Gradle Kotlin DSL
├── settings.gradle.kts                 # Subproject definitions
└── gradle/libs.versions.toml           # Version Catalog
```

---

## 🎨 Phase 4: Avatar Companion Overview

The Avatar Companion is an animated 2D AI mascot living across the app:
1. **Zero-Asset 2D Vector Canvas**: Pure Compose Canvas vector rendering that requires no external `.lottie` or `.riv` asset downloads. Ensures zero network latency, 60–90 FPS fluid rendering on Maran's Vivo Y100 AMOLED screen, and zero asset bloat.
2. **8 Reactive States**:
   - `IDLE`: Gentle breathing, periodic eye blinking every 3.5s.
   - `LISTENING`: Head tilted forward (+4°), alert pupils, acoustic pulse aura.
   - `THINKING`: Head tilted up (-7°), gaze upward, orbiting thought sparkles.
   - `SPEAKING`: Mouth dynamically modulates viseme openness (`CLOSED`, `SLIGHTLY_OPEN`, `OPEN`, `WIDE`, `ROUND`) in rhythm with speech.
   - `HAPPY`: Delighted crescent eyes (^_^), wide grin, bouncy celebration animation on completed work.
   - `ALERT`: Wide eyes, glowing red/orange beacon aura, exclamation mark badge on urgent reminders or missed calls.
   - `LOCKED`: Guarded posture and padlock badge when secured behind biometric/PIN lock.
   - `SLEEPING`: Gentle closed lashes, slow breathing cycle, floating "Zzz" nodes in standby mode.
3. **Deep Customization**:
   - **Characters**: Maran Panda, Vengai Tiger, Robo-Maran, Maran Classic.
   - **Wardrobe**: Tech Hoodie, Executive Blazer, Traditional Kurta & Zari, Casual Tee.
   - **Eyewear**: Aviator Sunglasses, Neon Cyber Visor, Round Geek Specs, No Eyewear.
   - **Backgrounds**: Neon Cyberpunk, Zen Garden, Deep Space Orbit, Minimalist Studio Dark.
   - **Battery Modes**: Full 60 FPS, Battery Saver 15 FPS, Turn Off Animations (Static).

See [**`PHASE4_README.md`**](PHASE4_README.md) for full architecture details and the step-by-step checklist Maran must do himself.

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

- **Phase 4 Avatar Companion Guide**: See [`PHASE4_README.md`](PHASE4_README.md).
- **Phase 3 Google Workspace & Approvals**: See [`PHASE3_README.md`](PHASE3_README.md).
- **Phase 2 Guardian Backend Setup**: See [`maran-ai-guardian/README.md`](maran-ai-guardian/README.md).
- **Cloud APK Builds**: Download latest unified debug APK (`maran-ai-debug-apk`) from [GitHub Actions](https://github.com/pugazhmara956-blip/maran-ai-android/actions).
