# MARAN AI — The Guardian & Integrator Backend (Phases 2 & 3)

The autonomous backend powering **MARAN AI**:
1. **The Guardian (Phase 2)**: Missed-call AI voice agent via Exotel cloud telephony, Gemini 3.5 Flash Lite audio transcription, Supabase persistence, and Meta WhatsApp Cloud API alert dispatch.
2. **The Integrator (Phase 3)**: Google Workspace integration (Gmail, Calendar, Tasks) and personal Notes with a strict **Human-in-the-Loop Approval Queue** where **zero external write actions execute** without Maran's explicit approval.

---

## 🏗️ Architecture Flow

```
                      ┌──────────────────────────────────────────────┐
                      │              Incoming Missed Call            │
                      └──────────────────────┬───────────────────────┘
                                             │ (Exotel Webhook)
                                             ▼
                             [POST /api/telephony/incoming-call]
                             Returns Tamil greeting + <Record>
                                             │
                                             ▼
                             [POST /api/telephony/process-speech]
                                             │
                       ┌─────────────────────┴─────────────────────┐
                       │                                           │
                       ▼                                           ▼
             Download Audio Buffer                         Immediate 200 OK
                       │
                       ▼
             Gemini 3.5 Flash Lite
             (caller_name, transcript, matter, urgency)
                       │
                       ▼
             Save to Supabase call_logs -> Alert WhatsApp

════════════════════════════════════════════════════════════════════════════════

                      ┌──────────────────────────────────────────────┐
                      │    User Message (English / Tamil / Tanglish)  │
                      └──────────────────────┬───────────────────────┘
                                             │
                                             ▼
                                  [POST /api/agent/plan]
                                             │
                                             ▼
                       Gemini 3.5 Flash Lite + Inbox/Calendar Context
                                             │
                                             ▼
                         Insert into Supabase public.pending_actions
                                   (Status: 'PENDING')
                                             │
                              NO WRITE APIS CALLED YET!
                                             │
                                             ▼
                             Android Approvals Screen Displays Card
                                             │
                       ┌─────────────────────┴─────────────────────┐
                       │                                           │
                Maran taps REJECT                           Maran taps APPROVE
                       │                                           │
                       ▼                                           ▼
          [POST /api/actions/:id/reject]               [POST /api/actions/:id/approve]
              (Status -> REJECTED)                     (Executes Gmail / Cal / Tasks / Note)
                                                       (Status -> EXECUTED)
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
| **Phase 3 Additions** | | |
| `GOOGLE_CLIENT_ID` | Google Cloud OAuth 2.0 Web Client ID | `12345...apps.googleusercontent.com` |
| `GOOGLE_CLIENT_SECRET` | Google Cloud OAuth 2.0 Web Client Secret | `GOCSPX-...` |
| `GOOGLE_REDIRECT_URI` | OAuth 2.0 Callback URL | `https://maran-guardian.onrender.com/api/auth/google/callback` |
| `TOKEN_ENCRYPTION_KEY` | 32-byte hex key for AES-256-GCM token encryption | `openssl rand -hex 32` |

---

## 🗄️ Supabase Database Setup

Execute the SQL scripts in your Supabase SQL Editor:
1. **Phase 2 Migration**: [`supabase/schema.sql`](supabase/schema.sql) (`call_logs`)
2. **Phase 3 Migration**: [`supabase/phase3_schema.sql`](supabase/phase3_schema.sql) (`google_tokens`, `pending_actions`, `notes`)

---

## 🚀 Deployment to Render.com

This repository includes a [`render.yaml`](render.yaml) blueprint:
1. Connect your GitHub repository to Render.
2. Select **Blueprint** and let Render parse `render.yaml`.
3. Provide the secret environment variables listed above.
4. Click **Apply**. Build command: `npm install && npm run build`, Start command: `npm start`.

---

## 🧪 Comprehensive `curl` Test Suite

### 1. Health Check
```bash
curl -X GET "$BASE_URL/health"
```

### 2. Google Workspace Status & OAuth
```bash
# Check status
curl -X GET "$BASE_URL/api/auth/google/status" -H "Authorization: Bearer $AUTH_TOKEN"

# Authorize in browser:
# Navigate to: $BASE_URL/api/auth/google
```

### 3. Agent Planner (`POST /api/agent/plan`)
```bash
curl -X POST "$BASE_URL/api/agent/plan" \
  -H "Authorization: Bearer $AUTH_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"message": "Schedule product demo meeting tomorrow at 3 PM with engineering team"}'
```

### 4. Approval Queue
```bash
# List pending
curl -X GET "$BASE_URL/api/actions?status=PENDING" -H "Authorization: Bearer $AUTH_TOKEN"

# Approve action (executes external API)
curl -X POST "$BASE_URL/api/actions/<ACTION_ID>/approve" -H "Authorization: Bearer $AUTH_TOKEN"

# Reject action (cancels action)
curl -X POST "$BASE_URL/api/actions/<ACTION_ID>/reject" -H "Authorization: Bearer $AUTH_TOKEN"
```

### 5. Notes CRUD
```bash
# Create Note
curl -X POST "$BASE_URL/api/notes" \
  -H "Authorization: Bearer $AUTH_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"title": "My Note", "content": "Important thoughts", "tags": ["personal"]}'

# List Notes
curl -X GET "$BASE_URL/api/notes" -H "Authorization: Bearer $AUTH_TOKEN"

# Delete Note
curl -X DELETE "$BASE_URL/api/notes/<NOTE_ID>" -H "Authorization: Bearer $AUTH_TOKEN"
```

---

## 🛡️ License
Private & Confidential — Built for MARAN AI.
