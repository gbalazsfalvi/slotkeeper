# Why two scores disagree

The crisp baseline awards points at a threshold. The fuzzy system lets an observation partly satisfy a rule. The forest compares the shape of the full vector with its training distribution. These scores answer different questions.

![The frequent-holds activation reaches 0.6 at five holds. The dashed step shows the crisp condition.](figures/fuzzy.svg)

## Recompute the previous example

Two expirations fall below the crisp threshold of three. Four rejections contribute ten points. No other crisp condition fires. For fuzzy inference, a ramp clips `(x − low) / (high − low)` to the interval from zero to one.

Abandonment is the smaller of the expiry-count ramp from 1 to 4 and the expiry-share ramp from 0.25 to 0.85. It is 1/3 here. Recurrence gives a loop weight of 1/4. Churn is zero. Pressure is 1/5. Baseline is 2/3. The zero-order Sugeno result is the weighted mean of five constants, rounded here to two decimals.

```
(8 × 2/3 + 84 × 1/3 + 74 × 0 + 99 × 1/4 + 40 × 1/5)
                  / (2/3 + 1/3 + 0 + 1/4 + 1/5) = 45.57
```

The Python reference uses 100 trees, seed 721 and −100 times score_samples. Its output has a different scale. Only the capped crisp total strictly above 90 opens a case. No score rejects a booking.

---

[Behaviour.java](../../analytics/src/main/java/io/github/gbalazsfalvi/slotkeeper/analytics/Behaviour.java) · [experiment.py](../../intelligence/experiment.py) · [Study-protocol](../../docs/intelligence/PROTOCOL.md)
