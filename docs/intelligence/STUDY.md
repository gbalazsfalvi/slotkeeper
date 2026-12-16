# Detecting suspicious booking behaviour in event-driven systems

**A comparative study of deterministic rules, fuzzy inference and Isolation Forest**
Slotkeeper · Synthetic experiment 01 and sensitivity analysis 02 · December 2026

[Protocol](PROTOCOL.md) · [Initial results](regular.json) · [Irregular timing](irregular.json) · [Implementation](../../intelligence/experiment.py)

## Abstract

A shared calendar permits someone to hold a room briefly while deciding whether to book. A run of expired holds could reflect repeated disruption or a perfectly ordinary interrupted meeting. Which histories justify spending an administrator's time?

On ten synthetic cohorts totalling 100,000 one-hour episodes, Isolation Forest identified 5,086 of the 9,893 labelled positive episodes under irregular timing. The crisp baseline found 2,390. The forest also produced 1,016 false alerts, compared with 239 from the baseline. Its test false-positive rate exceeded the 1% calibration budget. The fuzzy system performed poorly on repeated cancellations. The product opens reviews only from the deterministic baseline. No model assigns intent or denies a booking.

## 1 · What is being measured?

The unit is one synthetic member in one workspace over an hour. Each member is generated independently. We score every episode at minutes 10, 20, 30, 40, 50 and 60, including those where no rule fired. Primary metrics use only minute 60. Earlier checkpoints describe detection time. A transient crossing may disappear before the final observation.

Four normal scenarios cover routine plans, competition, changing plans and interrupted sessions. Three positive scenarios represent recurring use, cancellation churn and a slower pattern excluded from calibration. The generator samples the scenario first. Then it draws the volume, outcomes, slot reuse and contention. It never uses a classifier to make the label. Two people with the same observations can have different simulated intent.

The generator respects the 120-second expiry, sequential holds, at most four confirmations on the same slot date, and three approved attempts per rolling ten minutes. The rejection bucket represents denied requests, not additional successful holds. This is a member-level simulation, not a reconstruction of actual multi-user room occupancy. The separate HTTP rehearsal exercises the real signed path.

Training uses 6,000 normal episodes (seed 721). A separate 10,000-episode calibration sample (1721) supplies the score cutoffs. The test uses ten further seeds (3000–3009), each generating 10,000 unseen members. There is no reuse of member histories between splits. Each starts at relative time zero. This simulates prospective scoring but does not estimate calendar drift. Approximately 10% positives is a design choice.

## 2 · Decisions made with partial information

At time $t$, the feature extractor selects holds created in $(t-w,t]$ and outcomes of those holds known by $t$. No current hold is assumed to expire. Repeated slots equal holds minus distinct room/start pairs. The nine predictors are hold, expiry, confirmation, cancellation, repeated-slot, distinct-room and rejection counts, plus the mean and population standard deviation of inter-hold gaps in seconds. A missing gap is represented by zero.

For example, consider seven holds, four expiries, three cancellations and six repeats. A crisp rule gives the same contribution for three expiries as for four. Fuzzy inference can distinguish degrees of evidence. A forest asks how readily a combination can be isolated from typical training observations.

### Crisp baseline

With $H,E,R,C,D$ denoting holds, expiries, repeated slots, cancellations and denials respectively, the score is

$$
S = \min(100,25[H\ge5]+45[E\ge3]+20[R\ge2]+25[C\ge3]+10[D\ge4]).
$$

The example reaches 100. The production demonstration opens an investigation at $S>90$. Observations are grouped by workspace, member and UTC hour, preserving the evidence of the first qualifying alert. A case is reviewed by a person. The evaluation counts episodes and does not infer a production case arrival rate.

### Fuzzy inference

The activation ramp is $r(x;a,b)=\min(1,\max(0,(x-a)/(b-a)))$. Membership is a degree of fit, not a probability. The implementation uses minimum for AND, maximum for OR and the following zero-order Sugeno rules.

$$
\begin{aligned}
F &= r(H;2,7)\\
A &= \min(r(E;1,4),r(E/\max(1,E+K);0.25,0.85))\\
B &= \min(F,r(C;1,5))\\
L &= \min(r(R;0,4),\max(A,B))\\
P &= \min(F,r(D;2,8))\\
N &= 1-\max(A,B,L)\\
S_f &= \frac{8N+84A+74B+99L+40P}{N+A+B+L+P}.
\end{aligned}
$$

Here $K$ counts confirmations. The example gives $A=1,B=0.5,L=1,P=N=0$ and a score of 88. This design makes the limitation inspectable. Repeated cancellations can activate churn, but a churn-only consequent of 74 cannot cross the calibrated cutoff of 87. The specific rule base is the subject of this result. It says little about other fuzzy controllers.

### Isolation Forest

One hundred isolation trees are trained on the normal-only feature matrix with fixed randomness and one worker. The displayed value is $-100\,\text{score_samples}(x)$. A large value denotes a more unusual observation. Training medians provide context only. They are not causal explanations. The model receives nine numeric inputs, never a member identifier, decision label or workspace.

### Calibration and uncertainty

For each method, sort negative calibration scores in descending order. With $n$ negatives, select the next representable number above the score at zero-based index $\lfloor0.01n\rfloor$. Classify scores at or above this cutoff. Ties are excluded conservatively. This bounds the observed calibration rate, not the test rate. In experiment 02, the live comparisons are rules above 90, fuzzy above 87, and forest at least 60.68684725732898. These scales are incomparable as probabilities.

We report means across ten seeds. Intervals use the percentile method on 5,000 bootstrap resamples of the ten seed-level statistics. They describe Monte Carlo uncertainty within this generator only. Average precision is the step-weighted area under the precision–recall curve. We report the mean of per-seed median first crossing times among detected positives. Undetected episodes are excluded from that timing statistic.

## 3 · Results

### Irregular timing, 100,000 test episodes

| Method | Precision, % | Recall, % | False positives, % | Average precision | First hit |
|---|---:|---:|---:|---:|---:|
| Rules | 90.94 [89.94, 91.88] | 24.17 [23.25, 25.08] | 0.265 [0.234, 0.298] | .549 [.539, .561] | 50 min |
| Fuzzy | 70.15 [67.93, 72.25] | 8.72 [8.42, 9.09] | 0.411 [0.366, 0.457] | .440 [.432, .448] | 40 min |
| Forest | 83.36 [82.51, 84.41] | 51.42 [50.14, 52.59] | 1.128 [1.053, 1.191] | .703 [.695, .711] | 40 min |

| Scenario | Episodes | Rules flagged | Fuzzy flagged | Forest flagged |
|---|---:|---:|---:|---:|
| Routine | 22,379 | 0 | 0 | 1 |
| Competition | 22,645 | 103 | 1 | 274 |
| Changed plans | 22,370 | 100 | 0 | 499 |
| Interrupted session | 22,713 | 36 | 369 | 242 |
| Repeated holds | 3,253 | 1,963 | 558 | 2,635 |
| Cancellation churn | 3,270 | 346 | 2 | 1,668 |
| Held-out slow pattern | 3,370 | 81 | 303 | 783 |

Almost half of the forest's false alerts came from changed plans. Only 783 of 3,370 slow positive episodes were detected, even by the highest-recall method. Conversely, 369 of the fuzzy engine's 370 false positives came from interrupted sessions. This identifies a concrete design flaw in how the current fuzzy system interprets abandonment.

Moving from the rule queue to forest-only review would change the total from 2,629 to 6,102 reviews per 100,000 episodes. The net increase is 2,696 true positives and 777 false positives. These are differences of totals, not counts of unique discoveries. The observed false-positive rates differ, so a claim of superiority at equal test FPR would be unsupported.

An exploratory 70-point rule cutoff achieved 64.77% recall at 11.44% FPR. Relaxing the rule cutoff buys recall at a substantial review cost.

### Sensitivity to time generation

The first generator tied the mean gap closely to the number of holds. In the follow-up, we distributed available slack randomly around a 201-second minimum separation. We kept the same seed groups and retrained on the modified normal distribution. This paired sensitivity check is not an independent replication.

| Timing | Rules recall | Fuzzy recall | Forest recall | Forest FPR | Forest AP |
|---|---:|---:|---:|---:|---:|
| Nearly periodic | 24.54% | 8.65% | 53.95% | 1.103% | .724 |
| Irregular | 24.17% | 8.72% | 51.42% | 1.128% | .703 |

The order of the three methods remained stable. A synthetic timing change reduced forest recall by 2.53 percentage points. Neither run justifies a real-world detection guarantee.

### Runtime observations

In the second run, the measured per-call p95 was 1.263 µs for rule scoring, 0.566 µs for fuzzy scoring and 12.012 ms for single-row forest inference. Java pair mean thread CPU was 1.50 µs. Python single-row mean process CPU was 7.84 ms. Observed peak resident sets were 212,708 KiB for the largest Java child and 218,976 KiB for the Python process.

These are unisolated local diagnostics. The Java timer includes instrumentation overhead and both functions run in a fixed order. The Python timing measures 500 single-row calls, separate from the batched evaluation. Neither includes queueing, feature extraction or network transit. This is not a JVM microbenchmark or an application SLA.

## 4 · Engineering decision

Keep the crisp rule as a conservative queue trigger. Show shadow results for every evaluated member-hour, including rule negatives. Investigators can distinguish unexplained anomalies from normal deviations without blocking a user's access to booking. A stopped model leaves an explicit pending score.

The next research question is whether the incremental detections justify a larger review queue under a fixed human-review budget. That requires independently reviewed, appropriately governed data, a realistic prevalence estimate and a prospective test. Synthetic labels cannot establish real user intent.

## Reproduction

The [one-command repeat](reproduction.json) reproduced the entire irregular-timing report except the cost object. Every cutoff, cohort count, scenario breakdown, metric and bootstrap interval matched exactly. The forest single-row p95 changed from 12.012 ms to 8.189 ms. This variability is one reason to treat compute timings as local observations.

Run the repository's intelligence benchmark command. The current generator reproduces the irregular experiment. The initial implementation is preserved in commit 3bf81da. Compare counts and scores before comparing timings. The JSON reports include all seed-level observations. The analysis uses the mathematical definitions of [Sugeno inference](https://doi.org/10.1109/TSMC.1985.6313399) and [Isolation Forest](https://doi.org/10.1109/ICDM.2008.17) as background. The Slotkeeper scoring rules, generator and evaluation are project-specific.
