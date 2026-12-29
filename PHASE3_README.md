# MARAN AI Phase 3: The Integrator & Human-in-the-Loop Approvals

Welcome to **Phase 3 ("The Integrator")** of **MARAN AI (மாறன்)**.
This phase connects MARAN AI to Google Workspace (Gmail, Google Calendar, Google Tasks) and personal Notes, guarded by a strict **Human-in-the-Loop Approval Architecture** ensuring **NO external action executes until Maran taps "Approve" in the Android app**.

---

## 🔒 1. Core Security Invariant: Zero Direct Writes

```
                          ┌──────────────────────────────────────┐
                          │ User Voice / Chat Input (Tamil/Eng)  │
                          └──────────────────┬───────────────────┘
                                             │
                                             ▼
                      ┌──────────────────────────────────────────────┐
                      │    Gemini 3.5 Flash Lite Planner Service     │
                      │  (Reads inbox context, drafts & schedules)   │
                      └──────────────────────┬───────────────────────┘
                                             │
                    STRICT: NEVER writes to external APIs directly
                                             │
                                             ▼
                      ┌──────────────────────────────────────────────┐
                      │        Supabase: public.pending_actions      │
                      │          (Status: 'PENDING' ONLY)            │
                      └──────────────────────┬───────────────────────┘
                                             │
                     Synchronized to Android Approvals Queue UI
                                             │
                        ┌────────────────────┴───────────────────┐
                        │                                        │
                 Maran taps REJECT                        Maran taps APPROVE
                        │                                        │
                        ▼                                        ▼
             POST /api/actions/:id/reject             POST /api/actions/:id/approve
             (Status -> 'REJECTED')                   (Executes Gmail / Cal / Tasks / Note)
                                                      (Status -> 'EXECUTED')
```

---

## 🛠️ 2. Google Cloud Console OAuth 2.0 Setup

Follow these steps to obtain your Google OAuth credentials:

### Step A: Enable Required Google APIs
1. Open the [Google Cloud Console](https://console.cloud.google.com).
2. Select or create your project (e.g., `maran-ai-assistant`).
3. Navigate to **APIs & Services > Library** and enable:
   - **Gmail API**
   - **Google Calendar API**
   - **Google Tasks API**

### Step B: Configure OAuth Consent Screen
1. Navigate to **APIs & Services > OAuth consent screen**.
2. Select **External** (or **Internal** if using a private Google Workspace domain) and click **Create**.
3. Fill in:
   - **App name**: `MARAN AI`
   - **User support email**: Your personal or work email.
   - **Developer contact information**: Your email.
4. On the **Scopes** page, click **Add or Remove Scopes** and add:
   - `https://www.googleapis.com/auth/gmail.readonly` (Read unread emails for context)
   - `https://www.googleapis.com/auth/gmail.compose` (Create drafts and send emails upon approval)
   - `https://www.googleapis.com/auth/calendar.events` (Manage events on primary calendar)
   - `https://www.googleapis.com/auth/tasks` (Manage user task lists)
   - `https://www.googleapis.com/auth/userinfo.email` (Identify connected account)
5. Under **Test Users**, click **Add Users** and add your Google account email (`pugazhmara956@gmail.com`).
6. Save and finish.

### Step C: Create OAuth 2.0 Web Client Credentials
1. Go to **APIs & Services > Credentials > Create Credentials > OAuth client ID**.
2. Select **Application type**: **Web application**.
3. Name: `MARAN AI Integrator Backend`.
4. Under **Authorized redirect URIs**, add:
   - Local development: `http://localhost:3000/api/auth/google/callback`
   - Production (Render): `https://maran-ai-guardian.onrender.com/api/auth/google/callback`
5. Click **Create** and copy your **Client ID** and **Client Secret**.

---

## 🔑 3. Generate AES-256-GCM Token Encryption Key

Google OAuth refresh tokens are sensitive long-lived credentials. MARAN AI encrypts all refresh tokens at rest in Supabase using **AES-256-GCM**.

Generate a cryptographically secure 32-byte hex key in your terminal:

```bash
openssl rand -hex 32
```
*Example output:* `f4b8c9d0123456789abcdef0123456789abcdef0123456789abcdef012345678`

Set this value as `TOKEN_ENCRYPTION_KEY` in your `.env` file.

---

## 🗄️ 4. Supabase SQL Migration

Run the migration script located at `maran-ai-guardian/supabase/phase3_schema.sql` in the **Supabase Dashboard > SQL Editor**:

```sql
-- Creates:
-- 1. public.google_tokens (stores AES-256-GCM encrypted refresh tokens)
-- 2. public.pending_actions (Human-in-the-Loop approval queue)
-- 3. public.notes (personal note-taking repository)
-- Enables Row Level Security (RLS) on all three tables.
```

---

## ⚙️ 5. Environment Variables (`.env`)

In `maran-ai-guardian/.env`:

```env
PORT=3000
GEMINI_API_KEY=your_gemini_api_key_here
GEMINI_MODEL=gemini-3.5-flash-lite
SUPABASE_URL=https://your-supabase-id.supabase.co
SUPABASE_SERVICE_ROLE_KEY=your_supabase_service_role_key
API_AUTH_TOKEN=your_shared_bearer_secret_for_android
PUBLIC_BASE_URL=https://maran-ai-guardian.onrender.com

# Phase 3 Google Workspace additions
GOOGLE_CLIENT_ID=your_google_client_id.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=your_google_client_secret
GOOGLE_REDIRECT_URI=https://maran-ai-guardian.onrender.com/api/auth/google/callback
TOKEN_ENCRYPTION_KEY=64_character_hex_key_from_openssl
```

---

## 🧪 6. Complete `curl` Verification Suite

Set your testing variables in bash:
```bash
export BASE_URL="http://localhost:3000" # or https://maran-ai-guardian.onrender.com
export AUTH_TOKEN="your_shared_bearer_secret_for_android"
```

### 1. Check Google Workspace Connection Status
```bash
curl -X GET "$BASE_URL/api/auth/google/status" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```
**Expected Response (Before Linking):**
```json
{
  "success": true,
  "data": {
    "connected": false
  }
}
```

### 2. Connect Google Account via Browser
Open the following URL in your browser:
```text
http://localhost:3000/api/auth/google
```
- Sign in with your Google Account.
- Grant consent for Gmail, Calendar, and Tasks.
- You will be redirected to `/api/auth/google/callback` displaying the green confirmation page: **"Workspace Connected!"**.

Re-verify status:
```bash
curl -X GET "$BASE_URL/api/auth/google/status" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```
**Expected Response:**
```json
{
  "success": true,
  "data": {
    "connected": true,
    "email": "maran@example.com"
  }
}
```

---

### 3. Test Agent Planning (`POST /api/agent/plan`)

#### Test Case A: Meeting Scheduling in Tanglish
```bash
curl -X POST "$BASE_URL/api/agent/plan" \
  -H "Authorization: Bearer $AUTH_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "message": "Nalaikku kaalaila 10 AM ku Suresh oda Q1 product review meeting schedule pannu"
  }'
```
**Expected Behavior:**
- Returns Gemini's polite conversational reply.
- Returns created `CREATE_EVENT` action in `actions` array with status `PENDING`.
- **Zero writes to Google Calendar at this point.**

#### Test Case B: Email Sending in English
```bash
curl -X POST "$BASE_URL/api/agent/plan" \
  -H "Authorization: Bearer $AUTH_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "message": "Send an email to suresh@example.com with subject Deployment Update saying the Phase 3 backend is deployed and ready for testing."
  }'
```
**Expected Response:**
```json
{
  "success": true,
  "reply": "I have drafted the email to Suresh regarding the Deployment Update and placed it in your approval queue.",
  "actions": [
    {
      "id": "c8b417e2-4521-4f18-9c12-320d7f998abc",
      "action_type": "SEND_EMAIL",
      "title": "Email Suresh: Deployment Update",
      "payload": {
        "to": "suresh@example.com",
        "subject": "Deployment Update",
        "body": "Hi Suresh,\n\nThe Phase 3 backend has been deployed and is ready for end-to-end testing.\n\nBest,\nMaran"
      },
      "status": "PENDING"
    }
  ]
}
```

#### Test Case C: Personal Note in Tamil / Tanglish
```bash
curl -X POST "$BASE_URL/api/agent/plan" \
  -H "Authorization: Bearer $AUTH_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "message": "Note panniko: Bangalore trip apo Ooty tea leaves vanganum"
  }'
```
**Expected Response:**
Creates a `SAVE_NOTE` action with title and content in `pending_actions` (`status: PENDING`).

---

### 4. List Pending Actions (`GET /api/actions`)
```bash
curl -X GET "$BASE_URL/api/actions?status=PENDING" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```
**Response:**
Returns list of all pending items waiting for Maran's decision.

---

### 5. Approve Action (`POST /api/actions/:id/approve`)
*Execute the staged action:*
```bash
export ACTION_ID="c8b417e2-4521-4f18-9c12-320d7f998abc"

curl -X POST "$BASE_URL/api/actions/$ACTION_ID/approve" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```
**Response:**
```json
{
  "success": true,
  "status": "EXECUTED",
  "result": {
    "messageId": "19409871625432ab"
  },
  "action": {
    "id": "c8b417e2-4521-4f18-9c12-320d7f998abc",
    "status": "EXECUTED",
    "decided_at": "2026-12-29T08:20:00.000Z"
  }
}
```
*Result: The email is sent via the Gmail API, or event is created on Google Calendar.*

---

### 6. Reject Action (`POST /api/actions/:id/reject`)
```bash
curl -X POST "$BASE_URL/api/actions/$ACTION_ID/reject" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```
**Response:**
```json
{
  "success": true,
  "status": "REJECTED",
  "action": {
    "id": "c8b417e2-4521-4f18-9c12-320d7f998abc",
    "status": "REJECTED",
    "decided_at": "2026-12-29T08:22:00.000Z"
  }
}
```

---

### 7. Notes API Verification

#### Create Note:
```bash
curl -X POST "$BASE_URL/api/notes" \
  -H "Authorization: Bearer $AUTH_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Architecture Ideas",
    "content": "Phase 4 should explore local ONNX voice models on-device.",
    "tags": ["architecture", "ai"]
  }'
```

#### List Notes:
```bash
curl -X GET "$BASE_URL/api/notes?limit=10" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```

#### Delete Note:
```bash
curl -X DELETE "$BASE_URL/api/notes/<NOTE_ID>" \
  -H "Authorization: Bearer $AUTH_TOKEN"
```

---

## 📱 7. Android App Approvals Screen

In the Android application:
1. Open the **Approvals** tab (with the pending count badge).
2. If Google Workspace is not linked, tap **Connect** to open the OAuth flow in your device browser.
3. Review pending cards:
   - 🔴 **SEND EMAIL**: Review recipient, subject, body. Tapping "Approve & Send" opens a confirmation dialog.
   - 🔵 **GMAIL DRAFT**: Staged into your Gmail drafts folder upon approval.
   - 🟢 **CALENDAR EVENT**: Shows meeting title, start/end time, and location.
   - 🟣 **GOOGLE TASK**: Creates task on Google Tasks.
   - 🟡 **PERSONAL NOTE**: Stored in your private Supabase notes table.
4. Tap **Approve** or **Reject**. The card updates in real-time with an execution checkmark or rejection badge.
