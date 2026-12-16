"""Check which receiver is exercised before the six measured holds."""

import sys
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))


class WarmupTest(unittest.TestCase):
    def test_control_directly_exercises_each_receiver(self):
        calls = []

        class Member:
            spaces = {"Harbor Works": "test"}

            def __init__(self, user):
                self.user = user

            def request(self, path, *args):
                if path.endswith("/rooms"):
                    return {"items": [{"id": "test"}]}
                if "/availability?" in path:
                    return {"slots": [{"availability": "AVAILABLE", "startAt": "example"}]}
                if path.endswith("/holds"):
                    calls.append((self.user, self.base))
                    return {"id": "test", "replayed": False}

        with patch.dict(
            sys.modules,
            intelligence=SimpleNamespace(
                compose=None, sql=None, wait_for=None, Session=Member, require=self.assertTrue
            ),
        ):
            import importlib.util

            spec = importlib.util.spec_from_file_location(
                "workload", Path(__file__).resolve().parents[1] / "signed.py"
            )
            workload = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(workload)
            sample = workload.trial(1, "gateway", ("first", "second"))
            self.assertEqual(6, len(sample["warmup"]))
            self.assertEqual(6, len(sample["samples"]))
            self.assertEqual(
                calls,
                [
                    ("write-" + str(i + 4), target)
                    for i, target in enumerate(["first", "second", "gateway", "gateway"])
                    for _ in range(3)
                ],
            )
            calls.clear()
            sample = workload.trial(1, "gateway")
            self.assertEqual(3, len(sample["warmup"]))
            self.assertEqual(6, len(sample["samples"]))
            self.assertEqual(
                [("write-" + str(i), "gateway") for i in range(3, 6) for _ in range(3)], calls
            )
