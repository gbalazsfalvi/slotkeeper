# Two administrators, one decision

Two administrators open the same case at version zero. Both press Start. The service must record only one successful transition, even if both browsers initially show the same state.

![Opening is a rule-driven transition. Starting and closing are explicit administrator actions.](figures/review.svg)

## The compare-and-set boundary

The decision endpoint accepts a version and an action. A conditional update matches workspace, case, expected version, current state and retention horizon. A successful update increments the version and appends the review decision in the same transaction. The losing browser must refresh before acting on the current state.

| Input | Result |
| --- | --- |
| Version 0, START | OPEN becomes IN_REVIEW at version 1 |
| Version 1, EXPECTED | Closes with a legitimate explanation |
| Version 1, SUSPICIOUS | Records concern for review, with no booking sanction |
| Version 1, INCONCLUSIVE | Records uncertainty explicitly |

The forest response is accepted only for the matching observation and vector while its result remains missing. That limits the effect of delayed enrichment. Review dispositions never write reservation state. For a discrepancy, compare evidence time, model version, review version and the workspace separately.

---

[Decision.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Decision.java) · [DecisionTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/DecisionTest.java) · [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) · [Intelligence.tsx](../../web/src/admin/Intelligence.tsx)
