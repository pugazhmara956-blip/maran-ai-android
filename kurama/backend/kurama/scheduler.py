"""Scheduled workflows with bounded retries and a status view for monitoring (Phase 6)."""

import time
from dataclasses import dataclass
from typing import Callable


@dataclass
class Job:
    name: str
    run_at: float
    action: Callable[[], None]
    max_attempts: int = 3
    attempts: int = 0
    status: str = "scheduled"  # scheduled | done | failed
    last_error: str | None = None


class Scheduler:
    def __init__(self, retry_delay: float = 60.0) -> None:
        self.jobs: list[Job] = []
        self.retry_delay = retry_delay

    def add(self, name: str, run_at: float, action: Callable[[], None], max_attempts: int = 3) -> Job:
        job = Job(name, run_at, action, max_attempts)
        self.jobs.append(job)
        return job

    def run_due(self, now: float | None = None) -> list[str]:
        now = time.time() if now is None else now
        ran = []
        for job in self.jobs:
            if job.status != "scheduled" or job.run_at > now:
                continue
            job.attempts += 1
            try:
                job.action()
                job.status = "done"
            except Exception as exc:
                job.last_error = str(exc) or type(exc).__name__
                if job.attempts >= job.max_attempts:
                    job.status = "failed"
                else:
                    job.run_at = now + self.retry_delay * job.attempts  # linear backoff
            ran.append(f"{job.name}:{job.status}")
        return ran

    def status(self) -> list[dict]:
        return [
            {"name": j.name, "status": j.status, "attempts": j.attempts, "last_error": j.last_error}
            for j in self.jobs
        ]
