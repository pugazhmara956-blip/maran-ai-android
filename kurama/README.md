# KURAMA

Personal autonomous agent: local-first, permission-controlled, Tanglish-first. Blueprint: `docs/` and the KURAMA architecture PDF.

## What's in the repo

| Phase | Built | Still open |
|---|---|---|
| 1 Foundation | Android app: Tanglish chat, provider interface, offline echo provider, settings | Voice input; on-device test |
| 2 Memory | Tiered memory: L1 short-term TTL, L2 Fernet-encrypted SQLite with consent, retention, inspect, correct, forget; L3 keyword document search; memory API | SQLCipher; vector index (Qdrant); Android memory review screen |
| 3 Intelligence | Tanglish + English intent parsing; dependency-aware planner; default-deny policy engine; executor with approvals, idempotency, verification, retries, rollback; approval flow | LLM-based intent classification |
| 4 Integrations | Reminders; calendar (in-memory); WhatsApp composer payload (never sends); draft message and document; Gmail send stub; Android WhatsApp share helper | Google OAuth for Gmail and Calendar; WhatsApp helper wired into a screen |
| 5 Desktop | Sync gateway (per-device queue, idempotent applies, pause, revoke); Windows automation stub with approval gate | Windows UI Automation binding; Tauri shell; Playwright browser connector |
| 6 Advanced | Scheduler with bounded retries and status view; rollback on failure; CI workflow | Real notifications for scheduled jobs; more connectors |

## Run it

Backend (28 tests):

```bash
cd backend
pip install -r requirements-dev.txt
python -m pytest -q
```

API:

```bash
cd backend
export KURAMA_MEMORY_KEY=$(python -c "from cryptography.fernet import Fernet; print(Fernet.generate_key().decode())")
export KURAMA_API_TOKEN=change-me
uvicorn kurama.api:make_app --factory --reload
```

Try: `POST /chat` with `{"text": "Nethra ku birthday wish anuppu, naalaikku morning 8 manikku reminder podu"}`. The reply comes back as `awaiting_approval` with a `plan_id`. Then call `POST /plans/{plan_id}/approve`.

Android: open `android/` in Android Studio and run `app`.

## Limits to know

- **Android is not compiled yet.** This environment has no Android SDK. The CI workflow will show the first real build.
- **Real Google, WhatsApp and Windows connections need credentials or a device.** Until then they are stubs, in-memory, or raise `NotConfigured`.
- **Encryption:** values are Fernet-encrypted in the app. Production should move to SQLCipher with a key from the Android Keystore or a server secret store.
- **Sync and scheduler are in-memory.** Several processes need a shared store and real locks.
- **Intent parsing is rule-based.** It covers the blueprint's examples and common Tanglish words. Anything else gets "puriyala" and a request to rephrase.

## Layout

```
android/     Kotlin + Compose app, provider interface, chat, settings, WhatsApp share helper
backend/     kurama/ (core), tests/ (28 tests), FastAPI API
database/    schema.sql (L2 and L3 tables)
deployment/  Dockerfile for the backend
.github/     CI: backend tests and Android debug build
desktop/     Windows automation stub (Phase 5)
docs/        architecture notes
tests/       reserved for cross-module integration and security tests
```
