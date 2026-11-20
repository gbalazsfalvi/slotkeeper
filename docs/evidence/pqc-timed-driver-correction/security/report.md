# Slotkeeper signed-admission evidence

Result: **PASS**

Source SHA-256: `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`

| Case | Result | Numeric observations |
| --- | --- | --- |
| Verification execution | PASS | {COMMANDS=1} |
| Strict signed profile | PASS | {TESTS=23, DURATION_MILLIS=495} |
| Official ML-DSA-65 vector | PASS | {TESTS=2, DURATION_MILLIS=1353} |
| Durable approval policy | PASS | {TESTS=5, DURATION_MILLIS=1191} |
| Pinned service identities | PASS | {TESTS=3, DURATION_MILLIS=7335} |
| Expiry after business locks | PASS | {TESTS=1, DURATION_MILLIS=837} |
| Single redemption and atomic rollback | PASS | {TESTS=1, DURATION_MILLIS=986} |
| Receipt recovery during issuer outage | PASS | {TESTS=2, DURATION_MILLIS=8826} |
| Nonrefundable HTTP policy | PASS | {TESTS=1, DURATION_MILLIS=1288} |
| Concurrent renewal and signing failure | PASS | {TESTS=2, DURATION_MILLIS=19398} |
| One hundred admitted intents across two JVMs | PASS | {TESTS=1, DURATION_MILLIS=22058, ADMITTED=100, WORKERS=2, EARLY_REJECTIONS=78, SQL_PEAK_WAITERS=8, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=100, REPLAYED=0, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=99} |
| Same grant across receiver JVMs | PASS | {TESTS=1, DURATION_MILLIS=19171, ADMITTED=2, WORKERS=2, EARLY_REJECTIONS=2, SQL_PEAK_WAITERS=2, OVERLAPPING_WORKERS=2, RESERVATIONS=1, RECEIPTS=1, REDEMPTIONS=1, EVENTS=1, INVARIANT_VIOLATIONS=0, CHARGED_INTENTS=1, REPLAYED=1, DATABASE_TIMEOUTS=0, SLOT_CONFLICTS=0} |
| Stopped and drained trust replacement | PASS | {TESTS=1, DURATION_MILLIS=34629, WORKERS=2, OLD_TRUST_ACCEPTED=2, REMOVED_TRUST_REJECTED=2, NEW_TRUST_ACCEPTED=2} |
| Protected replay horizon | PASS | {TESTS=2, DURATION_MILLIS=814} |
| Historical receipt compatibility | PASS | {TESTS=1, DURATION_MILLIS=1701} |

Only observed numeric fields are exported. Failed, unavailable and missing cases remain visible. Timing is physical unless a scenario explicitly declares logical decision time. This reference is not a certification.
