# Slotkeeper signed-admission evidence

Result: **ERROR**

Source SHA-256: `666b84c27c9152515470267a2521ecc37b53b87d4414ae6bb4981110f2e23d95`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | ERROR | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=385} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=1044} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=1643} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=6611} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=920} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=716} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=9858} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=2023} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=16490} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=19893, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=61, SQL_PEAK_WAITERS=8, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=2, SLOT_CONFLICTS=97} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=16188, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=29927, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=930} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=1148} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
