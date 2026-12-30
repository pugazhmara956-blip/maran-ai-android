"""Action policy: risk classes and approval rules. Unknown actions are denied by default."""

from dataclasses import dataclass


@dataclass(frozen=True)
class Rule:
    risk: str       # low | medium | high | forbidden
    approval: str   # none | required | if_ambiguous | never


RULES = {
    "summarize_selected": Rule("low", "none"),
    "draft_message": Rule("low", "none"),
    "draft_document": Rule("low", "none"),
    "create_reminder": Rule("low", "if_ambiguous"),
    "create_calendar_event": Rule("medium", "required"),
    "share_external": Rule("medium", "required"),
    "send_message": Rule("high", "required"),
    "send_email": Rule("high", "required"),
    "delete_file": Rule("high", "required"),
    "purchase": Rule("forbidden", "never"),
}


@dataclass(frozen=True)
class Decision:
    allowed: bool
    needs_approval: bool
    reason: str = ""


def evaluate(action: str, params: dict) -> Decision:
    rule = RULES.get(action)
    if rule is None:
        return Decision(False, False, "unknown action")
    if rule.approval == "never":
        return Decision(False, False, "never executed autonomously")
    if rule.approval == "required":
        return Decision(True, True, "explicit approval needed")
    if rule.approval == "if_ambiguous":
        ambiguous = not params.get("date") or not params.get("time")
        return Decision(True, ambiguous, "date/time unclear" if ambiguous else "")
    return Decision(True, False)
