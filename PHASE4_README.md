# MARAN AI Phase 4: Avatar Companion (அவதார் தோழன்)

Welcome to **Phase 4 ("Avatar Companion")** of **MARAN AI (மாறன்)**.
Phase 4 introduces an expressive, animated 2D AI mascot (inspired by Muse/Panda) that lives on the Home, Chat, and Lock screens, featuring **real-time lip synchronization**, **8 emotional/behavioral states**, **event-driven reactivity**, and **deep customization**.

---

## 🎨 1. Avatar Architecture & Performance

### Why Pure 2D Vector Canvas was Chosen over Bulky External Assets
1. **Low Battery Use on Vivo Y100**: Designed specifically for mid-range hardware (like Maran's Vivo Y100 with 90/120 Hz AMOLED display). Rendering via hardware-accelerated Compose Skia Canvas avoids CPU-heavy Lottie JSON deserialization and huge Rive binary runtime allocations.
2. **100% Offline & Zero Asset Bloat**: Requires zero external network downloads or CDN dependencies. The companion renders instantaneously on app launch.
3. **Dynamic Customization Layering**: Every character (Panda, Tiger, Robo, Maran), outfit (Hoodie, Blazer, Kurta, Tee), and accessory (Aviator shades, Cyber visor, Specs) is procedurally composed on the fly.
4. **Battery Saver & Static Mode**:
   - `FULL_60FPS`: Smooth motion with breathing cycles, eye blinking, and acoustic auras.
   - `BATTERY_SAVER_15FPS`: Throttles frame rates to preserve power during extended voice sessions.
   - `STATIC_OFF`: Freezes continuous redraw loops completely, ensuring 0% idle animation battery drain.
5. **Future 3D Avatar Roadmap**: Kept lightweight 2D first to protect thermals and battery life on Vivo Y100; optional 3D SceneView/Filament can be added later if performance headroom permits.

---

## 🎭 2. The 8 Avatar States

```
                ┌────────────────────────────────────────────────────────┐
                │                       IDLE                             │
                │     (Breathing cycle, blinking every 3-5 seconds)      │
                └───────┬───────────────────┬───────────────────┬────────┘
                        │                   │                   │
            User speaks │       Gemini      │       Action      │  Urgent Call /
            into mic    │     generating    │      Approved     │  Reminder fires
                        ▼                   ▼                   ▼               ▼
                 ┌─────────────┐     ┌─────────────┐     ┌─────────────┐ ┌─────────────┐
                 │  LISTENING  │     │  THINKING   │     │    HAPPY    │ │    ALERT    │
                 │ (Acoustic   │     │ (Head tilt, │     │ (Crescent   │ │ (Exclamation│
                 │  rings)     │     │  sparkles)  │     │  eyes, grin)│ │  red aura)  │
                 └─────────────┘     └─────────────┘     └─────────────┘ └─────────────┘
                        │                   │                   │               │
                        └───────────────────┴─────────┬─────────┴───────────────┘
                                                      │
                                                      ▼
                                              ┌───────────────┐
                                              │   SPEAKING    │
                                              │ (Real-time    │
                                              │  lip sync)    │
                                              └───────────────┘
```

1. **`IDLE`**: Natural periodic blinking (every 3.5s with 120ms closure), gentle breathing scale (0.985x to 1.015x), resting curved smile.
2. **`LISTENING`**: Head tilts forward (+4°), alert pupils, glowing acoustic cyan rings pulsing outward when microphone is active.
3. **`THINKING`**: Head tilted sideways and up (-7°), eyes gazing upward in contemplation, three orbiting floating sparkles above forehead.
4. **`SPEAKING`**: Mouth dynamically opens and closes with varying width and aperture in sync with Text-To-Speech cadence.
5. **`HAPPY`**: Delighted crescent arc eyes (^_^), rosy cheeks, wide joyful grin, bouncy celebration animation when tasks/approvals finish.
6. **`ALERT`**: Wide eyes, glowing red/orange warning beacon aura, floating exclamation badge (`!`) on reminders or high-urgency missed calls.
7. **`LOCKED`**: Guarded expression, flat mouth line, golden padlock badge active while app is locked behind PIN/Biometrics.
8. **`SLEEPING`**: Closed curved eyelashes, deep slow breathing rhythm, floating "Zzz" nodes during standby sleep mode.

---

## 🗣️ 3. Real-Time Lip Synchronization (TTS Visemes)

The companion's speech engine (`AvatarSpeechManager.kt`) wraps Android `TextToSpeech` with support for Tamil (`ta-IN`) and Indian English (`en-IN`).
As speech plays, an `UtteranceProgressListener` modulates visemes across 5 mouth shapes:
- **`CLOSED`**: Resting consonant line (m, p, b).
- **`SLIGHTLY_OPEN`**: Neutral opening (t, d, s, z).
- **`OPEN`**: Medium aperture showing upper teeth and red cavity (e, eh, ah).
- **`WIDE`**: Broad vocalization with tongue visible (aa, excitement).
- **`ROUND`**: Circular o-shape lips (o, oo, u, w).

---

## 👔 4. Customization Options

Maran can customize his companion via the **Avatar** tab:

1. **Companion Characters**:
   - 🐼 **Maran Panda**: Cute, friendly panda with charcoal eye patches and pink inner ears.
   - 🐯 **Vengai (Tiger)**: Brave royal Tamil tiger with golden fur, white muzzle, and warrior stripes.
   - 🤖 **Robo-Maran**: Sleek titanium cybernetic droid with glowing optical visor and antenna.
   - 🧑 **Maran Classic**: Cool stylized young companion with undercut hair and sharp features.

2. **Wardrobe & Outfits**:
   - 🧥 **Tech Hoodie**: Modern charcoal hoodie with cyan drawstrings.
   - 👔 **Executive Blazer**: Sharp navy blazer with crisp white shirt collar and red tie.
   - 🥻 **Traditional Kurta & Zari**: Pristine white silk kurta with golden *zari* sash (*angavastram*).
   - 👕 **Casual Graphic Tee**: Royal blue t-shirt with AI star chest emblem.

3. **Eyewear & Sunglasses**:
   - 🕶️ **Aviator Sunglasses**: Dark mirrored lenses with gold bridge bar and white glare reflection streak.
   - 🥽 **Neon Cyber Visor**: Glowing futuristic cyan/purple holographic visor bar.
   - 👓 **Round Geek Specs**: Horn-rimmed circular intellectual glasses.
   - 🚫 **No Eyewear**: Natural expressive eyes.

4. **Atmospheres / Backgrounds**:
   - 🌌 **Neon Cyberpunk**
   - 🌿 **Zen Garden**
   - 🚀 **Deep Space Orbit**
   - 🎬 **Minimalist Studio Dark**

5. **Battery & Performance Modes**:
   - ⚡ **Full Animation (60 FPS)**: Maximum visual fidelity with continuous breathing and particles.
   - 🔋 **Battery Saver (15 FPS)**: Throttles animation cadence to extend battery life on Vivo Y100.
   - 🛑 **Turn Off Animations (Static)**: Disables all continuous rendering loops for zero battery drain.

---

## ⚡ 5. Acceptance Test Checklist

| Test Item | Verification Procedure | Expected Outcome |
|---|---|---|
| **Listening State** | Tap mic button on Chat screen | Companion tilts head forward, pupils widen, and acoustic pulse rings appear |
| **Thinking State** | Send any query to Gemini AI | Companion tilts head up/sideways, eyes look upward, and thinking sparkles orbit |
| **Speaking & Lip Sync** | Tap speaker icon next to any assistant reply | Companion vocalizes in Tamil/English while mouth opens and closes rhythmically |
| **Locked State** | Launch app or lock screen | Companion displays padlock badge and guarded/sleepy expression until PIN entered |
| **Unlock Celebration** | Enter correct 4-digit PIN | Companion smiles with crescent eyes and says *"Welcome back, Maran!"* |
| **Urgent Alert** | Trigger reminder alarm or high urgency call | Companion displays glowing red aura and exclamation badge |
| **Animation Toggle** | Go to Avatar tab -> Select "Static (Turn Off)" | All continuous animations freeze; static pose remains with zero CPU/GPU overhead |

---

## 📋 6. Exact Steps Maran Must Do Himself

Here is the exact checklist of manual actions required by Maran to run all 4 phases end-to-end:

### 1. Android App Setup (Local properties / GitHub Secrets)
- Open `local.properties` (or set GitHub Actions Secret `GEMINI_API_KEY`):
  ```properties
  GEMINI_API_KEY=AIzaSy...your_gemini_api_key_here
  GUARDIAN_BACKEND_URL=https://maran-ai-guardian.onrender.com
  GUARDIAN_AUTH_TOKEN=your_chosen_secret_bearer_token
  ```
- Install the debug APK generated by GitHub Actions onto your **Vivo Y100**.
- On first launch, create your **4-digit security PIN** and allow Fingerprint biometrics.

### 2. Indian Telecom Conditional Call Forwarding (SIM MMI Codes)
Dial these codes from your phone dialer (Airtel, Jio, Vi, or BSNL) to route missed calls to your Exotel Guardian number:
- Unanswered calls (25s): `*61*+91<EXOTEL_NUMBER>#`
- When Busy / Declined: `*67*+91<EXOTEL_NUMBER>#`
- When Unreachable: `*62*+91<EXOTEL_NUMBER>#`
- **Activate All Three**: `*004*+91<EXOTEL_NUMBER>#`

### 3. Exotel Webhook Setup
- In your **Exotel Dashboard** (`my.exotel.com`), create a Passthru Applet pointing to:
  `https://maran-ai-guardian.onrender.com/api/telephony/incoming-call` (Method: `POST`).
- Attach this Applet to your Exotel Virtual Number.

### 4. Supabase Database Migration
- Open your **Supabase Dashboard > SQL Editor**.
- Run `maran-ai-guardian/supabase/schema.sql` (Phase 2 `call_logs`).
- Run `maran-ai-guardian/supabase/phase3_schema.sql` (Phase 3 `google_tokens`, `pending_actions`, `notes`).

### 5. Google Workspace OAuth Consent
- In Google Cloud Console, enable **Gmail API**, **Google Calendar API**, and **Google Tasks API**.
- Create a Web Application OAuth Client ID with redirect URI:
  `https://maran-ai-guardian.onrender.com/api/auth/google/callback`
- Generate a 32-byte hex encryption key in terminal: `openssl rand -hex 32`
- Set `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GOOGLE_REDIRECT_URI`, and `TOKEN_ENCRYPTION_KEY` in `maran-ai-guardian/.env`.
- In your mobile browser or Android app **Approvals** screen, tap **Connect Google Workspace** and approve permissions.

### 6. Avatar Customization
- Open the **Avatar** tab in the MARAN AI app.
- Choose your favorite companion (Panda, Vengai Tiger, Robo-Maran, or Maran Classic).
- Pick your outfit (e.g. Traditional Kurta with Zari, or Tech Hoodie) and shades (Aviators or Cyber Visor).
- Set Battery Mode to **Full 60 FPS** or **Battery Saver (15 FPS)**.
- Tap the companion anytime to hear a friendly greeting in Tamil: *"வணக்கம் மாறன்!"*
