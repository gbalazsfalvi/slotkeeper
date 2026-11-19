# Signed-admission review and collection qualification

The fresh whole-branch review examined `efdbc19..4dab660` after implementation and the first complete measurement collection. It identified no Critical issue, one Important measurement-isolation issue, and one Minor follow-up. The local product's signature, authority, transaction and receipt boundaries were reviewed separately from its measurement harness.

## Important finding and original evidence

A canceled HTTP future acknowledges the client outcome, not the completion of the receiver or issuer. The original harness joined client workers and then took metrics, queried invariants, reset shared identifiers and advanced decision time. It did not establish that late server work had stopped. Its final state and workload attribution claims therefore exceeded its evidence.

The original [50 PASS / four FAIL collection](evidence/pqc-admission/README.md), its raw samples, original hashes and earlier setup-error pilot remain unchanged. Their client-observed outcomes are retained; complete server-state attribution and independence of reused datasets are not established for that collection. Those numbers must not be substituted for a collection with a verified server-work fence.

## Correction under verification

The measurement artifact adds a private completion control plane. It freezes and awaits both synchronous receiver mutation handlers, then the independent issuer, before final snapshots, invariant queries, dataset resets or decision-clock advances. Each boundary uses a fresh fixture epoch. Outbound issuer calls retain the epoch of their originating receiver request. A late old-epoch delivery cannot mutate a resumed dataset. The control files are unique, bounded and private; no control endpoint or comparison switch is added to either product executable.

The historical executable has synchronous booking handlers and no detached issuer. Fully consumed responses acknowledge those business operations. Any unacknowledged exchange poisons that fixture, including one followed by a successful retry: the run becomes INCOMPLETE and the owned processes are stopped rather than reusing its dataset. Maintenance workers are disabled in all comparison arms.

The frozen request counts, arrival spacing, seeds, resources, deadlines, budgets, algorithms and gates remain unchanged. The updated collector is identified by its new source hash and explicit boundary metadata. A complete fresh repetition follows successful regressions and verification; the original observations are not repaired retroactively.

## Deferred minor

The pre-fence Ed25519/budget-off seed `2026111902` observed 19 logical slot-minutes, ten successful holds, six quota denials and four slot conflicts. Its other repetitions observed 18 slot-minutes, ten successes and ten quota denials. The live database clock can advance physically, and no per-hold interval trace establishes the cause of the difference. That causal investigation and additional trace remain deferred. The raw observation is preserved with its unresolved cause.

## Review scope rulings

- Production capacity and algorithm-only causation remain outside this local shared-host comparison. Its cost is that these observations cannot establish an isolated algorithm comparison or production SLA.
- The trust-cutover test exercises cryptographic verifier processes. Full HTTP writer-drain orchestration remains an operational requirement; its cost is the absence of automated proof that every in-flight HTTP writer was revoked.
- FIPS validation, post-quantum service transport and universal bot detection remain outside the delivered scope. Its cost is residual classical-channel compromise and many-account inventory abuse.
- Exact historical executable reproduction remains an external SHA-pinned prerequisite, present in the author's local environment. Its cost is that a new clone needs those bytes for the identical five-arm comparison.
