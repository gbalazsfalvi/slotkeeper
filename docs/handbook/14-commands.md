# A client contract for booking

Paths on this page are relative to `/api/workspaces/{workspace}/`. Browser mutations require the current session and CSRF header. JSON commands accept only the documented fields.

## Create and recover a hold

```
POST holds
Idempotency-Key: demo.hold.0031
Content-Type: application/json

{"roomId":"2c20c190-2267-4e8e-a6cd-11f8d95655b8",
 "startAt":"2026-12-17T08:00:00Z"}
```

The example omits private headers. Substitute a live room ID, an available future start and a unique key. HTTP 201 means created. A matching committed replay returns 200 with the current view and `replayed` set. The caller cannot submit an owner, a role or a permit.

| Method and path | Body and contract |
| --- | --- |
| POST reservations/{id}/confirm | Empty object and retry key. A successful confirmation returns 200. |
| POST reservations/{id}/cancel | Empty object. Repeating an owned cancellation is harmless. |
| POST rooms | Administrator supplies name and description. Creation returns 201. The workspace limit is 20 including disabled rooms. |
| PATCH rooms/{id} | At least one of name, description or enabled. The name is trimmed and limited to 80 characters. |

## Read the problem code

A 409 can mean capacity conflict, expired authority, an exhausted quota or changed retry input. A 429 can reflect a rate window or a grant limit. Honour Retry-After. A 503 may leave a request outcome uncertain. Resolve it with the original identity. Correlate support reports by request ID and stable code.

---

[ReservationController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/ReservationController.java) · [RoomController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/RoomController.java) · [ApiProblems.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/security/ApiProblems.java) · [API.md](../../docs/API.md)
