# Bounded timed-driver review

A separate read-only reviewer examined the new scheduling plan and code range `b8faa5a..4675dd2`. This is the single review of the new measurement-client correction, not a repeated review of the earlier clock/lifecycle fix. No additional review is requested after the fix pass.

## Important reporting finding and correction

The first implementation counted an intent only after its first worker dispatch. That omitted ready offers still waiting for a worker even though their offered-arrival latency already included that queue residence. The reviewer required actual offered-to-completion overlap, with an independently nonretrying seventeen-offer control and a sixteen-worker ceiling.

The real-HTTP regression `liveLogicalPeakIncludesOffersWaitingForTheirFirstWorker` observed RED: expected17, actual16, with all seventeen responses successful on one attempt. The correction computes the peak overlap of half-open intervals `[offeredNanos, offeredNanos + elapsedNanos)`, processing tied completions before arrivals and ignoring empty intervals. The existing maximum active-worker and pending-continuation observations remain separate. This is a reporting correction; no request, gate, threshold or latency is changed.

Afterward all seven timed-driver cases and all 32 measurement unit cases passed, as did Javadoc and Spotless. Fresh whole verification subsequently passed 232 Java results from 43 new XML reports, 18 React tests and all 15 security categories; eight actual browser cases passed. The complete performance replacement retained 48 PASS / 6 FAIL. [Actual source-specific observations](evidence/pqc-timed-driver-complete-performance/README.md) remain failed; the review did not establish performance acceptance. No performance success is inferred from code review or the controlled fake target.

## Method and control assessment

The reviewer confirmed that, under the disclosed changed client scheduling model, admission remains bounded at512 offers, each has at most one queued continuation, and at most16 worker steps execute concurrently. Offered order, index/seed mapping, cohorts, deadlines, retry decisions, all54 gate calculations, complete response acknowledgements, baseline poisoning and signed server/epoch fences remain binding. Worker failure or shutdown cannot return a successful partial run.

The earlier [controlled diagnostic](evidence/pqc-load-driver-diagnostic/README.md), [unchanged-driver 51/3 result](evidence/pqc-transaction-setup-performance/README.md), all earlier outcomes and their actual source identities remain separate. Timed-driver observations cannot rewrite them or establish equal host load, isolated algorithm costs or a production capacity guarantee. Dynamic performance, host integrity and canonical adoption were not established by the read-only review and remain the implementer's explicit verification duties.

The previous finite test-entrypoint clock-cleanup Minor remains deferred under [the earlier review](PQC_REVIEW.md); the new review reported no additional Minor. Its cost is temporary test-JVM resource retention; normal product clock ownership is explicit.
