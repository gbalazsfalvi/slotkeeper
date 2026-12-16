"""Generate self-contained interactive research papers from allowlisted evidence."""

import base64
import html
import json
from pathlib import Path
from evidence import verify_ranking

OUT = Path(__file__).resolve().parents[1] / "docs/distributed"
OUT.mkdir(exist_ok=True, parents=True)
TITLES = {
    "ranking": "Budget-Constrained Anomaly Ranking — Combining Deterministic Rules, Fuzzy Inference and Isolation Forest",
    "scaling": "Scaling an Event-Driven Booking Intelligence Platform — Consistency, Throughput and Failure Recovery",
}
MODELS = {
    "rules": "Rules",
    "fuzzy": "Fuzzy",
    "forest": "Isolation Forest",
    "forest_cdf": "Forest percentile",
    "no_rules": "Without rules",
    "no_fuzzy": "Without fuzzy",
    "no_forest": "Without forest",
    "hybrid": "Hybrid",
}


def table(headers, rows, highlight=None):
    head = "".join(f"<th>{html.escape(str(x))}</th>" for x in headers)
    body = ""
    for i, row in enumerate(rows):
        style = ' class="hot"' if highlight == i else ""
        body += (
            "<tr"
            + style
            + ">"
            + "".join("<td>" + html.escape(str(x)) + "</td>" for x in row)
            + "</tr>"
        )
    return (
        '<div class="wrap"><table><thead><tr>'
        + head
        + "</tr></thead><tbody>"
        + body
        + "</tbody></table></div>"
    )


def image(name, caption):
    content = base64.b64encode((OUT / name).read_bytes()).decode()
    return f'<figure><img alt="{caption}" src="data:image/png;base64,{content}"><figcaption>{caption}</figcaption></figure>'


def load(name):
    value = json.loads((OUT / (name + ".json")).read_text())
    if name != "ranking" and value["status"] != "PASS":
        raise ValueError("Unverified evidence")
    return value


def plot(groups, selected, suffix):
    options = "".join(
        f'<option value="{i}" {"selected" if i == selected else ""}>{g[0]}</option>'
        for i, g in enumerate(groups)
    )
    data = json.dumps(groups, allow_nan=False)
    return f"""<div class="controls"><label>Scenario<select id="scenario">{options}</select></label></div>
    <div id="chart" class="chart" aria-live="polite"></div><script>
    const groups={data}, control=document.getElementById("scenario"), chart=document.getElementById("chart");
    function draw(){{
      const [title,values]=groups[+control.value], high=Math.max(...values.map(x=>x[1]),0.00001);
      chart.replaceChildren();
      const label=document.createElement("strong");
      label.textContent=title;
      chart.append(label);
      values.forEach(([key,value])=>{{
        const row=document.createElement("div");
        row.className="bar";
        row.innerHTML='<span></span><div class="track"><span></span></div><b></b>';
        row.firstChild.textContent=key;
        row.querySelector(".track span").style.width=(value/high*100)+"%";
        row.lastChild.textContent=value.toFixed(2)+"{suffix}";
        chart.append(row);
      }});
    }}control.addEventListener("change",draw);draw();
    </script>"""


def document(name, pages):
    title = TITLES[name]
    css = Path(__file__).with_name("study.css").read_text()
    contents = f"""<!doctype html><html lang="en"><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1"><title>{title}</title>
    <style>{css}</style><nav><a href="{name}.pdf" download>Download PDF</a>
    <a href="README.md">Methods &amp; evidence</a></nav>"""
    for i, (category, body) in enumerate(pages, 1):
        contents += f"""<section><header><span>Slotkeeper / {name}</span><span>{category}</span></header>
        {body}<footer><span>Gergő Balázsfalvi · December 2026</span><span>{i:02} / {len(pages):02}</span></footer></section>"""
    (OUT / (name + ".html")).write_text(contents + "</html>\n", encoding="utf-8", newline="\n")


def pct(v):
    return "—" if v is None else f"{100 * v:.2f}%"


def ranking():
    report = load("ranking")
    verify_ranking(report)
    groups = report["summary"]
    main = next(g["models"] for g in groups if g["positives"] == 10 and g["k"] == 20)
    h = main["hybrid"]
    delta, lo, hi = main["forest"]["paired_hybrid_delta"]
    diagnostics = table(
        ["Model", "P@20", "Recall", "NDCG", "Unseen recall", "Reviews / hit"],
        [
            [
                label,
                pct(v["precision"]),
                pct(v["recall"]),
                f"{v['ndcg']:.3f}",
                pct(v["unseen_recall"]),
                f"{v['reviews_per_hit']:.2f}",
            ]
            for key, label in MODELS.items()
            for v in [main[key]]
        ],
        7,
    )
    grid = table(
        ["Rate", "K", "Rules", "Fuzzy", "Forest", "Hybrid", "Δ pp", "Paired 95% interval"],
        [
            [
                str(group["positives"] / 10) + "%",
                group["k"],
                *[pct(g[m]["precision"]) for m in ("rules", "fuzzy", "forest", "hybrid")],
                f"{100 * d:+.2f}",
                f"[{100 * a:+.2f}, {100 * b:+.2f}]",
            ]
            for group in groups
            for g in [group["models"]]
            for d, a, b in [g["forest"]["paired_hybrid_delta"]]
        ],
        6,
    )
    bars = plot(
        [
            (
                f"{g['positives'] / 10}% prevalence · {g['k']} reviews",
                [
                    [MODELS[m], g["models"][m]["precision"] * 100]
                    for m in ("rules", "fuzzy", "forest", "hybrid")
                ],
            )
            for g in groups
        ],
        6,
        "%",
    )
    drift = table(
        ["Model", "Days 1–7", "Days 8–13", "Unique found", "Missed", "Delay, days"],
        [
            [
                MODELS[m],
                pct(v["early_precision"]),
                pct(v["late_precision"]),
                f"{v['unique']:.1f}",
                f"{v['undetected']:.1f}",
                f"{v['delay_days']:.3f}",
            ]
            for m in ("rules", "fuzzy", "forest", "hybrid")
            for v in [main[m]]
        ],
        3,
    )
    document(
        "ranking",
        [
            (
                "01 / Research question",
                f"""<h1>{TITLES["ranking"]}</h1>
      <p class="lead">If a reviewer can check twenty members today, whose history should they open first?</p>
      <div class="figure"><div><b>1,040,000</b>test member-days</div><div><b>20</b>paired seeds</div>
      <div><b>{100 * delta:+.2f} pp</b>precision versus forest</div></div>
      <p>In the 1% scenario, ten of a thousand members carry a simulated positive label each day. The hybrid identifies an average of {20 * h["precision"]:.2f} in twenty reviews. The forest alone identifies {20 * main["forest"]["precision"]:.2f}. Over thirteen days this amounts to {260 * delta:.1f} extra relevant reviews per simulated workspace.</p>
      {bars}
      <small>Precision within the daily budget. Bar lengths are relative to the strongest model in the selected scenario.</small>
      <aside><strong>The unexpected result.</strong> Calibration assigned zero weight to fuzzy inference. On the main comparison, the hybrid improved on the forest by {100 * delta:.2f} percentage points, with a paired seed interval of {100 * lo:.2f} to {100 * hi:.2f}. A budget of fifty at 0.1% prevalence gave an interval spanning zero.</aside>
      <p>Every label is synthetic. The results describe this generator and this review policy. A high score is a reason to inspect evidence. Slotkeeper leaves booking permission and sanctions outside this ranking.</p>""",
            ),
            (
                "02 / Experiment",
                """<h2>Freeze the model before looking at test days</h2>
      <div class="flow"><span>6,000 training episodes</span>→<span>20 calibration days</span>→<span>1,040 test days</span></div>
      <h3>One member, one review opportunity</h3>
      <p>Each synthetic workspace has 1,000 stable positions. Each day supplies one completed hour per position. A member retains a preferred normal pattern across days. At least half of the previous positives stay positive, rounded up. At 0.1% the same single member stays positive for all thirteen days. This limits conclusions about first detection at the rarest rate.</p>
      <p>The generator assigns intent before sampling holds, cancellations, expiries, confirmations, repeat selections and rejected attempts. Normal scenarios include interrupted sessions, competition and changes of plan. A slower recurring positive family appears only in evaluation. Starting on day eight, 32% of normal draws use a changed mixture.</p>
      <h3>Separate data and choices</h3>
      <p>A 100-tree Isolation Forest learns from 6,000 normal episodes, seed 721. The Java feature extractor supplies nine inputs. Anomaly score is −100 times the forest sample score. Rules and fuzzy inference use the same hour. Calibration uses seeds 1800–1803, five days per rate. The reference distribution contains only calibration negatives. All 231 simplex points compete on total hits at K = 20 across these twenty days.</p>
      <aside><strong>H = w<sub>r</sub> P<sub>r</sub> + w<sub>f</sub> P<sub>f</sub> + w<sub>i</sub> P<sub>i</sub></strong><br>
      P<sub>j</sub>(x) = count of normal calibration scores ≤ x divided by their total. Each weight is a multiple of 0.05, nonnegative, with sum one. Ties prefer fewer active models, then a larger rule weight and finally a larger fuzzy weight.</aside>
      <p>The fixed hybrid uses 0.15 rules, 0.00 fuzzy and 0.85 forest. Each ablation repeats calibration with its omitted weight fixed at zero. A secondary control ranks the forest percentile by itself to expose the effect of calibration ties.</p>
      <p>Test seeds 4100–4119 each cover four rates with independent calendar streams. All methods use the same simulated histories. Equal scores retain ascending member order. The phases represent disjoint synthetic periods. Calendar time is simulated, and the predictor sees only the latest hour.</p>""",
            ),
            (
                "03 / Results",
                f"""<h2>The budget changes the conclusion</h2>
      <p>Every row pools twenty independent seeds. Each seed contributes thirteen daily comparisons. Δ is hybrid precision minus raw forest precision in percentage points.</p>
      {grid}
      <p>Each bootstrap draw resamples twenty whole seed differences with replacement. The 2.5th and 97.5th percentiles over 10,000 draws give a paired interval. Keeping days together preserves within-member dependence. Intervals describe Monte Carlo uncertainty for a fixed fitted model. The sixteen comparisons are exploratory, without multiplicity adjustment.</p>
      <aside>At 1% prevalence the gain is largest for five reviews. By fifty, the lists capture many of the same positives. At 0.1% there is just one possible daily hit, so precision cannot exceed 1/K. Precision alone can mask good recall in that regime.</aside>""",
            ),
            (
                "04 / Ablations",
                f"""<h2>Where does the gain come from?</h2>
      <p>At 1% prevalence and K = 20, each seed contributes 260 reviews. Removing the fuzzy input reproduces the selected hybrid exactly. The standalone fuzzy score loses many distinctions at the head of this particular list.</p>
      {diagnostics}
      <p>The largest limitation appears in the held-out slow family. The hybrid retrieves {pct(h["unseen_recall"])} of those positives, versus {pct(h["recall"])} overall. Requiring rapid repeated behaviour makes quieter patterns harder to distinguish. This is a hypothesis worth testing against independently labelled histories.</p>
      <h3>Changing normal behaviour</h3>{drift}
      <p>Precision is hits divided by K. Recall divides hits by positives. Binary NDCG discounts a positive at rank r by 1/log₂(r+1), then divides by the ideal discounted gain at K. Reviews per hit pools all reviews and all hits before division. Zero-hit samples remain in the data.</p>
      <p>Unique counts are mean distinct members detected per seed. Delay counts calendar days from first positive to first correctly selected positive, conditional on eventual detection. The missed column gives the censored count. These metrics cannot estimate actual investigation time or staffing cost.</p>
      <aside>The weights depend on the calibration mixture. Maximising hits gives high-prevalence days more opportunities to influence selection. A follow-up should compare a fixed deployment prior, independently reviewed outcomes and a budget-specific objective.</aside>""",
            ),
            (
                "05 / Product and sources",
                f"""<h2>Explain a shortlist without exposing labels</h2>
      {image("comparison.png", "Figure 1. Workspace administrator view with the four ranks, overlap and a member-level score explanation.")}
      <p>The latest stored observation per workspace-local day represents each member. Pending forest scores are excluded across all four lists and counted separately. A rule score above 90 remains the sole case-opening condition. The live view shows rankings and their inputs. Accuracy needs labels.</p>
      <p>Reproduce with <code>./slotkeeper.sh ranking-research</code> or its PowerShell equivalent. The evidence includes all paired seeds and ablations in <a href="ranking.json">ranking.json</a>.</p>
      <h3>Related work</h3>
      <small>Dal Pozzolo et al. on <a href="https://doi.org/10.1109/TNNLS.2017.2736643">realistic fraud detection and feedback</a> motivates limited review capacity. Liu, Ting and Zhou introduce <a href="https://doi.org/10.1109/ICDM.2008.17">Isolation Forest</a>. Kriegel et al. discuss <a href="https://doi.org/10.1137/1.9781611972818.2">outlier score comparability</a>. Järvelin and Kekäläinen describe <a href="https://doi.org/10.1145/582415.582418">discounted gain</a>. The generator, weights and measured outcomes belong to this experiment.</small>""",
            ),
        ],
    )


if __name__ == "__main__":
    ranking()
