"""HTTP API. Run from backend/: uvicorn kurama.api:make_app --factory

Every route needs 'Authorization: Bearer <KURAMA_API_TOKEN>'. Device identity and TLS come from the deployment layer.
"""

import os

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel

from .agent import Agent, Reply
from .audit import AuditLog
from .integrations import build_registry
from .memory import MemoryStore


class ChatIn(BaseModel):
    text: str
    selected: str | None = None


class MemoryIn(BaseModel):
    key: str
    value: str


def _out(r: Reply) -> dict:
    return {"text": r.text, "status": r.status, "plan_id": r.plan_id}


def create_app(agent: Agent, memory: MemoryStore, token: str) -> FastAPI:
    app = FastAPI(title="KURAMA")

    def require_token(authorization: str | None = Header(default=None)) -> None:
        if authorization != f"Bearer {token}":
            raise HTTPException(status_code=401, detail="unauthorized")

    auth = [Depends(require_token)]

    @app.post("/chat", dependencies=auth)
    def chat(body: ChatIn):
        return _out(agent.handle(body.text, selected=body.selected))

    @app.post("/plans/{plan_id}/approve", dependencies=auth)
    def approve(plan_id: str):
        return _out(agent.approve(plan_id))

    @app.post("/plans/{plan_id}/reject", dependencies=auth)
    def reject(plan_id: str):
        return _out(agent.reject(plan_id))

    @app.get("/memory", dependencies=auth)
    def list_memory():
        return memory.inspect()

    @app.post("/memory", dependencies=auth)
    def save_memory(body: MemoryIn):
        memory.remember(body.key, body.value, user_confirmed=True)  # the user submitted it explicitly
        return {"status": "saved"}

    @app.delete("/memory/{key}", dependencies=auth)
    def forget_memory(key: str):
        return {"removed": memory.forget(key)}

    return app


def make_app() -> FastAPI:
    """Factory for uvicorn. Reads KURAMA_MEMORY_KEY (a Fernet key), KURAMA_API_TOKEN, KURAMA_DB, KURAMA_AUDIT."""
    memory = MemoryStore(os.environ.get("KURAMA_DB", "kurama.db"),
                         fernet_key=os.environ["KURAMA_MEMORY_KEY"].encode())
    agent = Agent(build_registry(), AuditLog(os.environ.get("KURAMA_AUDIT", "audit.jsonl")), memory)
    return create_app(agent, memory, os.environ["KURAMA_API_TOKEN"])
