"""Reproducible, synthetic member episodes. Only Java computes model inputs."""
import json
import random
import subprocess
import sys
import time
from http.server import BaseHTTPRequestHandler, HTTPServer
from pathlib import Path

import numpy as np
from sklearn.ensemble import IsolationForest
from sklearn.metrics import average_precision_score

# Intent precedes observations. Overlapping ranges deliberately create ambiguous cases.
# Parameters: hold count range, expiry/cancellation/repeat probabilities, contention.
NORMAL = {
    "routine": (1, 4, .08, .10, .05, 2),
    "competition": (2, 6, .18, .16, .25, 16),
    "changed_plans": (2, 7, .12, .55, .28, 4),
    "interrupted": (1, 6, .64, .12, .16, 2),
}
POSITIVE = {
    "recurring": (4, 14, .57, .33, .72, 5),
    "churn": (3, 12, .16, .68, .47, 8),
    "held_out_slow": (3, 6, .50, .33, .64, 1),
}
SCENARIOS = NORMAL | POSITIVE
JAR = Path(__file__).with_name("analytics.jar")
if not JAR.exists():
    JAR = Path(__file__).resolve().parents[1] / "analytics/build/libs/analytics-0.1.0.jar"
VERSION = "if-v2-seed-721"


def episode(rng, scenario):
    """Sequential holds, four confirmations per slot day, no overlapping approval bursts."""
    lo, hi, abandon, cancel, repeat, contention = SCENARIOS[scenario]
    size = rng.randint(lo, hi)
    result, available = [], []
    confirmed = 0
    # Randomly distribute slack before, between and after holds. A 201s floor
    # keeps every fourth approval outside the preceding 600-second budget.
    offsets = sorted(rng.sample(range(3460 - 201*(size-1)), size))
    for i in range(size):
        t = 10 + 201*i + offsets[i]
        if available and rng.random() < repeat:
            slot = rng.choice(available)
        else:
            slot = i
        room = slot % 3
        result.append(f"{t},HOLD_CREATED,{i},{room},{slot},1")
        outcome = rng.random()
        if outcome < abandon:
            kind, delay = "EXPIRED", 120
        elif outcome < abandon + cancel or confirmed == 4:
            kind, delay = "CANCELLED", rng.randint(8, 118)
        else:
            kind, delay = "CONFIRMED", rng.randint(4, 90)
            confirmed += 1
        if slot in available:
            available.remove(slot)
        if kind != "CONFIRMED":
            available.append(slot)
        result.append(f"{t+delay},{kind},{i},{room},{slot},1")
    # Independent prior attempts under the workspace's mutation limit.
    rejected = rng.randint(0, contention)
    # Exhaust remaining issuer capacity with conflicts before any budget rejection.
    recent = sum(int(e.split(",")[0]) > 2999 for e in result if "HOLD_CREATED" in e)
    conflicts = min(rejected, 3-recent)
    if conflicts:
        result.append(f"3599,SLOT_UNAVAILABLE,-,-,-,{conflicts}")
    if rejected > conflicts:
        result.append(f"3599,ADMISSION_LIMITED,-,-,-,{rejected-conflicts}")
    return " ".join(result)


def snapshots(streams, final=False):
    data = subprocess.run(
        ["java", "-Xmx192m", "-cp", str(JAR),
         "io.github.gbalazsfalvi.slotkeeper.analytics.Batch"] + (["final"] if final else []),
        input=("\n".join(streams)+"\n").encode(), stdout=subprocess.PIPE,
        check=True, timeout=180)
    return np.fromstring(data.stdout.replace(b"\n", b","), sep=",").reshape(len(streams), 1 if final else 6, 14)


def population(seed, n, training=False, calibration=False):
    rng = random.Random(seed)
    normal, positive = list(NORMAL), list(POSITIVE)
    if calibration:
        positive = positive[:-1]
    names = [rng.choice(normal if training or rng.random() < .9 else positive) for _ in range(n)]
    return np.array(names), snapshots([episode(rng, name) for name in names])


def threshold(negative):
    """Keep empirical FPR <= 1%, including ties at the boundary."""
    return float(np.nextafter(np.sort(negative)[-1-len(negative)//100], np.inf))


def fit():
    _, train = population(721, 6000, training=True)
    x = train[:, -1, :9]
    model = IsolationForest(n_estimators=100, random_state=721, n_jobs=1).fit(x)
    return model, np.median(x, axis=0).tolist()


def score(model, x):
    # Reverse sklearn's normality direction. The scale is not a probability.
    return -100 * model.score_samples(x)


def serve(model, reference):
    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass

        def do_POST(self):
            try:
                size = int(self.headers["Content-Length"])
                batch = self.path == "/batch"
                if self.path not in ("/score","/batch") or not 1 <= size <= 65536:
                    raise ValueError()
                raw = json.loads(self.rfile.read(size))
                x = np.asarray(raw if batch else [raw], dtype=float)
                if x.ndim != 2 or not 1 <= len(x) <= 128 or x.shape[1] != 9 or not np.isfinite(x).all():
                    raise ValueError()
                rows = [dict(score=value, median=reference, version=VERSION) for value in score(model, x)]
                result = json.dumps(rows if batch else rows[0]).encode()
            except (TypeError, ValueError, OverflowError):
                self.send_error(400)
                return
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(result)))
            self.end_headers()
            self.wfile.write(result)

    print("Serving", VERSION)
    HTTPServer(("0.0.0.0", 8090), Handler).serve_forever()


def scores(model, sample):
    x = sample[:, :, :9].reshape(-1, 9)
    return dict(rules=sample[:, :, 9], fuzzy=sample[:, :, 10],
                forest=score(model, x).reshape(-1, 6))


def metrics(labels, values, cut):
    actual = np.isin(labels, list(POSITIVE))
    last = values[:, -1]
    hit = last >= cut
    tp, fp = int(sum(actual & hit)), int(sum(~actual & hit))
    seen = (values >= cut) & actual[:, None]
    delays = 10 * (1 + seen[seen.any(axis=1)].argmax(axis=1))
    return dict(tp=tp, fp=fp, positive=int(actual.sum()), negative=int((~actual).sum()),
                precision=tp/(tp+fp) if tp+fp else None, recall=float(tp/actual.sum()),
                fpr=float(fp/(~actual).sum()), ap=float(average_precision_score(actual, last)),
                first_hit_minutes=float(np.median(delays)) if len(delays) else None,
                detected_by_any_checkpoint=len(delays),
                by_scenario={s: [int(sum(hit & (labels == s))), int(sum(labels == s))]
                             for s in SCENARIOS})


def intervals(rows):
    rng = np.random.default_rng(20261216)
    result = {}
    for key in ("precision", "recall", "fpr", "ap", "first_hit_minutes"):
        data = np.array([r[key] for r in rows], dtype=float)
        if not np.isfinite(data).all():
            result[key] = None
            continue
        means = rng.choice(data, (5000, len(data))).mean(axis=1)
        result[key] = [float(data.mean()), *np.quantile(means, [.025, .975]).tolist()]
    return result


def benchmark(model):
    import resource
    names, cal = population(1721, 10000, calibration=True)
    normal = np.isin(names, list(NORMAL))
    cuts = {k: threshold(v[normal, -1]) for k, v in scores(model, cal).items()}
    report = dict(version=VERSION, cutoffs=cuts, cohorts=[], status="INCOMPLETE")
    costs = []
    for seed in range(3000, 3010):
        names, windows = population(seed, 10000)
        results = scores(model, windows)
        row = {k: metrics(names, v, cuts[k]) for k, v in results.items()}
        row["seed"] = seed
        row["exploratory_70"] = metrics(names, results["rules"], 70)
        report["cohorts"].append(row)
        costs.append(windows[:, -1, 11:])
        print("Completed cohort", seed, file=sys.stderr)
    report["mean_ci95"] = {k: intervals([row[k] for row in report["cohorts"]])
                           for k in (*cuts, "exploratory_70")}
    latency = []
    cpu = time.process_time_ns()
    for x in windows[:500, -1, :9]:
        start = time.perf_counter_ns()
        score(model, x[None, :])
        latency.append(time.perf_counter_ns()-start)
    cost = np.concatenate(costs)
    report["cost"] = dict(forest_mean_cpu_ns=(time.process_time_ns()-cpu)/len(latency),
                          forest_p95_ns=float(np.percentile(latency, 95)),
                          rules_p95_ns=float(np.percentile(cost[:, 0], 95)),
                          fuzzy_p95_ns=float(np.percentile(cost[:, 1], 95)),
                          java_pair_mean_cpu_ns=float(cost[:, 2].mean()),
                          python_peak_kib=resource.getrusage(resource.RUSAGE_SELF).ru_maxrss,
                          java_child_peak_kib=resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss)
    report["status"] = "COMPLETE"
    print(json.dumps(report, indent=2, allow_nan=False))


if __name__ == "__main__":
    if sys.argv[1:] == ["test"]:
        import unittest
        unittest.main(module="test_experiment", argv=["test"])
    elif sys.argv[1:] == ["benchmark"]:
        benchmark(fit()[0])
    elif len(sys.argv) == 1:
        serve(*fit())
    else:
        raise SystemExit("Expected test, benchmark or no arguments.")
