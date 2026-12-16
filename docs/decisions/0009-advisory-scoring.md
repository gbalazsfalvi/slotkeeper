# 0009 · Keep model outputs outside booking authority

**Status** Accepted, local investigation and ranking workflows.

## Problem

Repeated holds can reflect disruption or an ordinary change of plans. Labels in a simulation are available to the evaluator. A live booking has no reliable label of human intent. An unavailable inference service should not be able to prevent a reservation.

## Decision

Use committed events and bounded rejection observations to compute time-local features. Preserve rule contributions. A crisp hourly score strictly above 90 opens review evidence. Record the fuzzy estimate and Isolation Forest output separately. Permit human action through a versioned state transition with a review ledger. Keep daily ranking read-only.

## Why threshold alerts and ranking are separate

An hourly threshold seeks a particular operating point. Daily ranking spends a fixed number of review positions. Their populations, denominators and cutoffs differ. Scoring only members with complete model results for all four rankings improves comparability but can omit people during an inference outage. Report exclusions and check worker health before interpreting any ranking.

A hybrid could have used equal weights. The frozen experiment selected weights 3, 0 and 17 on empirical percentiles. Fuzzy inference remains inspectable as its own model. Zero weight means it adds no contribution to that hybrid.

## Revisit criteria

Require prospective labels, measured review costs, subgroup analysis, a human appeal process and a documented false-positive budget before considering automated enforcement. Preserve the prior model version and decision evidence when evaluating replacements.

See the [worked example](../handbook/22-inference.md), [episode study](../intelligence/STUDY.md) and [daily comparison](../handbook/28-model-study.md).
