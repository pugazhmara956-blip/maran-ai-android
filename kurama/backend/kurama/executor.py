"""Runs plan steps under policy: approvals, idempotency, verification, retries and rollback."""

import hashlib
import json

from .audit import AuditLog
from .planner import Step, order
from .policy import evaluate
from .tools import ToolRegistry


def _resolve(params: dict, results: dict) -> dict:
    """Replace '@step.field' references with values produced by earlier steps."""
    out = {}
    for key, value in params.items():
        if isinstance(value, str) and value.startswith("@"):
            step_id, field_name = value[1:].split(".", 1)
            out[key] = results[step_id]["result"][field_name]
        else:
            out[key] = value
    return out


class Executor:
    def __init__(self, registry: ToolRegistry, audit: AuditLog, max_attempts: int = 2) -> None:
        self.registry = registry
        self.audit = audit
        self.max_attempts = max_attempts
        self._completed: dict[str, dict] = {}  # idempotency key -> result of an earlier success

    def run(self, steps: list[Step], approved: set[str] | None = None) -> dict[str, dict]:
        approved = approved or set()
        results: dict[str, dict] = {}
        finished: list[tuple[Step, dict, dict]] = []
        halted = False
        for group in order(steps):
            for step in group:
                if halted or any(results.get(d, {}).get("status") != "done" for d in step.depends_on):
                    results[step.id] = {"status": "skipped"}
                    continue
                params = _resolve(step.params, results)
                outcome = self._decide_and_run(step, params, approved, finished)
                results[step.id] = outcome
                if outcome["status"] == "failed":
                    halted = True
                    self._rollback(finished)
                self.audit.record("step", step=step.id, action=step.action, status=outcome["status"])
        return results

    def _decide_and_run(self, step: Step, params: dict, approved: set[str],
                        finished: list[tuple[Step, dict, dict]]) -> dict:
        if step.action not in self.registry:
            return {"status": "blocked", "reason": "unknown action"}
        decision = evaluate(step.action, params)
        if not decision.allowed:
            return {"status": "blocked", "reason": decision.reason}
        try:
            self.registry.validate(step.action, params)
        except ValueError as exc:
            return {"status": "needs_info", "reason": str(exc)}
        if decision.needs_approval and step.id not in approved:
            return {"status": "awaiting_approval", "reason": decision.reason}
        outcome = self._execute(step.action, params)
        if outcome["status"] == "done":
            finished.append((step, params, outcome["result"]))
        return outcome

    def _execute(self, action: str, params: dict) -> dict:
        spec = self.registry.get(action)
        key = self._key(action, params)
        if key in self._completed:  # duplicate-action protection
            return {"status": "done", "result": self._completed[key], "cached": True}
        error = "unknown error"
        for attempt in range(1, self.max_attempts + 1):
            try:
                result = spec.execute(params)
                if not spec.verify(params, result):
                    raise RuntimeError("verification failed")
                self._completed[key] = result
                return {"status": "done", "result": result, "attempts": attempt}
            except Exception as exc:  # a failing tool becomes a step status, never a crash
                error = str(exc) or type(exc).__name__
                if not spec.idempotent:
                    break  # never retry a non-idempotent action blindly
        return {"status": "failed", "reason": error}

    def _rollback(self, finished: list[tuple[Step, dict, dict]]) -> None:
        for step, params, result in reversed(finished):
            self._completed.pop(self._key(step.action, params), None)
            spec = self.registry.get(step.action)
            if spec.rollback:
                spec.rollback(params, result)
                self.audit.record("rollback", step=step.id, action=step.action)
        finished.clear()

    @staticmethod
    def _key(action: str, params: dict) -> str:
        blob = json.dumps({"action": action, "params": params}, sort_keys=True, default=str)
        return hashlib.sha256(blob.encode()).hexdigest()
