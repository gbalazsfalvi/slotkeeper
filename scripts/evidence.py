"""Check the evidence without launching Docker or trusting the generated charts."""

import argparse
import hashlib
import itertools
import json
import math
import statistics
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "docs/distributed"


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def completed(record):
    check(record.get("status") == "PASS", "Only completed runs can supply measurements")
    return record


def verify_soak(run):
    check(run["elapsed"] >= 3600 and len(run["minutes"]) == 60, "Incomplete hour")
    for minute, sample in enumerate(run["minutes"], 1):
        check(sample["total"] == run["baseline"] + 300 * minute, "Missing minute data")
    check(run["total"] == run["baseline"] + 18000, "Missing final event")


def verify_ranking(report):
    frozen = OUT.parents[1] / "application/src/main/resources/daily-ecdf.json"
    calibration = json.loads(frozen.read_text(encoding="utf-8"))
    check(
        calibration["weights"] == report["weights"]["hybrid"] == [3, 0, 17]
        and report["weights"]["no_fuzzy"] == calibration["weights"],
        "Calibration drift",
    )
    check(
        report["training"] == 6000 and report["calibration"] == 20000, "Calibration split changed"
    )
    negatives = report["calibration"] - 5 * (1 + 10 + 50 + 100)
    check(
        len(calibration["reference"]) == 3
        and all(
            len(values) == negatives and values == sorted(values)
            for values in calibration["reference"]
        ),
        "Unexpected reference distribution",
    )
    expected = set(itertools.product(range(4100, 4120), (1, 10, 50, 100), (5, 10, 20, 50)))
    check(
        report["cases"] == 1040000 and report["days"] == 13 and report["members"] == 1000,
        "Unexpected evaluation scope",
    )
    check(
        len(report["seeds"]) == len(expected)
        and {(s["seed"], s["positives"], s["k"]) for s in report["seeds"]} == expected,
        "Incomplete paired design",
    )
    check(
        len(report["summary"]) == 16
        and {(s["positives"], s["k"]) for s in report["summary"]}
        == {(p, k) for _, p, k in expected},
        "Missing comparison",
    )
    models = {
        "rules",
        "fuzzy",
        "forest",
        "hybrid",
        "no_rules",
        "no_fuzzy",
        "no_forest",
        "forest_cdf",
    }
    for row in report["summary"]:
        n, k = row["positives"], row["k"]
        seeds = [s["models"] for s in report["seeds"] if s["positives"] == n and s["k"] == k]
        check(
            set(row["models"]) == models and all(set(s) == models for s in seeds),
            "Missing baseline",
        )
        check(
            all(s["hybrid"] == s["no_fuzzy"] for s in seeds),
            "Zero weight ablation changed rankings",
        )
        for model in models:
            x = row["models"][model]
            for seed in seeds:
                sample = seed[model]
                check(
                    sample["reviews"] == 13 * k
                    and math.isclose(sample["precision"], sample["hits"] / (13 * k))
                    and math.isclose(sample["recall"], sample["hits"] / (13 * n)),
                    "Seed metrics disagree with counts",
                )
            counts = [s[model]["hits"] for s in seeds]
            check(all(0 <= c <= 13 * min(n, k) for c in counts), "Impossible hits")
            check(math.isclose(x["precision"], sum(counts) / (20 * 13 * k)), "Precision mismatch")
            check(math.isclose(x["recall"], sum(counts) / (20 * 13 * n)), "Recall mismatch")
            check(
                math.isclose(x["ndcg"], statistics.mean(s[model]["ndcg"] for s in seeds)),
                "NDCG mismatch",
            )
            delta, low, high = x["paired_hybrid_delta"]
            check(-1 <= low <= high <= 1, "Invalid paired interval")
            check(
                math.isclose(
                    delta, row["models"]["hybrid"]["precision"] - x["precision"], abs_tol=1e-12
                ),
                "Paired comparison mismatch",
            )


def verify_signed(run, control=False):
    check(run["mode"] == ("control" if control else "signed"), "Mismatched experiment")
    check(
        (run["api_cpu"], run["worker_cpu"], run["tiered_stop_at_level"]) == (1, 1.5, 1),
        "Changed CPU or compiler settings",
    )
    trials = run["trials"]
    variants = [(1, 0), (1, 1), (2, 2), (2, 3)]
    if control:
        variants = variants[2:]
    order = [
        (repeat, *cfg)
        for repeat in range(1, 6)
        for cfg in (variants if repeat % 2 else list(reversed(variants)))
    ]
    check(
        [(t["repeat"], t["apis"], t["workers"]) for t in trials] == order,
        "Unbalanced execution order",
    )
    for trial in trials:
        check(
            len(trial["samples"]) == 6 and len(trial["warmup"]) == (6 if control else 3),
            "Missing signed timings",
        )
        check(
            all(math.isfinite(x) and x > 0 for x in trial["samples"] + trial["warmup"]),
            "Invalid measurement",
        )
        check(statistics.median(trial["samples"]) == trial["median_ms"], "Wrong trial median")
    totals = (120, 60, 240) if control else (180, 120, 360)
    check((run["signed"], run["timed"], run["events"]) == totals, "Wrong signed totals")


def verify_bursts(run):
    check([b["size"] for b in run["bursts"]] == [10000, 100000, 1000000], "Missing volume")
    documents = run["baseline"]
    for burst in run["bursts"]:
        documents += burst["size"]
        check(burst["matched_documents"] == documents, "Wrong audit count")
        samples = burst["samples"]
        check(all(len(s) == 6 and s[-1] == 0 for s in samples), "Invalid point or failed document")
        check(
            samples
            and all(
                math.isfinite(s[0])
                and s[0] >= 0
                and all(type(x) is int and 0 <= x <= documents for x in s[1:])
                for s in samples
            ),
            "Invalid sample",
        )
        check(all(a[0] < b[0] for a, b in itertools.pairwise(samples)), "Invalid sampling order")
        check(burst["insertion_s"] > 0 and burst["drain_s"] > 0, "Invalid duration")
        # Timings are rounded to the nearest millisecond, rates to two decimals.
        check(
            burst["size"] / (burst["drain_s"] + 0.0005) - 0.005
            <= burst["events_per_second"]
            <= burst["size"] / (burst["drain_s"] - 0.0005) + 0.005,
            "Wrong throughput",
        )
        check(samples[-1][1:] == [0] * 5, "Unfinished burst")
        check(math.isclose(burst["drain_s"], samples[-1][0], abs_tol=0.006), "Wrong drain time")


def main():
    def read(name):
        return json.loads((OUT / (name + ".json")).read_text(encoding="utf-8"))

    verify_ranking(read("ranking"))
    verify_soak(completed(read("soak")))
    verify_signed(completed(read("signed")))
    verify_signed(completed(read("control")), control=True)
    verify_bursts(completed(read("volume")))
    fault = completed(read("resilience"))
    check(
        fault["partial_bulk"] == {"isolated": 1, "siblings": 999, "recovered": 1},
        "Bulk recovery mismatch",
    )
    check(
        fault["matched_documents"] == 14569 and fault["immutable_evidence"] == "PASS",
        "Unverified source",
    )
    check(
        all(
            fault[k] == "PASS"
            for k in (
                "alias_swap",
                "late_24h",
                "forest_timeout",
                "review_race",
                "kafka_outage",
                "elasticsearch_outage",
                "forest_outage",
                "signed_receipts",
                "replay",
                "scoping",
            )
        ),
        "Recovery missing",
    )
    check(
        (fault["prometheus_targets"], fault["grafana_panels"], fault["quarantined_pointers"])
        == (5, 8, 1),
        "Telemetry or quarantine mismatch",
    )
    verification = completed(read("verification"))
    check(
        verification["budgets"] == [5, 10, 20, 50]
        and verification["matched_documents"] == verification["baseline"] == 560
        and all(verification[k] == "PASS" for k in ("browser", "comparison", "scoping")),
        "Missing browser contract",
    )
    check(
        all(item["status"] in {"ERROR", "FAIL", "INCOMPLETE"} for item in read("attempts")),
        "Mixed outcomes",
    )
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--write-manifest",
        action="store_true",
        help="Replace the manifest after intentional changes",
    )
    options = parser.parse_args()
    lines = []
    for path in sorted(OUT.glob("*")):
        if path.suffix in {".json", ".png", ".html", ".pdf"}:
            lines.append(f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.name}\n")
    for asset in (
        "comparison.png",
        "mobile.png",
        "delivery.png",
        "scaling.html",
        "scaling.pdf",
        "ranking.html",
        "ranking.pdf",
    ):
        check((OUT / asset).stat().st_size > 0, "Missing asset")
    manifest = OUT / "SHA256SUMS"
    expected = "".join(lines)
    if options.write_manifest:
        manifest.write_text(expected, encoding="ascii", newline="\n")
    check(manifest.read_text(encoding="ascii") == expected, "Evidence differs from SHA256SUMS")
    print(f"Verified the study observations and {len(lines)} file hashes.")


if __name__ == "__main__":
    main()
