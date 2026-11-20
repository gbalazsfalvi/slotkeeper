# Slotkeeper signed-admission evidence

Result: **PASS**

Source SHA-256: `371f05d52ace29df9698c137b791789e8c6679441c933b5f1da1a383fdc0a460`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | PASS | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=384} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=862} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=960} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=6172} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=473} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=541} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=9551} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=1170} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=14898} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=17674, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=61, SQL_PEAK_WAITERS=3, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=99} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=14734, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=29499, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=880} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=1351} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
