# MARAN AI — The Guardian (Phase 2 Backend)

Missed-call AI voice agent backend for **MARAN AI**. When your phone is unanswered, busy, or unreachable, Indian telecom conditional call forwarding routes the call to an **Exotel virtual number**. The Guardian greets the caller in **Tamil / Tanglish**, records their voice message, transcribes it via **Gemini 3.5 Flash Lite**, categorizes urgency, logs it into **Supabase**, and sends an instant summary to your **WhatsApp** and **Android app**.

---

## 🏗️ Architecture Flow

```
Caller (Missed Call)
       │
       ▼ (Telecom Conditional Forwarding: *61* / *67* / *62*)
Exotel Virtual Number
       │
       ▼ (Webhook: POST /api/telephony/incoming-call)
Guardian Backend
       │ ◄── Returns Exotel XML (Tamil Greeting + <Record>)
Caller speaks voicemail (Tamil / Tanglish / English)
       │
       ▼ (Callback: POST /api/telephony/process-speech)
Guardian Backend (Immediate 200 OK + Async Pipeline)
       │
       ├──► 1. Download audio file from Exotel (Basic Auth)
       ├──► 2. Send inline base64 audio to Gemini 3.5 Flash Lite
       │       └── Extracts: caller_name, transcript, matter, urgency
       ├──► 3. Insert record into Supabase (public.call_logs)
       ├──► 4. Send formatted alert via Meta WhatsApp Cloud API
       └──► 5. Synced to MARAN AI Android App (GET /api/calls)
```

---

## 📋 Environment Variables Checklist

Set these in your `.env` (or in Render/Railway dashboard):

| Variable | Description | Example |
|---|---|---|
| `PORT` | Local server port (Render auto-sets this) | `3000` |
| `GEMINI_API_KEY` | Google AI Studio Gemini API Key | `AIzaSy...` |
| `GEMINI_MODEL` | Target multimodal model | `gemini-3.5-flash-lite` |
| `SUPABASE_URL` | Supabase Project URL | `https://xyz.supabase.co` |
| `SUPABASE_SERVICE_ROLE_KEY` | Service role key (bypasses RLS) | `eyJhbGci...` |
| `EXOTEL_SID` | Exotel Account SID | `exotel_sid_123` |
| `EXOTEL_TOKEN` | Exotel API Token | `exotel_tok_456` |
| `EXOTEL_GREETING_AUDIO_URL` | Optional pre-recorded Tamil audio | `https://.../greeting.mp3` |
| `WHATSAPP_TOKEN` | Meta WhatsApp Cloud API Token | `EAA...` |
| `WHATSAPP_PHONE_NUMBER_ID` | Meta WhatsApp Sender Phone Number ID | `102938475610` |
| `MARAN_PHONE_NUMBER` | Your personal WhatsApp (country code + digits) | `919876543210` |
| `API_AUTH_TOKEN` | Shared Bearer secret for Android app | `maran_secret_key_88` |
| `PUBLIC_BASE_URL` | Public deployment URL | `https://maran-guardian.onrender.com` |

---

## 🗄️ Supabase Database Setup

1. Open your Supabase Dashboard -> **SQL Editor**.
2. Run the migration script located in [`supabase/schema.sql`](supabase/schema.sql):

```sql
CREATE TABLE IF NOT EXISTS public.call_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    caller_number TEXT NOT NULL,
    caller_name TEXT,
    transcript TEXT,
    matter TEXT,
    urgency TEXT CHECK (urgency IN ('High', 'Medium', 'Low')) DEFAULT 'Medium',
    audio_recording_url TEXT,
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_call_logs_created_at ON public.call_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_call_logs_caller_number ON public.call_logs (caller_number);
ALTER TABLE public.call_logs ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Service role has full access to call_logs"
    ON public.call_logs FOR ALL TO service_role USING (true) WITH CHECK (true);
```

---

## 🚀 Deployment to Render.com (Step-by-Step)

### Option A: Using `render.yaml` (Blueprint)
1. Fork or push this repository to GitHub.
2. In Render Dashboard, click **New +** -> **Blueprint**.
3. Select this repository. Render automatically reads `maran-ai-guardian/render.yaml`.
4. Enter the required secret environment variables listed above.
5. Click **Apply**. Render will install, build, and deploy the service.

### Option B: Manual Web Service
1. In Render Dashboard, click **New +** -> **Web Service**.
2. Connect your GitHub repository.
3. Configure:
   - **Root Directory**: `maran-ai-guardian`
   - **Environment**: `Node`
   - **Build Command**: `npm install && npm run build`
   - **Start Command**: `npm start`
   - **Plan**: Free or Starter
4. Add the Environment Variables from the checklist above.
5. Click **Create Web Service**. Note your public URL (e.g., `https://maran-guardian.onrender.com`).
6. Set `PUBLIC_BASE_URL` in your environment variables to this URL.

---

## 📞 Exotel Telephony Configuration

1. Log in to your **Exotel Dashboard** (`my.exotel.com`).
2. Go to **App Bazaar** -> **Create App**.
3. Add a **Passthru (HTTP Callback) Applet**:
   - **URL**: `https://<YOUR_RENDER_URL>/api/telephony/incoming-call`
   - **HTTP Method**: `POST`
4. Attach this App to your Exotel Virtual Landline/Mobile Number.
5. When a call arrives, Exotel requests `incoming-call`, receives the XML greeting, records the caller, and posts the recording to `/api/telephony/process-speech`.

---

## 📱 India Conditional Call Forwarding Setup

To route your personal SIM's missed calls to your Exotel Guardian number, dial these MMI codes on your phone (Airtel, Jio, Vi, BSNL):

| Condition | Forwarding Code (Dial from Phone) | Description |
|---|---|---|
| **When Unanswered (No Reply)** | `*61*+91<EXOTEL_NUMBER>#` | Forwards if you don't pick up within 20-30s |
| **When Busy / Rejected** | `*67*+91<EXOTEL_NUMBER>#` | Forwards if you decline the call or are on another call |
| **When Unreachable / Switched Off** | `*62*+91<EXOTEL_NUMBER>#` | Forwards if phone has no signal or battery is dead |
| **All Conditional (Jio/Airtel/Vi)** | `*004*+91<EXOTEL_NUMBER>#` | Activates all 3 conditional forwardings at once |

### How to Cancel / Deactivate Forwarding:
- Cancel Unanswered: `##61#`
- Cancel Busy: `##67#`
- Cancel Unreachable: `##62#`
- **Cancel ALL Forwarding**: `##002#`

---

## 🧪 Complete `curl` Test Suite

Run these commands in your terminal to test every endpoint:

### 1. Health Check
```bash
curl -X GET "https://<YOUR_RENDER_URL>/health"
```
**Expected Response:**
```json
{
  "status": "healthy",
  "service": "MARAN AI Guardian Voice Agent",
  "version": "2.0.0",
  "timestamp": "2026-12-29T08:00:00.000Z"
}
```

---

### 2. Test Incoming Call Exotel XML Greeting
```bash
curl -X POST "https://<YOUR_RENDER_URL>/api/telephony/incoming-call" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "CallSid=test_call_123&From=919876543210"
```
**Expected Response (`Content-Type: application/xml`):**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<Response>
    <Say>வணக்கம். மாறன் இப்போது அழைப்பை ஏற்க இயலவில்லை. பீப் ஒலிக்கு பின் உங்கள் பெயரை மற்றும் அவசர செய்தியை கூறுங்கள்.</Say>
    <Record action="https://<YOUR_RENDER_URL>/api/telephony/process-speech" method="POST" maxLength="30" timeout="3" finishOnKey="#" />
</Response>
```

---

### 3. Test Speech Processing Callback (Voicemail Simulation)
Simulate Exotel posting a recorded Tamil voicemail URL:

```bash
curl -X POST "https://<YOUR_RENDER_URL>/api/telephony/process-speech" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "CallSid=test_call_999" \
  -d "From=919443322110" \
  -d "RecordingUrl=https://actions.google.com/sounds/v1/speech/greeting_male.ogg"
```
**Expected Response:**
Immediate HTTP `200 OK` with `<Response/>`.
Check your server logs to see the async pipeline download, transcribe via Gemini 3.5, save to Supabase, and dispatch a WhatsApp alert!

---

### 4. Test Fetching Call Logs (Android App Endpoint)
```bash
curl -X GET "https://<YOUR_RENDER_URL>/api/calls?limit=10" \
  -H "Authorization: Bearer <YOUR_API_AUTH_TOKEN>"
```
**Expected Response:**
```json
{
  "success": true,
  "count": 1,
  "data": [
    {
      "id": "c71a396e-52f1-4db8-9fc3-28f321481f3b",
      "caller_number": "919443322110",
      "caller_name": "Kumar",
      "transcript": "Maran, Kumar pesren. Emergency documents sign pannanum, udane call back pannunga.",
      "matter": "Kumar needs urgent document signing and requested an immediate callback.",
      "urgency": "High",
      "audio_recording_url": "https://actions.google.com/sounds/v1/speech/greeting_male.ogg",
      "created_at": "2026-12-29T08:05:00.123Z"
    }
  ]
}
```

---

## 🛡️ License
Private & Confidential — Built for MARAN AI.
