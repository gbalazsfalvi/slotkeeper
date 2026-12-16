"""Build a standalone, offline comparison from aggregate benchmark data only."""
import json
from pathlib import Path


def summarize(run):
    result = {}
    for model in ["rules", "fuzzy", "forest"]:
        rows = [r[model] for r in run["cohorts"]]
        counts = {name: sum(row[name] for row in rows) for name in ("tp", "fp", "positive", "negative")}
        counts["cases"] = {name: [sum(r["by_scenario"][name][i] for r in rows) for i in [0, 1]]
                           for name in rows[0]["by_scenario"]}
        counts["stats"] = run["mean_ci95"][model]
        result[model] = counts
    return result


def build(path, experiments):
    payload = json.dumps({title: summarize(data) for title, data in experiments.items()},
                         allow_nan=False).replace("<", "\\u003c")
    path.write_text(PAGE.replace("INSERT_RESULTS", payload), encoding="utf-8", newline="\n")


PAGE = """<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Slotkeeper · Booking intelligence results</title>
<style>
*{box-sizing:border-box}body{font:16px/1.5 system-ui;color:#192f4b;background:#f6f7f5;margin:auto;padding:5vw;max-width:1180px}
header,nav,.key{display:flex;align-items:center;justify-content:space-between;gap:14px;flex-wrap:wrap}
header{border-bottom:1px solid #cdd7de;padding-bottom:18px}header b{font-size:24px;letter-spacing:-1.6px}
small,.small{color:#53657c;font-size:13px}h1{font-size:clamp(34px,5vw,62px);letter-spacing:-.05em;line-height:1.04;margin-bottom:16px}
h2{font-size:22px;letter-spacing:-.035em;margin-top:30px}p{max-width:70ch;color:#485973}nav{margin:28px 0}
button{color:#254974;border:1px solid #b9c9de;background:white;padding:10px 14px;border-radius:8px;font:inherit;cursor:pointer}
button[aria-pressed=true]{background:#203b60;color:white;border-color:#203b60}
section{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:16px}
article,.sheet{border:1px solid #dfe4ed;border-radius:14px;background:white;padding:20px}
article{border-top:5px solid var(--tone)}article strong{display:block;font-size:40px;line-height:1.2;letter-spacing:-.05em;margin-top:18px}
article p{margin:6px 0 0;font-size:14px}.sheet{overflow:auto}table{width:100%;border-collapse:collapse;font-variant-numeric:tabular-nums}
th,td{text-align:right;font-size:14px;padding:12px 8px;white-space:nowrap}th:first-child,td:first-child{text-align:left}
tr{border-bottom:1px solid #e4e9ef}td{background:linear-gradient(to right,var(--shade) var(--value),transparent var(--value)) no-repeat bottom / 100% 4px}
aside{background:#e2ebfb;padding:18px 22px;margin-top:20px;border-radius:12px}footer{margin-top:32px}
@media(max-width:720px){section{grid-template-columns:1fr}article strong{font-size:32px}.sheet{padding:10px}}
</style>
<header><b>slotkeeper<span style="color:#345fbe">.</span></b><small>ENGINEERING STUDY &nbsp; / &nbsp; DEC 2026</small></header>
<h1>What deserves a review?</h1>
<p>Three ways to flag unusual booking behaviour. Each run uses 100,000 synthetic episodes across ten seed groups. Changing the timing regenerates observations and refits the forest.</p>
<nav><div id="modes"></div><small>Calibration FPR ceiling · 1%</small></nav>
<main aria-live="polite"></main>
<footer class="small">Final-hour scores. Intervals use 5,000 seed-level bootstrap resamples. A higher flag rate on a normal scenario means more false alarms. Synthetic intent is not evidence about real people.</footer>
<script>
const data=INSERT_RESULTS;
const models=['rules','fuzzy','forest'],labels=['Crisp rules','Fuzzy inference','Isolation Forest'],colors=['#335fb2','#a76132','#23736d'];
const pct=x=>(100*x).toFixed(2)+'%', number=x=>x.toLocaleString('en-US');
const modes=document.getElementById('modes');
function view(title){
 const run=data[title];
 Array.from(modes.children).forEach(b=>b.setAttribute('aria-pressed',String(b.textContent===title)));
 const cards=models.map((m,i)=>{
  const d=run[m];return '<article style="--tone:'+colors[i]+'"><b>'+labels[i]+'</b><strong>'+number(d.tp+d.fp)+'</strong><small>reviews per 100,000</small><p>'+number(d.tp)+' labelled positives<br>'+number(d.fp)+' false alerts</p></article>'
 }).join('');
 const rows=[['precision','Precision'],['recall','Recall'],['fpr','False positive rate'],['ap','Average precision']].map(([key,label])=>'<tr><th>'+label+'</th>'+models.map(m=>{
  const [avg,low,high]=run[m].stats[key];return '<td>'+pct(avg)+'<br><small>'+pct(low)+' – '+pct(high)+'</small></td>'
 }).join('')+'</tr>').join('');
 const scenarios=Object.keys(run.rules.cases).map((name,i)=>'<tr><th>'+name.replaceAll('_',' ')+'<br><small>'+(['routine','competition','changed_plans','interrupted'].includes(name)?'Normal':'Positive')+' · '+number(run.rules.cases[name][1])+'</small></th>'+models.map((m,j)=>{
  const [flags,n]=run[m].cases[name];return '<td style="--shade:'+colors[j]+';--value:'+pct(flags/n)+'">'+pct(flags/n)+'<br><small>'+number(flags)+' of '+number(n)+'</small></td>'
 }).join('')+'</tr>').join('');
 const table=body=>'<div class="sheet"><table><thead><tr><th>Measure</th>'+labels.map(x=>'<th>'+x+'</th>').join('')+'</tr></thead><tbody>'+body+'</tbody></table></div>';
 document.querySelector('main').innerHTML='<section>'+cards+'</section><aside><b>Forest vs. rules</b> · '+number(run.forest.tp-run.rules.tp)+' more true alerts and '+number(run.forest.fp-run.rules.fp)+' more false alerts in aggregate. Forest test FPR was '+pct(run.forest.stats.fpr[0])+' against a 1% calibration ceiling.</aside><h2>Mean performance · 95% intervals</h2>'+table(rows)+'<h2>Share flagged by scenario</h2>'+table(scenarios);
}
Object.keys(data).forEach(title=>{const b=document.createElement('button');b.textContent=title;b.onclick=()=>view(title);modes.append(b)});
view(Object.keys(data)[0]);
</script></html>"""


if __name__ == "__main__":
    root = Path(__file__).resolve().parents[1] / "docs/intelligence"
    build(root / "results.html", {
        "Irregular gaps": json.loads((root / "irregular.json").read_text()),
        "Periodic gaps": json.loads((root / "regular.json").read_text()),
    })
