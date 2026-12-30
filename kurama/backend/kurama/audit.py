"""Append-only audit trail.

Records ids, intents, statuses and tool names only, never message bodies or secrets.
Writes JSON lines when a path is given; production should back this with a protected table.
"""

import json
import time
from pathlib import Path


class AuditLog:
    def __init__(self, path: str | None = None) -> None:
        self.path = Path(path) if path else None
        self.events: list[dict] = []

    def record(self, kind: str, **data: object) -> None:
        event = {"ts": time.time(), "kind": kind, **data}
        self.events.append(event)
        if self.path:
            with self.path.open("a", encoding="utf-8") as fh:
                fh.write(json.dumps(event, default=str) + "\n")
