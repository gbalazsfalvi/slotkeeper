# How twenty reviews are allocated

The administrator has a daily review budget. Comparing models requires presenting them with the same eligible people, the same cutoff and the same number of available review positions.

## How to reproduce a rank

1. Select the latest stored assessment per workspace member at or before the reported cutoff. Omit a missing or incompatible forest result from every list. The service rejects a population above 50,000.
2. Keep the three raw scores for their individual rankings. For each model compute the fraction of its synthetic normal reference scores less than or equal to the observed score.
3. Compute the hybrid from the three fractions. Sort each list by descending score and break ties by member reference. Use budgets of 5, 10, 20 or 50.

```
F(x) = count(reference score ≤ x) / reference size
H = (3 × F_rules + 0 × F_fuzzy + 17 × F_forest) / 20
```

For fractions 0.80, 0.99 and 0.90 the hybrid is 0.885. The fuzzy value cannot change that result under the frozen weights. Changing the weight is a new calibration decision.

## What a percentile means

An observation above most synthetic normals can still describe a legitimate user. The reported rank helps allocate attention. It does not estimate the probability of abusive intent. The workspace date covers today or the previous 29 calendar dates. Late observations may change a refreshed answer. Keep the cutoff with any comparison.

---

[Ranking.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Ranking.java) · [RankingTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/RankingTest.java) · [ranking.py](../../intelligence/ranking.py) · [Comparison.tsx](../../web/src/admin/Comparison.tsx)
