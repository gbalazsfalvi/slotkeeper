"""Check the published numbers against complete local booking-event receipts."""

import json
import statistics
import unittest
from pathlib import Path


class BookingEvidenceTest(unittest.TestCase):
    def test_delivery_and_transport_observations(self):
        folder = Path(__file__).resolve().parents[2] / "docs" / "booking-events"
        guide = (folder / "README.md").read_text(encoding="utf-8")
        for filename in ("individual.json", "batched.json"):
            with self.subTest(filename=filename):
                run = json.loads((folder / filename).read_text(encoding="utf-8"))
                self.assertEqual("events-verify", run["mode"])
                self.assertEqual("PASS", run["status"])
                self.assertEqual("FULL_TRANSITIVE", run["compatibility"])
                self.assertIs(True, run["breaking_change_rejected"])
                for key in ("schema", "search_during_risk_failure", "redrive", "correlation"):
                    self.assertEqual("PASS", run[key])
                self.assertEqual(3, run["risk_recovered_attempt"])
                self.assertEqual(4, run["risk_exhausted_attempts"])
                self.assertEqual(2, run["sanitized_dead_letters"])
                rows = run["comparison"]
                self.assertEqual(
                    ["v1", "v2", "v2", "v1", "v1", "v2"], [row["transport"] for row in rows]
                )
                for row in rows:
                    self.assertEqual(250, row["count"])
                    self.assertTrue(
                        0
                        <= row["handoff_p50_ms"]
                        <= row["handoff_p95_ms"]
                        <= row["last_index_and_assess_ms"]
                    )
                self.assertEqual(run["baseline"] + 2 + 1500, run["matched_documents"])
                for mode in ("v1", "v2"):
                    median = statistics.median(
                        row["handoff_p95_ms"] for row in rows if row["transport"] == mode
                    )
                    self.assertIn(f"{median:.2f} ms", guide)
