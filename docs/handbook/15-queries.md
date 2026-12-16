# Which view should I trust?

The read surface exposes different levels of freshness. Pick the view according to the question. The same workspace prefix applies throughout this page.

| GET path | Query and meaning |
| --- | --- |
| rooms | Scoped room identities and configuration. Closing a room changes which new holds are allowed. |
| availability | Supply roomId and a local date. Returns the schedule, server time and watchability without another owner’s identity. |
| reservations/{id} | Current owned reservation. A foreign object returns 404. |
| my-bookings | Current actor, descending start then ID. Page starts at zero. Size defaults to 20 with a maximum of 50. |
| activity | Administrator ledger of successful transitions. This is the first place to check whether a state change committed. |
| analytics | Projection health, backlogs and recent aggregates. Check freshness before drawing conclusions. |
| events | Search up to 25 rows per page by room, member reference, kind, outcome or UTC interval. Includes rejection observations. |
| investigations | Up to 20 cases per page. Set observations=true to inspect observations outside the alert queue. |
| analytics/rankings | Date and review budget. Uses a shared eligible population across all four lists. |

## Example discrepancy

A cancellation appears under History but a search still finds only the hold. Confirm the workspace and UTC range, then trace the cancellation’s event ID. A pending indexing receipt or an unrefreshed projection can explain the result. Repeating the cancellation to repair a search view addresses the wrong component.

---

[WorkspaceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/WorkspaceController.java) · [JdbcBookingQueries.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/JdbcBookingQueries.java) · [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) · [contracts.ts](../../web/src/api/contracts.ts)
