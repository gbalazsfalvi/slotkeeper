# Slotkeeper browser HTTP contract v1 with signed admission

Browser paths are same-origin. JSON uses UTF-8. Times are ISO 8601 UTC instants; workspace dates use its named zone. Use the [route inventory](handbook/atlas.md) to locate handlers and the [delivery log](DELIVERY.md) for observed checks.

## Optional intelligence profile

See the [workspace admin endpoints and concurrency contract](intelligence/README.md#http-contract). The existing activity endpoint continues to use committed PostgreSQL transitions.

## Session and CSRF

GET /api/session returns 200 with {"authenticated":false,"serverNow":"instant"} or {"authenticated":true,"user":{"id":"uuid","displayName":"Alex"},"serverNow":"instant"}. It never returns a password/hash/token. GET /api/workspaces requires authentication and returns {"items":[{"id":"uuid","name":"Harbor Works","timeZone":"Europe/Budapest","role":"MEMBER"}]}.

GET /api/csrf returns {"headerName":"X-CSRF-TOKEN","token":"opaque"}. This token is private runtime state and must never be copied to public evidence. Anonymous token/session creation is bounded separately at 60 requests per fixed minute per actual peer; normal authenticated refresh uses the existing session.

POST /api/session uses application/x-www-form-urlencoded with username and password and the CSRF header. Success 200 has the authenticated session view; bad credentials 401 have a fixed generic error. Login rotates the session identity. Fetch CSRF again after login. POST /api/logout with the current CSRF header returns 204, invalidates server session state and expires the cookie.

Cookie: SLOTKEEPER_SESSION; HttpOnly; SameSite=Lax; Path=/; idle timeout 30 minutes. Local HTTP uses Secure=false. Authentication credentials are never stored in browser localStorage.

## Rooms and availability

GET /api/workspaces/{workspaceId}/rooms returns {"items":[{"id":"uuid","workspaceId":"uuid","name":"Oak","description":"A quiet room.","enabled":true}]} for an authorized member.

Scoped admins can POST the collection with {"name":"Oak","description":"A quiet room."}, returning 201. PATCH /rooms/{roomId} accepts only name, description and enabled; at least one must be supplied. Names are 1–80 trimmed characters, descriptions 0–500. User-supplied owner/workspace/role/ID fields are forbidden. Mutations return the room view. At most 20 rooms exist per workspace, including disabled rooms; concurrent creations share a durable workspace guard.

GET /api/workspaces/{workspaceId}/availability?roomId={uuid}&date=YYYY-MM-DD returns:

~~~json
{
  "date": "2026-11-18",
  "timeZone": "Europe/Budapest",
  "serverNow": "2026-11-18T10:00:00Z",
  "room": {"id":"uuid","name":"Oak","enabled":true},
  "slots": [{"startAt":"2026-11-18T11:00:00Z","endAt":"2026-11-18T11:30:00Z","availability":"AVAILABLE","holdExpiresAt":null,"watchable":false}]
}
~~~

Availability values: AVAILABLE, HELD, BOOKED, UNAVAILABLE. It exposes no other user's identity. Dates are today through today+6 in the workspace zone. Local schedule is 09:00–17:00, daily, at 30-minute boundaries. Existing past slots remain unavailable. The durable database decision time is authoritative; the client countdown is advisory. `serverNow` is a nondecreasing booking timestamp, advanced from wall time through a persisted singleton fence. During a backward clock adjustment it may pause until wall time catches up. 120 timestamp seconds are not an unconditional physical-elapsed-time promise. See decisions/0005-durable-booking-time.md.

## Slot alerts

The availability field `watchable` is true only for another member's live hold or booking in an open room with a future start. It never contains an owner or reservation ID. Show the watch action only when the inbox also reports `enabled: true`.

All paths below start with `/api/workspaces/{workspace}`. The server derives the subscriber from the session. Both mutations require CSRF and count against the normal per-workspace mutation budget.

| Request | Successful result |
| --- | --- |
| `GET slot-alerts` | 200 with `enabled`, `limit` (8) and the caller's future `items`, ordered by start |
| `POST slot-alerts` with `{"roomId":"<uuid>","startAt":"<UTC instant>"}` | 200 with `{"id":"<watch uuid>"}`. Repeating the request for the same assignment returns the same ID |
| `POST slot-alerts/{id}/dismiss` with `{}` | 204. A missing, foreign, previously dismissed or replaced watch returns 404 |

Each item has `id`, `roomId`, `roomName`, `startAt`, `endAt`, `state` and nullable `releasedAt`. Times use UTC instants. The release time records the original booking event, not the consumer's processing time.

| State | Meaning |
| --- | --- |
| `WATCHING` | The original assignment still owns the slot |
| `PENDING` | That assignment ended and the alert is awaiting delivery |
| `OPEN` | The release was delivered and this read found a free slot |
| `TAKEN` | The release was delivered and another live assignment now owns the slot |
| `UNAVAILABLE` | The room is closed |

A new watch on a replacement assignment gets a new identity. At most eight future items count toward the limit, including delivered ones. A full inbox returns 409 `QUOTA_EXCEEDED`. Watching an available time, one's own assignment or a closed room returns 409 `INVALID_STATE`. Outside the booking window the normal schedule validation applies. No watch grants priority or consumes a signed booking approval.

Without a configured broker the feature reports disabled with an empty list and rejects writes with 503. A temporary outage with a configured broker leaves watch creation and booking available. See [delivery and recovery](SLOT_ALERTS.md).

## Reservation views and mutations

POST /api/workspaces/{workspaceId}/holds with {"roomId":"uuid","startAt":"2026-11-18T11:00:00Z"} and Idempotency-Key creates a hold. First creation 201; an authorized same-key same-input replay 200.

Fresh holds obtain an ML-DSA-65 permit over a separate authenticated service connection.
There is no browser permit field, upload step or algorithm option. Three distinct approved
intents per actor/workspace are allowed in a rolling ten decision minutes; cancellation,
abandonment and later slot conflicts do not refund approvals. An exact authorized committed
receipt remains recoverable during issuer outage and after permit expiry. The complete
trust, renewal, clock and one-use contract is in [Signed hold admission](ADMISSION.md).

POST /api/workspaces/{workspaceId}/reservations/{id}/confirm with empty JSON object and Idempotency-Key confirms an unexpired own hold. First transition 200 and harmless replay 200. POST /reservations/{id}/cancel with empty JSON object cancels an own HELD/CONFIRMED reservation; repeated own CANCELLED cancellation is harmless 200. Expired/invalid transitions 409. All paths include the same workspace prefix.

Every success returns:

~~~json
{
  "id": "uuid",
  "workspaceId": "uuid",
  "roomId": "uuid",
  "ownerId": "uuid",
  "startAt": "2026-11-18T11:00:00Z",
  "endAt": "2026-11-18T11:30:00Z",
  "status": "HELD",
  "createdAt": "2026-11-18T10:00:00Z",
  "expiresAt": "2026-11-18T10:02:00Z",
  "confirmedAt": null,
  "serverNow": "2026-11-18T10:00:00Z",
  "replayed": false
}
~~~

Status is HELD, CONFIRMED, CANCELLED or EXPIRED at the observed time. expiresAt records the original hold deadline even after confirmation; confirmedAt remains recorded after cancellation. A replay returns the same resource identity and current authorized state, not an invented historical status. No second business effect is applied.

Idempotency-Key must match `[A-Za-z0-9][A-Za-z0-9._:-]{7,127}`. Its scope is workspace, authenticated actor and operation. Fingerprint input has an explicit field order, normalized UUIDs/Instant values and operation name; duplicate JSON keys/unknown fields are rejected before canonicalization. A different validated request under a retained key returns 409 IDEMPOTENCY_CONFLICT. Records are retained for 30 days and at least until the linked slot has ended; an old request outside the booking horizon cannot recreate a past reservation after cleanup. Current authentication/authority and traffic admission precede receipt reuse.

GET /api/workspaces/{workspaceId}/reservations/{id} exposes an own scoped reservation; foreign ownership/workspace is 404. GET /api/workspaces/{workspaceId}/my-bookings?page=0&size=20 returns {"items":[reservationView],"page":0,"size":20,"hasMore":false}. page is 0–1000; size 1–50. Order is startAt descending then ID.

## Quotas and activity

At most two unexpired holds per actor/workspace. At most four successful confirmations per actor/workspace/slot-local-date. Cancellation does not refund that allowance. At most one active reservation owns a room slot.

GET /api/workspaces/{workspaceId}/activity?page=0&size=20 requires a scoped admin and returns {"items":[{"id":"uuid","kind":"CONFIRMED","reservationId":"uuid","actorId":"uuid","roomId":"uuid","occurredAt":"instant"}],"page":0,"size":20,"hasMore":false}. It contains successful product events only; private security diagnostics and credentials are excluded.

## Errors and admission

Stable error shape:

~~~json
{"type":"urn:slotkeeper:problem:slot-unavailable","title":"Slot unavailable","status":409,"code":"SLOT_UNAVAILABLE","detail":"This slot is no longer available. Choose another time.","requestId":"uuid"}
~~~

Codes: VALIDATION_ERROR 400, AUTHENTICATION_REQUIRED 401, INVALID_CREDENTIALS 401, FORBIDDEN 403, CSRF_INVALID 403, NOT_FOUND 404, SLOT_UNAVAILABLE 409, QUOTA_EXCEEDED 409, HOLD_EXPIRED 409, INVALID_STATE 409, IDEMPOTENCY_CONFLICT 409, PAYLOAD_TOO_LARGE 413, UNSUPPORTED_MEDIA_TYPE 415, RATE_LIMITED 429, RESOURCE_BUSY 503, SERVICE_UNAVAILABLE 503, INTERNAL_ERROR 500.

Signed-admission additions: ADMISSION_REJECTED 403 for unverifiable authority,
ADMISSION_EXPIRED 409 for authority that expired before the locked booking decision,
and ADMISSION_LIMITED 429 for the nonrefundable rolling approval budget. The latter
includes a bounded 1–600-second Retry-After hint. Keep the same idempotency key on
an ambiguous retry; choosing a new key creates a new intent and charge. Issuer,
clock, ledger or compute unavailability returns a bounded 503 for a fresh request.

A JDBC transaction-completion failure wrapped in TransactionSystemException returns SERVICE_UNAVAILABLE 503 even when the driver provides no SQLState. Completion failures already translated to data-access exceptions retain their documented category, including RESOURCE_BUSY 503 for transient resource failures. The write outcome can be unknown. Retry hold creation or confirmation with the original authorized scope, typed input and Idempotency-Key so a committed receipt resolves the result. A 503 does not establish that no write committed. For operations without an idempotency receipt, inspect current authorized state before attempting another write.

JSON bodies max 16 KiB; URL-form login fields are bounded before hashing; pagination/date/text limits above apply. Password input max 256 characters and username max 80. Reject malformed/duplicate/unknown fields without echoing the input. Login 20 attempts per actual peer per UTC fixed minute; authenticated mutations 60 per actor/workspace per UTC fixed minute. Rate decisions are atomic across app processes. A mutation scope is checked for current membership before a rate bucket is allocated; foreign workspace probes cannot create unbounded buckets. 429 includes Retry-After to the next window, at least one second. A fixed-window boundary can permit a burst spanning two windows; this is documented behavior, not a rolling-window claim. Ignore client-supplied Forwarded/X-Forwarded-For when deriving the peer.

## Local health/ownership marker

GET /actuator/health returns minimal health/readiness. GET /api/instance returns {"project":"Slotkeeper","instanceId":"uuid","mode":"LOCAL","version":"0.1.0"}. The instance marker prevents accidental tests against a different local process; it is not an authentication/security attestation. The runner also verifies process/container ownership and loopback target origin.


## Synthetic local identity seed

Development-only usernames: alex (Harbor member), morgan (Harbor admin), riley (Studio member), jordan (Studio admin and Harbor member). The local fixture password is Slotkeeper-Local-Only! for these synthetic accounts; it is not a production secret or an external-service credential. Membership is read from the database for each scope. Jordan's admin role in Studio does not grant admin access in Harbor. No real names/emails or external user records are imported.


## Internal admission service

The issuer is not a browser API. `POST /v1/hold-permits` accepts only a bounded typed `GrantRequest` over pinned mutual TLS from the two configured receiver identities. The fixed hold intent contains actor/workspace/room UUIDs, normalized start time and SHA-384 of the validated retry key. `allowRenewal` permits at most one renewal under the original immutable binding and charge window. There is no caller-selected algorithm, audience, action, issuer, key source or arbitrary metadata.

A successful service response is a bounded ASCII compact JWS (`application/jose`). Policy problems use `application/problem+json`. Required caller pins are checked after the mTLS handshake. The independent health identity may call `GET /health` and cannot mint authority. No issuer port is published by the normal Compose runtime.

The receiver treats missing/malformed/oversized authority, transport/ledger/clock failure and signature failure as closed failures; a browser cannot supply replacement authority to recover them. On an ambiguous result, retry the original typed hold/key so a committed authorized receipt can resolve the outcome. A retained receipt bypasses issuance, not current authentication, CSRF, raw admission, scope or ownership checks.
