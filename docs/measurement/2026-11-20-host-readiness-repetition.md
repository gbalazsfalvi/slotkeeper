# Host-readiness condition for one further complete comparison

Declared after collection `20261120T074046Z-16bacb5f` and its diagnostic, before observing another acceptance collection.

The complete collection has fifteen completed executions, **45 PASS / 9 FAIL gates**, no source drift and input `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`. Every failure remains a failure. The owner confirmed that other intensive development tasks are running. Docker point observations included a container outside the measurement session using 612.15% CPU. The independent database retained its actual 2 CPU ceiling and 512 MiB memory limit; a CPU ceiling does not reserve that capacity against other workloads.

One diagnostic Ed25519/budget-on seed `2026111901` completed with 100/100 quiet successes, but end-to-end p95 was 2959.2083 ms. Its separate dispatch-lateness distribution had p95 2854.5003 ms; individual attempts had p95 179.4187 ms. These percentiles cannot be added. The diagnostic's JFR phase windows include fixture preparation: driver-observed machine CPU averaged 84.6013%, with a 100% maximum. Sampled GC pauses were below 23 ms, and the 100 ms database sampler observed no blocked room/slot lock. Sampling can miss short waits, and these observations do not uniquely explain every earlier failed request. Raw recordings remain private.

Before starting at most **one** additional complete collection, observe three consecutive host-readiness samples at least thirty seconds apart. Each must show total running-container CPU at or below 100% (one core in Docker's accounting) and Windows aggregate CPU at or below 50%. No other owned heavy task may run. These are start conditions for available shared-host capacity, not replacement acceptance gates. A bounded ten-minute observation window may finish without readiness; in that case leave the performance closeout pending rather than manufacture a passing comparison.

If readiness is observed, repeat all fifteen executions once with unchanged source, workload, seeds, resources, arrivals, warmup, attempts, retries, deadlines, completion fences and every original threshold. Preserve the 45/9 collection and the overnight ERROR. Record readiness observations and any later host-load limitation separately. A resulting failure is not permission to keep repeating until green. Do not stop unrelated processes or containers, change affinities, tune power policy or increase resource limits.

No main integration or performance-completion claim is authorized by an incomplete or failed comparison. Functional verification already passed 223 Java results, 18 React tests, fifteen security categories and eight browser cases for this unchanged input; those observations do not substitute for performance acceptance.

Docker's [CPU constraint documentation](https://docs.docker.com/engine/containers/resource_constraints/) distinguishes CPU ceilings from guaranteed or reserved access.
