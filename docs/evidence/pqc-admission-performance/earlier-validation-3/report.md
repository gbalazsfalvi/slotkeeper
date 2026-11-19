# Slotkeeper signed-admission evidence

Result: **PASS**

Source SHA-256: `4287c576caaca0f376e05c4b1100798fa8a637c22ebf4d06c3ae1134dd7cb729`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | PASS | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=259} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=814} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=2005} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=6866} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=802} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=798} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=8172} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=1460} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=14078} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=16191, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=52, SQL_PEAK_WAITERS=6, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=2, SLOT_CONFLICTS=97} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=13730, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=27003, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=694} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=869} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
