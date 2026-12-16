# Recovering a session safely

The browser owns selections and pending interactions. The server owns identity, role, time and the resulting reservation. A visible countdown is an estimate of the next server decision.

## Session choreography

1. Read `GET /api/session` and acquire a CSRF token from `GET /api/csrf`. Use the returned header name for state changes.
2. Submit `POST /api/session` as form data. The authenticated session changes identity. Acquire a fresh CSRF token after login. Load `GET /api/workspaces` and present roles in their actual workspace.
3. Display availability in the workspace zone. A room, day or time change replaces the current booking intent. Re-selecting the same choice preserves its pending retry key.
4. Send `POST /api/logout` with the current CSRF header. Successful logout returns 204 and invalidates server session state.

## A reload is a recovery boundary

If an error interrupts the create response, preserve the original intent while the page remains open. On reload, begin with My bookings. Generating a new key and resending immediately can consume another approval even if the first request succeeded.

The session cookie is HTTP-only, SameSite Lax and scoped to the root path. Local HTTP uses Secure disabled and a 30-minute idle timeout. Spring Session JDBC makes the authenticated session available to both receivers. Current membership is still evaluated for the selected workspace.

> Regression check · Exercise the same retry across the gateway, switch workspace, then return to the original view. Verify identity and data scope separately. A surviving session does not imply a surviving permission.

---

[SessionProvider.tsx](../../web/src/session/SessionProvider.tsx) · [client.ts](../../web/src/api/client.ts) · [AvailabilityView.tsx](../../web/src/reservations/AvailabilityView.tsx) · [holdRecovery.test.tsx](../../web/src/reservations/holdRecovery.test.tsx)
