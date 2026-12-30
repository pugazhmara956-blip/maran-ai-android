"""Tanglish input normalization, intent parsing and Tanglish reply templates."""

import re
from dataclasses import dataclass
from datetime import datetime, timedelta

# Tanglish word -> English token the parser understands.
TANGLISH = {
    "naalaikku": "tomorrow", "naalaiku": "tomorrow", "naale": "tomorrow",
    "innaiku": "today", "innaikku": "today",
    "manikku": "oclock", "mani": "oclock",
    "kaalai": "morning", "kaalaila": "morning", "maalai": "evening", "raathri": "night",
    "podu": "set", "anuppu": "send", "azhi": "delete", "vaanga": "buy",
    "ninaivupadu": "reminder", "pirantha": "birthday", "vaazhthu": "wish",
    "ku": "to", "kku": "to",
}

STOP_WORDS = {
    "send", "message", "remind", "reminder", "set", "wish", "birthday", "tomorrow", "today",
    "morning", "afternoon", "evening", "night", "delete", "summarize", "buy",
}
PERIODS = ("morning", "afternoon", "evening", "night")
TIME_RE = re.compile(r"(?<![\d:/-])(?:(\d{1,2}):(\d{2})|(\d{1,2})\s*(am|pm|oclock))(?![\d:-])")
PATH_RE = re.compile(r"((?:[A-Za-z]:\\|/)\S+)")

# Checked in order; the first keyword hit wins.
INTENTS = [
    ("purchase", {"buy", "order", "pay", "payment"}),
    ("delete_file", {"delete", "remove"}),
    ("create_reminder", {"reminder", "remind"}),
    ("send_message", {"send", "message"}),
    ("document", {"document", "doc", "report"}),
    ("summarize", {"summarize", "summary"}),
]

REPLIES = {
    "reminder_set": "Reminder set panniten: {when}. Notify panren.",
    "duplicate": "Idha reminder already irukku, thirumba add panala.",
    "draft_ready": "Draft ready:\n\n{text}",
    "composer_ready": "WhatsApp composer open panniten. Check panni neenga 'send' pannunga.",
    "confirm_generic": "Confirm pannunga: {what}.",
    "missing_info": "Innum konjam details venum: {what}.",
    "blocked": "Idha autonomous-aa panna maaten (payment/purchase). Neenga manually pannunga.",
    "failed": "Oops, edho thappu aayiduchu. Thirumba try pannunga.",
    "done": "Mudinjadhu.",
    "unknown": "Puriyala. Konjam clear-aa sollunga.",
    "nothing_pending": "Approve panna onnum illa.",
    "rejected": "Sari, cancel panniten.",
    "remember_format": "Ippadi sollunga: remember <key>: <value>",
    "remembered": "Gnabagam vechukiten: {key}.",
    "chat_unavailable": "AI provider innum connect aagala.",
}


@dataclass(frozen=True)
class Parsed:
    intent: str
    text: str
    date: str | None = None
    time: str | None = None
    recipient: str | None = None
    path: str | None = None
    wants_send: bool = False


def reply(template: str, /, **values: str) -> str:
    return REPLIES[template].format(**values)


def normalize(text: str) -> str:
    tokens = re.findall(r"[a-z0-9:-]+", text.lower())
    return " ".join(TANGLISH.get(token, token) for token in tokens)


def parse_date(norm: str, now: datetime) -> str | None:
    if "tomorrow" in norm.split():
        return (now + timedelta(days=1)).date().isoformat()
    if "today" in norm.split():
        return now.date().isoformat()
    match = re.search(r"\b(\d{4}-\d{2}-\d{2})\b", norm)
    return match[1] if match else None


def parse_time(norm: str) -> str | None:
    match = TIME_RE.search(norm)
    if not match:
        return None
    if match[1] is not None:
        hour, minute, suffix = int(match[1]), int(match[2]), None
    else:
        hour, minute, suffix = int(match[3]), 0, match[4]
    if hour > 23 or minute > 59:
        return None
    period = next((p for p in PERIODS if p in norm.split()), None)
    if suffix == "pm" or (period in ("afternoon", "evening", "night") and hour < 12):
        hour = hour + 12 if hour < 12 else hour
    elif suffix == "am" or period == "morning":
        hour = 0 if hour == 12 else hour
    elif hour <= 12:
        return None  # bare hour with no am/pm or period: ambiguous, ask the user
    return f"{hour:02d}:{minute:02d}"


def find_recipient(norm: str) -> str | None:
    candidates = re.findall(r"\b([a-z]+)(?= to\b)", norm) + re.findall(r"\bto ([a-z]+)", norm)
    return next((c.title() for c in candidates if c not in STOP_WORDS), None)


def parse(text: str, now: datetime | None = None) -> Parsed:
    now = now or datetime.now()
    norm = normalize(text)
    words = set(norm.split())
    if "birthday" in words:
        intent = "birthday_plan"
    else:
        intent = next((name for name, keywords in INTENTS if words & keywords), "chat")
    path = PATH_RE.search(text)
    return Parsed(
        intent=intent,
        text=text,
        date=parse_date(norm, now),
        time=parse_time(norm),
        recipient=find_recipient(norm),
        path=path[1] if path else None,
        wants_send="send" in words,
    )
