"""Tool adapter contract: input schema, scopes, idempotency, verification and rollback."""

from dataclasses import dataclass
from typing import Callable


@dataclass(frozen=True)
class ToolSpec:
    name: str
    description: str
    required: tuple[str, ...]
    scopes: tuple[str, ...]
    execute: Callable[[dict], dict]
    verify: Callable[[dict, dict], bool]
    idempotent: bool = True
    rollback: Callable[[dict, dict], None] | None = None


class ToolRegistry:
    def __init__(self) -> None:
        self._tools: dict[str, ToolSpec] = {}

    def register(self, spec: ToolSpec) -> None:
        self._tools[spec.name] = spec

    def __contains__(self, name: str) -> bool:
        return name in self._tools

    def get(self, name: str) -> ToolSpec:
        return self._tools[name]

    def validate(self, name: str, params: dict) -> None:
        missing = [field for field in self.get(name).required if params.get(field) in (None, "")]
        if missing:
            raise ValueError(", ".join(missing))
