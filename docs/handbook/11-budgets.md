# Four limits, four different costs

A held slot, a signed approval, an HTTP attempt and a busy CPU are different resources. Returning one of them does not automatically replenish the others.

| Resource | Scope and window | Consequence |
| --- | --- | --- |
| Request work | 20 login attempts and 60 anonymous CSRF requests per peer in separate fixed minutes. 60 mutations per actor and workspace per minute. | Excess calls receive a bounded retry hint. |
| Admission compute | Two concurrent jobs per process with one reserved per configured workspace. No waiting queue. | A saturated dependency can refuse fresh work. |
| Grant budget | Three distinct approvals per actor and workspace in the preceding 600 decision seconds. | Charged even if the room becomes unavailable. |
| Room capacity | Two unexpired holds per actor and workspace. Four successful confirmations per slot-local date in that scope. | Cancellation frees a slot, while the confirmation count remains. |

## Worked example

A member tries three distinct occupied slots. Suppose the issuer approves each intent and each subsequent booking transaction reports contention. There are zero new active holds and three charges. A fourth, now-free slot can still return `ADMISSION_LIMITED`. This is a real availability cost of the policy.

## Renewal and retention

A permit lasts at most 30 decision seconds. An expired identical intent can renew once within its original charge window with the same nonce. Redemption protection lasts at least ten decision minutes. Grant cleanup targets 24 decision hours. A late cleanup may keep more history. It cannot confer fresh authority.

---

[JdbcRateLimiter.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/security/JdbcRateLimiter.java) · [WorkspaceCapacity.java](../../admission-protocol/src/main/java/io/github/gbalazsfalvi/slotkeeper/permit/WorkspaceCapacity.java) · [ApprovalBudget.java](../../issuer/src/main/java/io/github/gbalazsfalvi/slotkeeper/issuer/ApprovalBudget.java) · [BookingPolicy.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/BookingPolicy.java)
