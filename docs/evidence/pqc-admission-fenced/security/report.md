# Slotkeeper signed-admission evidence

Result: **PASS**

Source SHA-256: `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | PASS | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=345} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=1012} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=1330} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=5650} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=547} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=487} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=19217} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=8753} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=15040} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=22453, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=64, SQL_PEAK_WAITERS=9, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=99} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=14849, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=27191, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=811} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=6632} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
