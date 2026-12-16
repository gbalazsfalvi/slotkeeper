"""Offline checks for the study evidence boundaries."""

import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import evidence


class EvidenceTest(unittest.TestCase):
    def test_interrupted_runs_cannot_supply_a_chart(self):
        for status in ("ERROR", "FAIL", "INCOMPLETE"):
            with self.assertRaises(ValueError):
                evidence.completed({"status": status})

    def test_soak_needs_sixty_real_minutes_and_complete_counts(self):
        sample = dict(
            elapsed=3600,
            minutes=[{"total": 160 + 300 * i} for i in range(1, 61)],
            baseline=160,
            total=18160,
        )
        evidence.verify_soak(sample)
        for key, value in (
            ("elapsed", 3599),
            ("minutes", sample["minutes"][:-1]),
            ("total", 18159),
        ):
            with self.assertRaises(ValueError):
                evidence.verify_soak(sample | {key: value})

    def test_control_cannot_reuse_primary_timings_or_omit_an_arm(self):
        import json

        primary = json.loads((evidence.OUT / "signed.json").read_text())
        evidence.verify_signed(primary)
        with self.assertRaises(ValueError):
            evidence.verify_signed(primary, control=True)
        control = dict(
            primary,
            mode="control",
            timed=60,
            signed=120,
            events=240,
            trials=[dict(t, warmup=t["warmup"] * 2) for t in primary["trials"] if t["apis"] == 2],
        )
        evidence.verify_signed(control, control=True)
        control["trials"][0]["warmup"].pop()
        with self.assertRaises(ValueError):
            evidence.verify_signed(control, control=True)

    def test_failed_or_non_monotonic_burst_is_rejected(self):
        run = dict(baseline=160, bursts=[])
        count = 160
        for size in (10000, 100000, 1000000):
            count += size
            run["bursts"].append(
                dict(
                    size=size,
                    insertion_s=1,
                    matched_documents=count,
                    drain_s=2,
                    events_per_second=size / 2,
                    samples=[[1, 1, 1, 0, 0, 0], [2, 0, 0, 0, 0, 0]],
                )
            )
        evidence.verify_bursts(run)
        point = run["bursts"][-1]["samples"][0]
        point[0] = 3
        with self.assertRaises(ValueError):
            evidence.verify_bursts(run)
        point[0] = 1
        point[-1] = 1
        with self.assertRaises(ValueError):
            evidence.verify_bursts(run)

    def test_displayed_weights_match_the_research_fit(self):
        import json

        report = json.loads((evidence.OUT / "ranking.json").read_text())
        report["weights"]["hybrid"] = [20, 0, 0]
        with self.assertRaises(ValueError):
            evidence.verify_ranking(report)

    def test_invalid_per_seed_counts_cannot_hide_behind_summary(self):
        import json

        report = json.loads((evidence.OUT / "ranking.json").read_text())
        report["seeds"][0]["models"]["forest"]["reviews"] -= 1
        with self.assertRaises(ValueError):
            evidence.verify_ranking(report)

    def test_seed_population_is_paired(self):
        import json

        report = json.loads((evidence.OUT / "ranking.json").read_text())
        evidence.verify_ranking(report)
        report["seeds"][1] = report["seeds"][0]
        with self.assertRaises(ValueError):
            evidence.verify_ranking(report)
