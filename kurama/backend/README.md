# backend/

Python core and API. Run tests with `python -m pytest -q` from this folder. See the root README for the API quickstart.

Modules in `kurama/`:

- `language.py`: Tanglish normalization, intent and date/time parsing, Tanglish reply templates
- `policy.py`: risk rules and approval gates; unknown actions are denied
- `planner.py`: steps with dependencies; `order()` groups steps that can run in parallel
- `executor.py`: runs steps with approvals, idempotency keys, verification, retries and rollback
- `tools.py` and `integrations.py`: tool contract (schema, scopes, idempotency, rollback) and adapters
- `memory.py`: L1 short-term, L2 encrypted long-term, L3 documents
- `agent.py`: request to reply, with a pending-approval store
- `sync.py`, `scheduler.py`, `desktop.py`: Phase 5 and 6 pieces (see the root README for limits)
- `api.py`: FastAPI routes; `make_app` is the uvicorn factory
