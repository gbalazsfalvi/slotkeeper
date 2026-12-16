# What counts as evidence?

A successful HTTP response observes a boundary. A database assertion observes an effect. An independent control establishes whether the test would recognise the problem it claims to measure. A useful report states which of these it actually collected.

## An evidence ladder

| Question | Appropriate observation | Remaining uncertainty |
| --- | --- | --- |
| Does the rule reject equality at expiry? | Deterministic core test | No lock timing or process failure |
| Can simultaneous writers exceed capacity? | PostgreSQL race, distinct processes, assignment and event counts | Captures tested schedules only |
| Can an authorised replay recover? | Two receiver identities and the same receipt | Does not establish indefinite retention |
| Can a user understand the result? | Real browser journeys in desktop and mobile layouts | Limited devices and accessibility coverage |
| Can an experiment detect a known defect? | Separate synthetic teaching control | No general claim about external systems |

## Preserve the denominator

In the signed race, count actual verified intents at the barrier separately from early rejections and rolled-back timeouts. One winning row after a hundred offered requests tells little if only one reached the database. Keep physical request timing separate from experiments run on a controlled logical clock.

> Reporting rule · PASS requires the stated observations. FAIL preserves a violated criterion. ERROR records a failed execution. INCOMPLETE carries no successful verdict. A later successful build cannot reclassify an older comparison.

---

[ScenarioRunner.java](../../verification/src/main/java/io/github/gbalazsfalvi/slotkeeper/verification/ScenarioRunner.java) · [DatabaseStateProbe.java](../../verification/src/main/java/io/github/gbalazsfalvi/slotkeeper/verification/DatabaseStateProbe.java) · [EvidenceSafetyTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/EvidenceSafetyTest.java) · [Collections](../../docs/evidence/README.md)
