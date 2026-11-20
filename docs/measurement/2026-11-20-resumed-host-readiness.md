# Resumed readiness observation

The owner explicitly requested continuation of the pending performance closeout and local adoption on 20 November 2026. This resumes the existing plan; it does not change the frozen workload or authorize changes to unrelated workloads.

The earlier ten-minute readiness observation remains immutable: `NOT_READY`, eighteen samples, zero qualified consecutive samples. No additional acceptance collection was started. The complete post-review comparison remains 45 PASS / 9 FAIL, with fifteen completed executions and no source drift. Its exact input is `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`.

Before observing any new acceptance result, open a fresh ten-minute readiness window using exactly the [previously declared conditions](2026-11-20-host-readiness-repetition.md): three consecutive samples at least thirty seconds apart, each with Windows aggregate CPU at or below 50% and total running-container CPU at or below 100%. Store the fresh observations separately; never overwrite the earlier result. No other owned heavy task runs during readiness or measurement.

Only after actual readiness may the one additional, complete fifteen-execution comparison begin. Keep the source, resource ceilings, seeds, offered arrivals, warmup, retries, attempt limits, deadlines, completion fences and all 54 acceptance gates unchanged. Preserve its complete outcome even if it fails or is interrupted. This remains at most one additional acceptance collection across the original and resumed readiness windows, with no repeat-until-green selection.

After a complete passing comparison, verify the guarded local main fast-forward, normal build, signed hold, cross-receiver receipt recovery, cancellation and database/configuration/key preservation. Keep source-byte qualifications separate from native timing. Until those checks complete, performance closeout and canonical adoption remain open. No GitHub, release or website action is included.

## Bounded drain observation after the owner's pause

The owner subsequently confirmed that the other intensive jobs would be paused while the resumed ten-minute observation was already running. Independent points still showed active external work. If that observation ends without readiness, permit one additional, bounded twenty-minute drain observation in a fresh file. Keep the exact three-sample, thirty-second, 50% Windows CPU and 100% total container CPU conditions. Preserve both earlier NOT_READY results. This changes only how long read-only resource availability is observed; it does not change any performance gate or start a new acceptance attempt.

The cost is up to twenty additional minutes and a retained small observation file, without a guarantee that shared-host capacity becomes available or remains available. This remains one possible additional acceptance collection in total, started only after actual readiness. No unrelated workload is stopped, paused or reconfigured by the implementer.

## Owner-managed resource preparation

After the drain observation, the owner explicitly declined implementer intervention in another project's container and stated that host load would be arranged by the owner. No external container operation was performed. Observe that new owner-managed preparation in one fresh, bounded ten-minute file, preserving all earlier observations. The three-point CPU/cadence conditions and the limit of one possible subsequent complete acceptance collection remain identical. The additional cost is at most ten more minutes and a small numeric observation file; elapsed time or the owner's intended action cannot substitute for actual readiness.
