# Slot alerts

A member needs Maple at 10:00. Another person has a temporary hold. Instead of repeatedly checking the calendar, the member selects **Notify me**. A watch lasts through confirmation. A cancellation or the end of an unconfirmed hold produces an in-app alert. The member can then check the time and decide whether to book.

## Try it in two browsers

Use a fresh, disposable local launch if you plan to repeat the demo. These accounts use the normal signed approval budget. The project launcher provisions its own private broker, issuer and database.

```powershell
./slotkeeper.ps1 up
```

On Linux use `./slotkeeper.sh up`. Open the URL printed by the launcher in two independent browser profiles. Two tabs with the same cookie jar share a login.

1. In the first browser sign in as **alex**, choose Harbor Works, tomorrow and an available time. Select **Hold this time**.
2. In the second browser sign in as **morgan**. Open the same room and day. Refresh availability if the page was already open. Select the time marked **On hold · Notify me**. Open **Slot alerts**.
3. In the first browser release the hold, let the two-minute timer elapse, or confirm and then cancel the booking. Confirmation by itself keeps the watch active.
4. In the second browser wait for **Open now**. **Check time** returns to the calendar and focuses the refreshed slot. Only an explicit booking action starts the normal hold flow.
5. If someone got there first, the list shows **Taken again**. Check the time to watch the new assignment, or dismiss the old entry. A watch disappears when the slot starts.

The inbox refreshes every five seconds with watches, every thirty seconds when empty and on return to a visible tab. Automatic polling pauses when hidden or after three minutes without interaction. Manual refresh is available. The [HTTP contract](API.md#slot-alerts) lists the states and limits.

## Why a stream here?

Booking is synchronous. Delivery can wait. A release must survive a broker restart, a slow subscriber and a receiver crash. The simplest single-process implementation would read a database queue directly. This implementation deliberately exercises a broker boundary so that two receivers can share the delivery workload, restart independently and replay a partition without repeating the user-visible effect. PostgreSQL still decides who may see the alert and whether the slot is available.

```mermaid
sequenceDiagram
    participant A as Owner
    participant D as PostgreSQL
    participant P as Publisher
    participant K as Kafka
    participant C as Consumer group
    participant W as Watcher
    W->>D: Register under actor and slot locks
    A->>D: Cancel via authenticated API
    D->>D: Release slot, append event and enqueue together
    D-->>A: Cancellation committed
    P->>D: Claim a due event and commit the lease
    P->>K: Publish slot ID and event ID
    K->>C: Deliver partition records
    C->>D: Resolve eligible watchers and retire the signal atomically
    C->>K: Commit offsets after database success
    W->>D: Read inbox via API with current availability
```

### Data contract

| Property | Value |
| --- | --- |
| Topic | `slotkeeper.slot-released.v1` |
| Key | Canonical lowercase ASCII UUID of the slot, 36 bytes |
| Value | Canonical lowercase ASCII UUID of the committed release event, 36 bytes |
| Partitions | 3, keyed by slot |
| Consumer group | `slotkeeper.alert-inbox.v1` |
| Local topology | One KRaft broker, replication factor 1, project-owned storage, no host port |
| Topic retention | 24 hours with one-hour segments, subject to Kafka cleanup scheduling |
| Publisher | Idempotent producer, all in-sync replicas acknowledge, one outstanding send per receiver |
| Consumer | Earliest offset for a new group, explicit commits after handling a batch of at most 8 |

No room names, usernames, reservation IDs, cookies, permits, email addresses or subscriber lists travel in the message. There are no custom headers. A format change requires a new versioned topic. Independent publishers can race. The consumer does not assume chronological arrival.

### Failure semantics

- **Registration versus release.** Registration locks the actor, room and slot using the existing booking order. Either the watch exists before the releasing transaction observes its audience, or the registering caller must evaluate the replacement state. Registering an alert does not call the issuer.
- **No audience.** The V005 trigger only queues a terminal booking event with a matching pending watch. The trigger runs in the booking transaction, including expiry handled during another hold. A rollback removes the signal along with the release.
- **Producer crash or broker loss.** Publishers claim due signals using `FOR UPDATE SKIP LOCKED`. The 30-second lease commits before the Kafka call. The entry stays recoverable even after a producer acknowledgement. Only consumption or retirement removes it. Kafka time does not affect hold expiry.
- **Consumer crash.** Applying the release and deleting the outbox entry are a single SQL statement. A failed statement leaves the entry available. A failed offset commit can replay the batch, but a second delivery has no outstanding entry to consume. A malformed record is counted and skipped. A valid but unknown key/event pair cannot select recipients.
- **Changed authority or availability.** Delivery joins live memberships and enabled users. The inbox rechecks membership and the current slot assignment. Dismissal is scoped to the subscriber and specific watch ID. An old release cannot be applied to a replacement watch.
- **Outage past the slot.** Reads exclude past starts. Bounded maintenance retires up to 200 past watches and 200 past outbox entries per calendar sweep. The immutable booking history is preserved.

The transport is at least once while the slot is relevant and the services recover. The inbox mutation is idempotent. There is no distributed transaction across Kafka and PostgreSQL. There is no priority queue, automatic hold, email, SMS or push notification outside the application.

### Verification

The [local evidence collection](evidence/slot-alerts/README.md) includes the observed broker interruption, consumer reassignment, full stack restart and separate JSON Lines files for both trials.

Run the standard locked verification from a clean checkout with local Docker available. The real-broker tests start independent Kafka containers and verify the API across receivers. A second consumer reads the actual wire, then the test injects a malformed value followed by a duplicate and checks the delivery counters.

The rollback test temporarily adds a constraint in disposable PostgreSQL that rejects inbox delivery. Cancellation still succeeds. The test reads the consumer group's offsets directly from Kafka and verifies zero progress, one queued release and a pending watch. After removing the constraint it expects one publication, one visible delivery, one committed offset and an empty outbox.

```powershell
./slotkeeper.ps1 verify
```

For the two-browser journey, start the Compose product in a fresh checkout and install the matching Playwright Chromium runtime. Use the launcher port for `SLOTKEEPER_BASE_URL` if you selected a different one. The test checks the local instance marker before signing in.

```powershell
./slotkeeper.ps1 up
npm run test:alerts --prefix web
```

For a longer observation use a separate disposable launch with its own untouched synthetic budgets. Run this command from the project root. It uses three separate HTTP sessions, registers each watch twice, checks both deliveries, dismisses both entries and verifies terminal reservation state. The first cycle is immediate. Further cycles start at five-minute intervals. With 21 cycles the last starts after 100 minutes. Outputs are bounded JSON lines without request bodies or session secrets.

```sh
node scripts/slot-alerts-soak.mjs --run 21 > .local/alert-trial.jsonl 2>&1
node scripts/slot-alerts-report.mjs 21 .local/alert-trial.jsonl
node --test scripts/tests/slot-alerts-report.test.mjs
```

The observation deliberately leaves normal admission and clock rules in place. It stops at the first error. Use a fresh fixture if a previous run has already consumed the allowance. Measurements include local HTTP and polling time. They are not broker throughput or an end-user latency guarantee.

Use the same planned count in both commands and a new filename for each trial. The report checks for ordered pairs of watching and result rows, two client observations per cycle and the expected three-mode rotation. It returns a nonzero exit code for a failed, unreadable or incomplete trial. Its median covers all observations including any recovery delays. The file format check does not authenticate the source or prove a service level.

### Operations

Look for `slotkeeper.alerts.published`, `delivered`, `ignored`, `invalid` and `restarts` under the same prefix in the internal Micrometer registry. Only restarts have a role tag. The metrics contain no per-member labels and there is no new public management endpoint.

- A growing `slot_alert_outbox` count with no deliveries warrants checking the receiver and broker logs. Publisher acknowledgements alone cannot establish inbox delivery.
- A startup metadata warning can occur while the producer creates the topic. A persistent failure warrants checking the private broker address and topic permissions.
- Disabling the endpoint in a standalone fixture hides the inbox and rejects writes. In normal Compose both receivers share the same broker, database and group. The broker and database volumes survive the ordinary launcher shutdown.

The local broker is a single point of interruption. Read [the threat model](THREAT_MODEL.md#slot-alert-boundary) before considering any external use.
