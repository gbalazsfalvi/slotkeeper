# Transaction setup: verified functional prerequisites

Code revision `0a1cbf5`, input `371f05d52ace29df9698c137b791789e8c6679441c933b5f1da1a383fdc0a460`, contains 263 measured inputs. These are functional prerequisites for a separate complete frozen performance comparison; they do **not** establish performance acceptance.

| Check | Actual result | Inspect |
| --- | --- | --- |
| Regression before correction | Two native tests failed only the setup-execution budget: expected 1, observed 2 in both cases | [Numeric RED/GREEN observations](regression-observations.json) |
| Regression after correction | Both tests pass: one setup execution, actual 5/10-second local limits, distinct session defaults restored after commit and rollback on the same backend | [Numeric observations](regression-observations.json) |
| Existing PostgreSQL booking class | 23/23 PASS; 25 native cases including the new focused regression | [Numeric observations](regression-observations.json) |
| Fresh strict verification | 225 Java tests, zero failures/errors/skips, 42 new XML reports, 18 React tests, all 70 Gradle tasks executed | [Derived counts and hashes](verification-observations.json), [provenance](security/provenance.json) |
| Security catalog | 15/15 PASS | [HTML](security/report.html), [JSON](security/report.json) |
| Real browser journeys | 8/8 PASS, retries disabled; desktop 13.7 s, mobile 10.7 s | [Original JSON](browser/report.json), [derived counts](verification-observations.json) |
| Documentation and formatting | Javadoc and Spotless PASS | [Regression observations](regression-observations.json) |

The production change combines two transaction-local timeout settings into one SQL statement. It retains all 5/10/15-second limits, authorization, replay, clock, locks, quotas, cryptography and resource ceilings. The [mechanism and attribution limits](../../research/2026-11-20-transaction-setup-correction.md) distinguish the demonstrated statement-count reduction from historical latency causation. The prior [complete 49/5 result](../pqc-observed-load-comparison/README.md) remains unchanged.

Original typed exporter files are copied byte-for-byte. Raw JUnit XML, browser logs, keys, permits, passwords, sessions and runtime directories stay private. [Inventory](sha256sums.txt) covers this snapshot; hashes are integrity aids, not independent host attestation.
