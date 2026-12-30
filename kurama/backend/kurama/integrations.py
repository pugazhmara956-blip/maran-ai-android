"""Tool adapters for reminders, calendar, WhatsApp, Gmail, drafts and files, plus the default registry.

Real Google and WhatsApp connections need OAuth and device access, so Gmail raises NotConfigured until wired.
WhatsApp is never sent by KURAMA: it only prepares a composer payload the user confirms inside WhatsApp.
"""

import re
from dataclasses import dataclass, field
from pathlib import Path

from .tools import ToolRegistry, ToolSpec


class NotConfigured(RuntimeError):
    pass


@dataclass
class Services:
    reminders: list[dict] = field(default_factory=list)
    calendar: list[dict] = field(default_factory=list)
    composer_payloads: list[dict] = field(default_factory=list)
    allowed_roots: list[Path] = field(default_factory=list)  # folders delete_file may act inside


def build_registry(svc: Services | None = None) -> ToolRegistry:
    svc = svc or Services()
    reg = ToolRegistry()

    def create_reminder(p: dict) -> dict:
        item = {"title": p["title"], "date": p["date"], "time": p["time"]}
        for existing in svc.reminders:
            if existing == item:
                return {"status": "duplicate", **item}
        svc.reminders.append(item)
        return {"status": "created", **item}

    def reminder_saved(p: dict, r: dict) -> bool:
        return any(x == {"title": r["title"], "date": r["date"], "time": r["time"]} for x in svc.reminders)

    def create_event(p: dict) -> dict:
        event = {"id": f"evt-{len(svc.calendar) + 1}", "title": p["title"], "date": p["date"], "time": p["time"]}
        svc.calendar.append(event)
        return event

    def remove_event(p: dict, r: dict) -> None:
        svc.calendar[:] = [e for e in svc.calendar if e["id"] != r["id"]]

    def draft_message(p: dict) -> dict:
        who = p.get("recipient") or "Nanba"
        if p.get("occasion") == "birthday":
            return {"text": f"{who}, Happy birthday! Romba santhosham, ellaa nalamum kidaikkanum."}
        return {"text": f"Hi {who}, eppadi irukkeenga?"}

    def send_message(p: dict) -> dict:
        payload = {"status": "composer_ready", "package": "com.whatsapp",
                   "recipient": p["recipient"], "text": p["text"]}
        svc.composer_payloads.append(payload)
        return payload

    def send_email(p: dict) -> dict:
        raise NotConfigured("Gmail connect aagala: gmail.send scope venum")

    def draft_document(p: dict) -> dict:
        return {"title": p["title"], "body": p["body"]}

    def summarize(p: dict) -> dict:
        sentences = re.split(r"(?<=[.!?])\s+", p["text"].strip())
        return {"summary": " ".join(sentences[:2])}

    def delete_file(p: dict) -> dict:
        target = Path(p["target"]).resolve()
        if not any(target.is_relative_to(root.resolve()) for root in svc.allowed_roots):
            raise PermissionError("Intha folder-la delete panna permission illa")
        target.unlink()
        return {"path": str(target)}

    specs = [
        ToolSpec("create_reminder", "Save a reminder", ("title", "date", "time"), ("reminders:write",),
                 create_reminder, reminder_saved),
        ToolSpec("create_calendar_event", "Create a calendar event", ("title", "date", "time"),
                 ("calendar.events",), create_event, lambda p, r: any(e["id"] == r["id"] for e in svc.calendar),
                 rollback=remove_event),
        ToolSpec("draft_message", "Draft a message for review", (), (),
                 draft_message, lambda p, r: bool(r.get("text"))),
        ToolSpec("send_message", "Open WhatsApp composer with approved text", ("recipient", "text"), (),
                 send_message, lambda p, r: r.get("status") == "composer_ready"),
        ToolSpec("send_email", "Send an email via Gmail", ("to", "subject", "body"), ("gmail.send",),
                 send_email, lambda p, r: False, idempotent=False),
        ToolSpec("draft_document", "Draft a document body", ("title", "body"), (),
                 draft_document, lambda p, r: bool(r.get("body"))),
        ToolSpec("summarize_selected", "Summarize user-selected content", ("text",), (),
                 summarize, lambda p, r: bool(r.get("summary"))),
        ToolSpec("delete_file", "Delete a file inside allowed folders", ("target",), ("files.delete",),
                 delete_file, lambda p, r: not Path(r["path"]).exists(), idempotent=False),
    ]
    for spec in specs:
        reg.register(spec)
    return reg
