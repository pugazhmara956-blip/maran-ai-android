"""Orchestrator: request -> parse -> plan -> policy -> approval -> execute -> Tanglish reply."""

import re
import uuid
from dataclasses import dataclass
from datetime import datetime
from typing import Callable

from .audit import AuditLog
from .executor import Executor
from .language import parse, reply
from .memory import MemoryStore
from .planner import Step, plan
from .tools import ToolRegistry


@dataclass(frozen=True)
class Reply:
    text: str
    status: str  # done | awaiting_approval | needs_info | blocked | failed | answered | rejected
    plan_id: str | None = None


class Agent:
    def __init__(self, registry: ToolRegistry, audit: AuditLog, memory: MemoryStore,
                 llm: Callable[[str], str] | None = None) -> None:
        self.registry = registry
        self.audit = audit
        self.memory = memory
        self.llm = llm
        self.executor = Executor(registry, audit)
        self._pending: dict[str, list[Step]] = {}

    def handle(self, text: str, now: datetime | None = None, selected: str | None = None) -> Reply:
        if re.match(r"\s*remember\b", text, re.IGNORECASE):
            return self._remember(text)
        parsed = parse(text, now)
        self.audit.record("request", intent=parsed.intent)
        if parsed.intent == "chat":
            if self.llm is None:
                return Reply(reply("chat_unavailable"), "answered")
            return Reply(self.llm(text), "answered")
        steps = plan(parsed, selected)
        if not steps:
            return Reply(reply("unknown"), "answered")
        results = self.executor.run(steps)
        if any(r["status"] == "awaiting_approval" for r in results.values()):
            plan_id = uuid.uuid4().hex[:8]
            self._pending[plan_id] = steps
            return Reply(self._compose(steps, results), "awaiting_approval", plan_id)
        return Reply(self._compose(steps, results), self._overall(results))

    def approve(self, plan_id: str) -> Reply:
        steps = self._pending.pop(plan_id, None)
        if steps is None:
            return Reply(reply("nothing_pending"), "failed")
        results = self.executor.run(steps, approved={s.id for s in steps})
        self.audit.record("approved", plan=plan_id)
        return Reply(self._compose(steps, results), self._overall(results))

    def reject(self, plan_id: str) -> Reply:
        self._pending.pop(plan_id, None)
        self.audit.record("rejected", plan=plan_id)
        return Reply(reply("rejected"), "rejected")

    def _remember(self, text: str) -> Reply:
        match = re.match(r"\s*remember\s+(.+?)\s*[:=]\s*(.+)", text, re.IGNORECASE | re.DOTALL)
        if not match:
            return Reply(reply("remember_format"), "failed")
        key, value = match[1].strip(), match[2].strip()
        self.memory.remember(key, value, user_confirmed=True)  # an explicit ask counts as consent
        self.audit.record("memory_write")
        return Reply(reply("remembered", key=key), "done")

    def _compose(self, steps: list[Step], results: dict[str, dict]) -> str:
        lines, waiting = [], []
        for step in steps:
            outcome = results[step.id]
            status = outcome["status"]
            if status == "done":
                lines.append(_done_text(step, outcome))
            elif status == "awaiting_approval":
                waiting.append(_describe(step))
            elif status == "needs_info":
                lines.append(reply("missing_info", what=outcome["reason"]))
            elif status == "blocked":
                lines.append(reply("blocked"))
            elif status == "failed":
                lines.append(reply("failed"))
        if waiting:
            lines.append(reply("confirm_generic", what="; ".join(waiting)))
        return "\n\n".join(lines) or reply("done")

    @staticmethod
    def _overall(results: dict[str, dict]) -> str:
        statuses = {r["status"] for r in results.values()}
        for status in ("awaiting_approval", "needs_info", "failed", "blocked"):
            if status in statuses:
                return status
        return "done"


def _done_text(step: Step, outcome: dict) -> str:
    result = outcome.get("result", {})
    if step.action == "create_reminder":
        if result.get("status") == "duplicate":
            return reply("duplicate")
        return reply("reminder_set", when=f"{step.params['date']} {step.params['time']}")
    if step.action == "draft_message":
        return reply("draft_ready", text=result["text"])
    if step.action == "send_message":
        return reply("composer_ready")
    return reply("done")


def _describe(step: Step) -> str:
    if step.action == "send_message":
        return f"WhatsApp message to {step.params.get('recipient') or 'recipient'}"
    if step.action == "create_reminder":
        return f"reminder {step.params.get('date')} {step.params.get('time')}"
    return step.action
