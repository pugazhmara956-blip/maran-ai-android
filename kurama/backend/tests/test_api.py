import unittest

from cryptography.fernet import Fernet
from fastapi.testclient import TestClient

from kurama.agent import Agent
from kurama.api import create_app
from kurama.audit import AuditLog
from kurama.integrations import Services, build_registry
from kurama.memory import MemoryStore

BIRTHDAY = "Nethra ku birthday wish anuppu, naalaikku morning 8 manikku reminder podu"


class ApiTests(unittest.TestCase):
    def setUp(self):
        memory = MemoryStore(":memory:", fernet_key=Fernet.generate_key())
        agent = Agent(build_registry(Services()), AuditLog(), memory)
        self.client = TestClient(create_app(agent, memory, token="t0k"))
        self.auth = {"Authorization": "Bearer t0k"}

    def test_token_required(self):
        self.assertEqual(self.client.post("/chat", json={"text": "hi"}).status_code, 401)

    def test_chat_then_approve(self):
        r = self.client.post("/chat", json={"text": BIRTHDAY}, headers=self.auth).json()
        self.assertEqual(r["status"], "awaiting_approval")
        done = self.client.post(f"/plans/{r['plan_id']}/approve", headers=self.auth).json()
        self.assertEqual(done["status"], "done")

    def test_memory_save_list_forget(self):
        self.client.post("/memory", json={"key": "fav", "value": "mango"}, headers=self.auth)
        self.assertEqual(self.client.get("/memory", headers=self.auth).json()[0]["value"], "mango")
        self.assertTrue(self.client.delete("/memory/fav", headers=self.auth).json()["removed"])


if __name__ == "__main__":
    unittest.main()
