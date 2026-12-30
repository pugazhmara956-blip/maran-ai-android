"""Cross-device sync gateway: per-device queue, idempotent applies, pause and revoke.

In-memory for now. A multi-process deployment needs a shared store (PostgreSQL or Redis) and real locks.
"""

from dataclasses import dataclass, field


@dataclass
class Device:
    device_id: str
    status: str = "active"  # active | paused | revoked
    queue: list[dict] = field(default_factory=list)


class SyncGateway:
    def __init__(self) -> None:
        self.devices: dict[str, Device] = {}
        self.state: dict[str, dict] = {}  # task_id -> latest applied payload
        self._applied: set[str] = set()   # idempotency keys already applied

    def register(self, device_id: str) -> None:
        self.devices[device_id] = Device(device_id)

    def pause(self, device_id: str) -> None:
        self._get(device_id).status = "paused"

    def resume(self, device_id: str) -> dict:
        dev = self._get(device_id)
        if dev.status == "revoked":
            raise PermissionError("device revoked")
        dev.status = "active"
        return self.drain(device_id)

    def revoke(self, device_id: str) -> None:
        dev = self._get(device_id)
        dev.status = "revoked"
        dev.queue.clear()

    def push(self, device_id: str, task_id: str, payload: dict, idempotency_key: str) -> dict:
        dev = self._get(device_id)
        if dev.status == "revoked":
            raise PermissionError("device revoked")
        dev.queue.append({"task_id": task_id, "payload": payload, "key": idempotency_key})
        return self.drain(device_id)

    def drain(self, device_id: str) -> dict:
        dev = self._get(device_id)
        if dev.status != "active":
            return {"applied": 0, "status": dev.status, "pending": len(dev.queue)}
        applied = 0
        while dev.queue:
            item = dev.queue.pop(0)
            if item["key"] not in self._applied:
                self.state[item["task_id"]] = item["payload"]
                self._applied.add(item["key"])
                applied += 1
        return {"applied": applied, "status": "active", "pending": 0}

    def _get(self, device_id: str) -> Device:
        if device_id not in self.devices:
            raise PermissionError("unknown device")
        return self.devices[device_id]
