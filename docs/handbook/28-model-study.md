# When more detections cost more

An hourly alert threshold and a daily ranking budget imply different denominators. A person deciding how to spend twenty review slots needs a different result from a person validating a per-episode alert rate.

## Experiment A · irregular episodes

Across 100,000 synthetic episodes, 9,893 were labelled positive. Isolation Forest detected 5,086 and the crisp rules detected 2,390. The forest also raised 1,016 false alerts against 239 for the rules. Dividing by 90,107 negatives gives approximately 1.13% and 0.27%. The forest exceeded its 1% calibration budget on this evaluation.

![Experiment B. Mean recall at 20 reviews for the ten-positive setting in the frozen daily ranking data.](figures/recall.svg)

## Experiment B · daily allocation

The ranking file covers 1,040,000 synthetic cases across the tested settings. At this budget and prevalence, hybrid recall exceeds the forest by about 3.96 percentage points. The no-fuzzy arm and the hybrid share weights. This comparison provides no evidence of an incremental fuzzy contribution to that hybrid.

Generated labels make controlled comparison possible. They cannot establish accuracy for real workplaces. A prospective study would require an agreed labelling protocol and review costs before selecting thresholds.

---

[Episode-study](../../docs/intelligence/STUDY.md) · [ranking.py](../../intelligence/ranking.py) · [Ranking-study](../../docs/distributed/README.md)
