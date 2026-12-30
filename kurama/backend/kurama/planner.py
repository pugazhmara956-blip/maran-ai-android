"""Turns a parsed request into steps with dependencies. Steps in one group can run in parallel."""

from dataclasses import dataclass, field

from .language import Parsed


@dataclass
class Step:
    id: str
    action: str
    params: dict = field(default_factory=dict)
    depends_on: tuple[str, ...] = ()


def plan(p: Parsed, selected: str | None = None) -> list[Step]:
    if p.intent == "birthday_plan":
        who = p.recipient or "Nanba"
        steps = [
            Step("draft", "draft_message", {"recipient": who, "occasion": "birthday"}),
            Step("reminder", "create_reminder", {"title": f"{who} birthday", "date": p.date, "time": p.time}),
        ]
        if p.wants_send:
            steps.append(Step("send", "send_message", {"recipient": who, "text": "@draft.text"}, ("draft",)))
        return steps
    if p.intent == "create_reminder":
        return [Step("reminder", "create_reminder", {"title": "Reminder", "date": p.date, "time": p.time})]
    if p.intent == "send_message":
        return [
            Step("draft", "draft_message", {"recipient": p.recipient}),
            Step("send", "send_message", {"recipient": p.recipient, "text": "@draft.text"}, ("draft",)),
        ]
    if p.intent == "delete_file":
        return [Step("delete", "delete_file", {"target": p.path})]
    if p.intent == "purchase":
        return [Step("buy", "purchase", {"text": p.text})]
    if p.intent == "summarize":
        return [Step("summary", "summarize_selected", {"text": selected})]
    if p.intent == "document":
        return [Step("doc", "draft_document", {"title": p.text, "body": selected})]
    return []


def order(steps: list[Step]) -> list[list[Step]]:
    """Kahn's algorithm. Raises on unknown dependencies or cycles."""
    done: set[str] = set()
    remaining = list(steps)
    groups: list[list[Step]] = []
    while remaining:
        ready = [s for s in remaining if all(d in done for d in s.depends_on)]
        if not ready:
            raise ValueError("unknown dependency or cycle in plan")
        groups.append(ready)
        done.update(s.id for s in ready)
        remaining = [s for s in remaining if s.id not in done]
    return groups
