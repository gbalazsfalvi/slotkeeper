"""Frozen calibration and paired workspace-day review experiments.

No ground truth is transmitted to the product. IDs are sorted before ranking,
so stable ties do not use labels, model-specific randomness or arrival order.
"""

import json
import random
from pathlib import Path

import numpy as np
from experiment import NORMAL, POSITIVE, VERSION, episode, fit, score, snapshots

BUDGETS = (5, 10, 20, 50)
COUNTS = (1, 10, 50, 100)
SEEDS = range(4100, 4120)
MODELS = ("rules", "fuzzy", "forest")
OUT = Path(".local/ranking")


def calendar(seed, positives, days, calibration=False):
    """Stable members, weekly drift, repeated intent and an unseen test family."""
    rng = random.Random(seed)
    preferences = rng.choices(list(NORMAL), k=1000)
    previous = set()
    y = np.zeros((days, 1000), dtype=bool)
    scenarios = []
    for day in range(days):
        keep = set(rng.sample(sorted(previous), min(len(previous), (positives + 1) // 2)))
        chosen = keep.union(rng.sample(sorted(set(range(1000)) - keep), positives - len(keep)))
        y[day, list(chosen)] = True
        previous = chosen
        for member in range(1000):
            if member in chosen:
                name = rng.choice(list(POSITIVE)[: 2 if calibration else 3])
            elif not calibration and day >= 7 and rng.random() < 0.32:
                name = rng.choice(["competition", "changed_plans", "interrupted"])
            elif rng.random() < 0.7:
                name = preferences[member]
            else:
                name = rng.choice(list(NORMAL))
            scenarios.append(name)
    return y, scenarios


def observations(model, seed, positives, days, calibration=False):
    y, names = calendar(seed, positives, days, calibration)
    rng = random.Random(seed + 100000)
    x = snapshots([episode(rng, name) for name in names], final=True)[:, 0]
    values = np.column_stack((x[:, 9:11], score(model, x[:, :9])))
    return y, values.reshape(days, 1000, 3), np.array(names).reshape(y.shape)


def cdf(reference, values):
    return np.searchsorted(reference, values, side="right") / len(reference)


def percentiles(reference, raw):
    return np.stack([cdf(v, raw[:, :, i]) for i, v in enumerate(reference)], axis=2)


def order(scores):
    return np.argsort(-np.asarray(scores), axis=1, kind="stable")


def blend(p, w):
    # Identical left-to-right arithmetic in the JVM and in this benchmark.
    return (p[:, :, 0] * w[0] + p[:, :, 1] * w[1] + p[:, :, 2] * w[2]) / 20


def weights(p, y):
    """Use only the calibration days to select a simplex point, including each ablation."""
    grid = []
    for r in range(21):
        for f in range(21 - r):
            w = [r, f, 20 - r - f]
            chosen = order(blend(p, w))[:, :20]
            hits = int(np.take_along_axis(y, chosen, 1).sum())
            grid.append(((hits, w.count(0), r, f), w))
    return {
        name: max(row for row in grid if i == 3 or row[1][i] == 0)[1]
        for i, name in enumerate(("no_rules", "no_fuzzy", "no_forest", "hybrid"))
    }


def metrics(y, ranked, k):
    selected = np.take_along_axis(y, ranked[:, :k], axis=1)
    hits = int(selected.sum())
    discounts = 1 / np.log2(2 + np.arange(k))
    ideal = np.cumsum(discounts)[np.minimum(y.sum(axis=1), k) - 1]
    mask = np.zeros_like(y)
    np.put_along_axis(mask, ranked[:, :k], True, axis=1)
    found = mask & y
    ever = found.any(axis=0)
    delays = found.argmax(axis=0)[ever] - y.argmax(axis=0)[ever]
    return dict(
        precision=hits / selected.size,
        recall=hits / int(y.sum()),
        ndcg=float((selected @ discounts / ideal).mean()),
        unique=int(ever.sum()),
        undetected=int(y.any(axis=0).sum() - ever.sum()),
        reviews_per_hit=selected.size / hits if hits else None,
        delay_days=float(delays.mean()) if len(delays) else None,
        hits=hits,
        reviews=int(selected.size),
    )


def aggregate(rows):
    summaries = []
    indices = np.random.default_rng(349).integers(0, len(SEEDS), (10000, len(SEEDS)))
    for n in COUNTS:
        for k in BUDGETS:
            group = [r for r in rows if r["positives"] == n and r["k"] == k]
            assert [r["seed"] for r in group] == list(SEEDS)
            stats = {}
            for model in group[0]["models"]:
                samples = [r["models"][model] for r in group]
                averages = {}
                for key in samples[0]:
                    defined = [x[key] for x in samples if x[key] is not None]
                    averages[key] = float(np.mean(defined)) if defined else None
                hits = sum(s["hits"] for s in samples)
                averages["reviews_per_hit"] = (
                    sum(s["reviews"] for s in samples) / hits if hits else None
                )
                averages["zero_hit_seeds"] = sum(s["hits"] == 0 for s in samples)
                delta = np.array(
                    [
                        r["models"]["hybrid"]["precision"] - r["models"][model]["precision"]
                        for r in group
                    ]
                )
                averages["paired_hybrid_delta"] = [
                    float(delta.mean()),
                    *np.quantile(delta[indices].mean(axis=1), [0.025, 0.975]).tolist(),
                ]
                stats[model] = averages
            summaries.append(dict(positives=n, k=k, models=stats))
    return summaries


def run():
    OUT.mkdir(exist_ok=True, parents=True)
    model, _ = fit()
    calibration = [observations(model, 1800 + i, n, 5, True) for i, n in enumerate(COUNTS)]
    labels = np.vstack([c[0] for c in calibration])
    raw = np.vstack([c[1] for c in calibration])
    reference = np.sort(raw[~labels], axis=0).T
    fitted = weights(percentiles(reference, raw), labels)
    frozen = dict(
        version="daily-ecdf-v1",
        forest=VERSION,
        weights=fitted["hybrid"],
        reference=reference.tolist(),
    )
    (OUT / "daily-ecdf.json").write_text(json.dumps(frozen, separators=(",", ":")) + "\n")
    print("Frozen weights", fitted, flush=True)
    rows = []
    for seed in SEEDS:
        for i, positives in enumerate(COUNTS):
            y, values, names = observations(model, seed * 10 + i, positives, 13)
            p = percentiles(reference, values)
            rankings = {name: order(values[:, :, j]) for j, name in enumerate(MODELS)}
            rankings.update({name: order(blend(p, w)) for name, w in fitted.items()})
            # Post-hoc control: separate calibration ties from the effect of blending.
            rankings["forest_cdf"] = order(p[:, :, 2])
            unseen = names == "held_out_slow"
            for k in BUDGETS:
                scores = {}
                for name, ranked in rankings.items():
                    result = metrics(y, ranked, k)
                    unseen_hits = int(np.take_along_axis(unseen, ranked[:, :k], 1).sum())
                    result["unseen_recall"] = (
                        unseen_hits / int(unseen.sum()) if unseen.any() else None
                    )
                    result["early_precision"] = metrics(y[:7], ranked[:7], k)["precision"]
                    result["late_precision"] = metrics(y[7:], ranked[7:], k)["precision"]
                    scores[name] = result
                rows.append(dict(seed=seed, positives=positives, k=k, models=scores))
        print("Completed seed", seed, flush=True)
    report = dict(
        cases=len(SEEDS) * len(COUNTS) * 13000,
        days=13,
        members=1000,
        training=6000,
        calibration=labels.size,
        weights=fitted,
        summary=aggregate(rows),
        seeds=rows,
    )
    (OUT / "experiment.json").write_text(
        json.dumps(report, allow_nan=False, separators=(",", ":")) + "\n"
    )


if __name__ == "__main__":
    run()
