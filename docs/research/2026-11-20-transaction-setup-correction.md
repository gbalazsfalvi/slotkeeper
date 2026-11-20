# Transaction-local timeout setup correction

## Observed cost

`JdbcBookingUnitOfWork.execute` previously called `JdbcTemplate.execute` twice before invoking its business callback: one `SET LOCAL lock_timeout` and one `SET LOCAL statement_timeout`. Receipt-first authorization, a normal booking and the deliberate receipt fallback each use this unit of work, so they all paid that repeated setup cost. The fallback remains necessary to recover a concurrently committed receipt; it has not been removed.

A focused test uses real PostgreSQL 18.7, the runtime role, a one-position Hikari pool and transparent JDBC proxies that count application statement executions before business work. It queries actual server settings. Distinct session defaults of 3 and 7 seconds let the test detect a leaked 5/10-second transaction override. Matching backend IDs before, inside and after the transaction rule out a replaced connection hiding leakage. Both successful commit and deliberate rollback are covered. The old implementation produced the intended RED result: two executions instead of one in both cases; the other timeout/restoration assertions succeeded before the budget assertion.

## Correction

One SQL statement calls both `set_config` functions with `is_local=true`. The lock timeout remains 5 seconds, the statement timeout 10 seconds and the Spring transaction timeout 15 seconds. The [PostgreSQL configuration-functions documentation](https://www.postgresql.org/docs/18/functions-admin.html#FUNCTIONS-ADMIN-SET) specifies current-transaction scope for that boolean. The change does not alter migrations, role permissions, pools, approval budgets, cryptography, HTTP retries, deadlines, business locks, independent clock observations or atomic booking/replay semantics.

This regression establishes one fewer application-issued JDBC statement execution per unit of work. It does not count TCP packets, isolate the latency saved under another workload, or prove that this cost uniquely caused every historical failed gate. The complete frozen performance comparison remains a separate acceptance observation. Shared host capacity is not reserved and sequential arms are not an equal-load cryptographic microbenchmark.

## Verification

The focused regression and all 23 existing PostgreSQL booking tests passed (25 native cases), as did Javadoc and formatting. Fresh whole verification passed 225 Java results from 42 newly written XML reports, with no failures, errors or skips; 18 React tests and all 15 security categories passed, with all 70 Gradle tasks executed. Eight actual browser journeys passed with retries disabled (desktop 13.7 s, mobile 10.7 s). These observations share input `371f05d52ace29df9698c137b791789e8c6679441c933b5f1da1a383fdc0a460`. [Original typed exports and derived counts](../evidence/pqc-transaction-setup-correction/README.md) retain their actual scope. A new complete frozen performance collection is required; its result is not asserted in advance.
