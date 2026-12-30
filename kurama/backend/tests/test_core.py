import unittest
from datetime import datetime

from cryptography.fernet import Fernet

from kurama.agent import Agent
from kurama.audit import AuditLog
from kurama.executor import Executor
from kurama.integrations import Services, build_registry
from kurama.language import parse
from kurama.memory import ConsentRequired, MemoryStore
from kurama.planner import Step, order
from kurama.policy import evaluate
from kurama.scheduler import Scheduler
from kurama.sync import SyncGateway

NOW = datetime(2026, 12, 30, 22, 46)
DOC_EXAMPLE = "Naalaikku morning 8 manikku reminder podu."
BIRTHDAY = "Nethra ku birthday wish anuppu, naalaikku morning 8 manikku reminder podu"


def make_agent(svc: Services | None = None):
    svc = svc or Services()
    memory = MemoryStore(":memory:", fernet_key=Fernet.generate_key())
    return Agent(build_registry(svc), AuditLog(), memory), svc


class LanguageTests(unittest.TestCase):
    def test_doc_example_parses_to_reminder(self):
        p = parse(DOC_EXAMPLE, NOW)
        self.assertEqual((p.intent, p.date, p.time), ("create_reminder", "2026-12-31", "08:00"))

    def test_bare_hour_is_ambiguous(self):
        self.assertIsNone(parse("naalaikku 8 manikku reminder podu", NOW).time)

    def test_birthday_recipient_and_send_flag(self):
        p = parse(BIRTHDAY, NOW)
        self.assertEqual((p.intent, p.recipient, p.wants_send), ("birthday_plan", "Nethra", True))


class PolicyAndPlannerTests(unittest.TestCase):
    def test_unknown_action_denied(self):
        self.assertFalse(evaluate("format_disk", {}).allowed)

    def test_purchase_never_autonomous(self):
        self.assertFalse(evaluate("purchase", {}).allowed)

    def test_send_requires_approval(self):
        self.assertTrue(evaluate("send_message", {}).needs_approval)

    def test_order_groups_parallel_steps(self):
        groups = order([Step("a", "x"), Step("b", "x"), Step("c", "x", depends_on=("a", "b"))])
        self.assertEqual([[s.id for s in g] for g in groups], [["a", "b"], ["c"]])

    def test_cycle_is_rejected(self):
        with self.assertRaises(ValueError):
            order([Step("a", "x", depends_on=("b",)), Step("b", "x", depends_on=("a",))])


class AgentTests(unittest.TestCase):
    def test_doc_example_saves_reminder(self):
        agent, svc = make_agent()
        r = agent.handle(DOC_EXAMPLE, now=NOW)
        self.assertEqual(r.status, "done")
        self.assertEqual(svc.reminders, [{"title": "Reminder", "date": "2026-12-31", "time": "08:00"}])

    def test_missing_time_asks_instead_of_guessing(self):
        agent, svc = make_agent()
        r = agent.handle("naalaikku 8 manikku reminder podu", now=NOW)
        self.assertEqual(r.status, "needs_info")
        self.assertEqual(svc.reminders, [])

    def test_purchase_is_blocked(self):
        agent, _ = make_agent()
        self.assertEqual(agent.handle("Oru laptop vaanga", now=NOW).status, "blocked")

    def test_birthday_sends_only_after_approval(self):
        agent, svc = make_agent()
        r = agent.handle(BIRTHDAY, now=NOW)
        self.assertEqual(r.status, "awaiting_approval")
        self.assertEqual(len(svc.reminders), 1)
        self.assertEqual(svc.composer_payloads, [])

        approved = agent.approve(r.plan_id)
        self.assertEqual(approved.status, "done")
        self.assertEqual(len(svc.composer_payloads), 1)
        self.assertEqual(svc.composer_payloads[0]["recipient"], "Nethra")
        self.assertEqual(agent.approve(r.plan_id).status, "failed")  # nothing pending any more

    def test_rejected_plan_never_sends(self):
        agent, svc = make_agent()
        r = agent.handle(BIRTHDAY, now=NOW)
        agent.reject(r.plan_id)
        self.assertEqual(svc.composer_payloads, [])

    def test_duplicate_reminder_not_repeated(self):
        agent, svc = make_agent()
        agent.handle(DOC_EXAMPLE, now=NOW)
        r = agent.handle(DOC_EXAMPLE, now=NOW)
        self.assertEqual(len(svc.reminders), 1)
        self.assertEqual(r.status, "done")

    def test_remember_command_writes_memory(self):
        agent, _ = make_agent()
        self.assertEqual(agent.handle("remember favorite fruit: mango").status, "done")
        self.assertEqual(agent.memory.recall("favorite fruit"), "mango")


class ExecutorTests(unittest.TestCase):
    def test_rollback_when_later_step_fails(self):
        svc = Services()
        executor = Executor(build_registry(svc), AuditLog())
        steps = [
            Step("cal", "create_calendar_event", {"title": "x", "date": "2026-12-31", "time": "08:00"}),
            Step("mail", "send_email", {"to": "a@b.c", "subject": "s", "body": "b"}, ("cal",)),
        ]
        results = executor.run(steps, approved={"cal", "mail"})
        self.assertEqual(results["mail"]["status"], "failed")
        self.assertEqual(svc.calendar, [])  # the calendar event was rolled back


class MemoryTests(unittest.TestCase):
    def setUp(self):
        self.key = Fernet.generate_key()
        self.store = MemoryStore(":memory:", fernet_key=self.key)

    def test_consent_required(self):
        with self.assertRaises(ConsentRequired):
            self.store.remember("k", "v", user_confirmed=False)

    def test_encrypted_at_rest(self):
        self.store.remember("nickname", "Pugaz", user_confirmed=True)
        raw = self.store._db.execute("SELECT value FROM long_term").fetchone()[0]
        self.assertNotIn(b"Pugaz", raw)
        self.assertEqual(self.store.recall("nickname"), "Pugaz")

    def test_correct_and_forget(self):
        self.store.remember("city", "Madurai", user_confirmed=True)
        self.assertTrue(self.store.correct("city", "Chennai"))
        self.assertEqual(self.store.recall("city"), "Chennai")
        self.assertTrue(self.store.forget("city"))
        self.assertIsNone(self.store.recall("city"))

    def test_retention_purge(self):
        self.store.remember("old", "v", user_confirmed=True, now=0)
        self.assertEqual(self.store.purge_expired(now=40_000_000), 1)

    def test_short_term_expires(self):
        self.store.set_short("tmp", "x", ttl_seconds=10, now=0)
        self.assertEqual(self.store.get_short("tmp", now=5), "x")
        self.assertIsNone(self.store.get_short("tmp", now=20))

    def test_document_search(self):
        self.store.add_document("d1", "Birthday plan", "Nethra birthday on 12 Oct")
        self.store.add_document("d2", "Groceries", "milk eggs bread")
        self.assertEqual(self.store.search_documents("birthday nethra")[0]["doc_id"], "d1")


class SyncAndSchedulerTests(unittest.TestCase):
    def test_paused_device_queues_then_applies_once(self):
        gw = SyncGateway()
        gw.register("phone")
        gw.pause("phone")
        self.assertEqual(gw.push("phone", "t1", {"v": 1}, "k1")["applied"], 0)
        self.assertEqual(gw.resume("phone")["applied"], 1)
        self.assertEqual(gw.push("phone", "t1", {"v": 1}, "k1")["applied"], 0)  # same key: no double apply

    def test_revoked_device_rejected(self):
        gw = SyncGateway()
        gw.register("phone")
        gw.revoke("phone")
        with self.assertRaises(PermissionError):
            gw.push("phone", "t1", {}, "k1")

    def test_scheduler_retries_then_fails(self):
        def flaky():
            raise RuntimeError("down")

        sched = Scheduler(retry_delay=1)
        job = sched.add("sync", 0, flaky, max_attempts=2)
        sched.run_due(now=0)
        self.assertEqual(job.status, "scheduled")
        sched.run_due(now=1)
        self.assertEqual((job.status, job.last_error), ("failed", "down"))


if __name__ == "__main__":
    unittest.main()
