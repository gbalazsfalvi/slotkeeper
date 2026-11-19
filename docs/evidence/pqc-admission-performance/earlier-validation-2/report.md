# Slotkeeper signed-admission evidence

Result: **ERROR**

Source SHA-256: `47f002cae846f72aee7668bda1a675848ba3a9ad4b48eb53124ae7b4ed722b02`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | ERROR | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=279} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=622} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=1123} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=5912} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=908} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=908} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=19806} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=11498} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=27201} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=29958, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=66, SQL_PEAK_WAITERS=8, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=99} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=27068, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=1, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=33994, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=801} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=6649} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
