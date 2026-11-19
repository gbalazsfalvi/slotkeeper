# Slotkeeper signed-admission evidence

Result: **PASS**

Source SHA-256: `aab58481234c4c2f4917490b278477574fe8def708df368bcf6ada2fe5e15fe8`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | PASS | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=464} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=1465} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=899} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=7918} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=409} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=499} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=13075} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=1375} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=16931} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=31482, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=108, SQL_PEAK_WAITERS=8, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=99} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=16780, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=27931, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=1078} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=1494} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
