"""Tiered memory.

L1 short-term: in-process, expires after a TTL.
L2 long-term: user-approved values in SQLite, Fernet-encrypted at rest.
L3 knowledge: documents in SQLite, keyword retrieval (a vector index comes later).

One connection is shared across threads (FastAPI runs sync endpoints in a thread pool),
so every statement runs under a lock.
"""

import re
import sqlite3
import threading
import time
from collections import Counter
from pathlib import Path

from cryptography.fernet import Fernet

SCHEMA_PATH = Path(__file__).resolve().parents[2] / "database" / "schema.sql"
RETENTION_SECONDS = {"personal": 365 * 86400, "sensitive": 30 * 86400}
TOKEN_RE = re.compile(r"[a-z0-9]+")


class ConsentRequired(Exception):
    """Raised when something would be stored without the user's explicit approval."""


def _now(now: float | None) -> float:
    return time.time() if now is None else now


class MemoryStore:
    def __init__(self, db_path: str = ":memory:", fernet_key: bytes | None = None,
                 allow_plaintext: bool = False) -> None:
        if fernet_key is None and not allow_plaintext:
            raise ValueError("fernet_key is required; allow_plaintext is for tests only")
        self._fernet = Fernet(fernet_key) if fernet_key else None
        self._lock = threading.Lock()
        self._db = sqlite3.connect(db_path, check_same_thread=False)
        self._db.executescript(SCHEMA_PATH.read_text(encoding="utf-8"))
        self._short: dict[str, tuple[float, str]] = {}

    def _run(self, sql: str, params: tuple = ()) -> tuple[list, int]:
        with self._lock:
            cur = self._db.execute(sql, params)
            rows = cur.fetchall()
            self._db.commit()
            return rows, cur.rowcount

    # L1 short-term
    def set_short(self, key: str, value: str, ttl_seconds: float = 3600, now: float | None = None) -> None:
        self._short[key] = (_now(now) + ttl_seconds, value)

    def get_short(self, key: str, now: float | None = None) -> str | None:
        expires, value = self._short.get(key, (0.0, None))
        if value is None or expires < _now(now):
            self._short.pop(key, None)
            return None
        return value

    # L2 long-term
    def _seal(self, text: str) -> bytes:
        return self._fernet.encrypt(text.encode()) if self._fernet else text.encode()

    def _open(self, blob: bytes) -> str:
        return (self._fernet.decrypt(blob) if self._fernet else blob).decode()

    def remember(self, key: str, value: str, *, user_confirmed: bool, sensitivity: str = "personal",
                 source: str = "user_confirmed", now: float | None = None) -> None:
        if not user_confirmed:
            raise ConsentRequired(f"'{key}' store panna user consent venum")
        if sensitivity not in RETENTION_SECONDS:
            raise ValueError(f"unknown sensitivity: {sensitivity}")
        ts = _now(now)
        self._run(
            """INSERT INTO long_term (key, value, source, sensitivity, created_at, updated_at, retention_until)
               VALUES (?, ?, ?, ?, ?, ?, ?)
               ON CONFLICT(key) DO UPDATE SET value = excluded.value, source = excluded.source,
                   sensitivity = excluded.sensitivity, updated_at = excluded.updated_at,
                   retention_until = excluded.retention_until""",
            (key, self._seal(value), source, sensitivity, ts, ts, ts + RETENTION_SECONDS[sensitivity]),
        )

    def recall(self, key: str, now: float | None = None) -> str | None:
        rows, _ = self._run("SELECT value, retention_until FROM long_term WHERE key = ?", (key,))
        if not rows or rows[0][1] < _now(now):
            return None
        return self._open(rows[0][0])

    def context_for(self, keys: list[str]) -> dict[str, str]:
        """Fetch only the memories a task asks for, never the whole store."""
        found = {}
        for key in keys:
            value = self.recall(key)
            if value is not None:
                found[key] = value
        return found

    def inspect(self) -> list[dict]:
        rows, _ = self._run(
            "SELECT key, value, source, sensitivity, created_at, retention_until FROM long_term ORDER BY key"
        )
        return [
            {"key": k, "value": self._open(v), "source": s, "sensitivity": sens,
             "created_at": c, "retention_until": r}
            for k, v, s, sens, c, r in rows
        ]

    def correct(self, key: str, value: str, now: float | None = None) -> bool:
        _, count = self._run(
            "UPDATE long_term SET value = ?, updated_at = ? WHERE key = ?", (self._seal(value), _now(now), key)
        )
        return count == 1

    def forget(self, key: str) -> bool:
        _, count = self._run("DELETE FROM long_term WHERE key = ?", (key,))
        return count == 1

    def purge_expired(self, now: float | None = None) -> int:
        _, count = self._run("DELETE FROM long_term WHERE retention_until < ?", (_now(now),))
        return count

    # L3 knowledge
    def add_document(self, doc_id: str, title: str, body: str) -> None:
        self._run(
            "INSERT OR REPLACE INTO documents (doc_id, title, body) VALUES (?, ?, ?)",
            (doc_id, title, self._seal(body)),
        )

    def search_documents(self, query: str, k: int = 3) -> list[dict]:
        terms = set(TOKEN_RE.findall(query.lower()))
        rows, _ = self._run("SELECT doc_id, title, body FROM documents")
        scored = []
        for doc_id, title, blob in rows:
            counts = Counter(TOKEN_RE.findall(self._open(blob).lower()))
            score = sum(counts[t] for t in terms)
            if score:
                scored.append({"doc_id": doc_id, "title": title, "score": score})
        return sorted(scored, key=lambda d: d["score"], reverse=True)[:k]
