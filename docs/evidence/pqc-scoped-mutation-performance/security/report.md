# Slotkeeper signed-admission evidence

Result: **PASS**

Source SHA-256: `7c879772ba9f7564c8e282fa00c579761cf82911185e32d54ac9edc5fb28be5c`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | PASS | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=372} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=828} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=1194} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=6133} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=552} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=653} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=8668} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=906} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=17405} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=19770, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=46, SQL_PEAK_WAITERS=8, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=1, SLOT_CONFLICTS=98} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=17199, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=29319, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=846} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=1162} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
