import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { vi } from "vitest";

// Synthetic HTTP fixtures exercise the browser boundary, never real availability.
export const now = "2026-11-18T10:00:00Z";
const harbor = {
  id: "harbor",
  name: "Harbor Works",
  timeZone: "Europe/Budapest",
  role: "MEMBER",
};
const studio = {
  id: "studio",
  name: "Studio North",
  timeZone: "Europe/Budapest",
  role: "WORKSPACE_ADMIN",
};
const oak = {
  id: "oak",
  workspaceId: "harbor",
  name: "Oak",
  description: "A quiet room.",
  enabled: true,
};
const ash = {
  id: "ash",
  workspaceId: "studio",
  name: "Ash",
  description: "Space to collaborate.",
  enabled: true,
};
export const held = {
  id: "reservation-one",
  workspaceId: "harbor",
  roomId: "oak",
  ownerId: "alex",
  startAt: "2026-11-18T11:00:00Z",
  endAt: "2026-11-18T11:30:00Z",
  status: "HELD",
  createdAt: now,
  expiresAt: "2026-11-18T10:02:00Z",
  confirmedAt: null,
  serverNow: now,
  replayed: false,
};
export const json = (
  body: unknown,
  status = 200,
  headers: Record<string, string> = {},
) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", ...headers },
  });

export interface FixtureOptions {
  anonymous?: boolean;
  conflict?: boolean;
  expired?: boolean;
  expireOn?: "confirm" | "cancel";
  refreshedSlot?: "BOOKED" | "HELD" | "AVAILABLE";
  lostReceipt?: "network" | "unavailable";
  rateLimited?: boolean;
  admin?: boolean;
}

export function server(options: FixtureOptions = {}) {
  let loggedIn = !options.anonymous;
  let csrfReads = 0;
  let booking: Record<string, unknown> | undefined;
  let conflict = false;
  let availabilityReads = 0;
  let committedKey: string | null = null;
  const rooms = [options.admin ? { ...oak } : oak];
  const requests: { url: string; init: RequestInit }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (input: RequestInfo | URL, init: RequestInit = {}) => {
      const url = String(input);
      const method = init.method ?? "GET";
      requests.push({ url, init });
      if (url === "/api/csrf")
        return json({
          headerName: "X-CSRF-TOKEN",
          token: `synthetic-csrf-${++csrfReads}`,
        });
      if (url === "/api/session" && method === "GET")
        return json(
          loggedIn
            ? {
                authenticated: true,
                user: { id: "alex", displayName: "Alex" },
                serverNow: now,
              }
            : { authenticated: false, serverNow: now },
        );
      if (url === "/api/session" && method === "POST") {
        const headers = new Headers(init.headers);
        if (
          headers.get("X-CSRF-TOKEN") !== "synthetic-csrf-1" ||
          String(init.body) !== "username=alex&password=synthetic-password"
        ) {
          return json(
            {
              status: 403,
              code: "CSRF_INVALID",
              detail: "Please refresh and try again.",
              requestId: "synthetic",
            },
            403,
          );
        }
        loggedIn = true;
        return json({
          authenticated: true,
          user: { id: "alex", displayName: "Alex" },
          serverNow: now,
        });
      }
      if (url === "/api/logout") {
        loggedIn = false;
        return new Response(null, { status: 204 });
      }
      if (url === "/api/workspaces")
        return json({
          items: [
            options.admin ? { ...harbor, role: "WORKSPACE_ADMIN" } : harbor,
            studio,
          ],
        });
      if (url === "/api/workspaces/harbor/rooms" && method === "GET")
        return json({ items: rooms });
      if (url === "/api/workspaces/studio/rooms") return json({ items: [ash] });
      if (url.endsWith("/slot-alerts"))
        return json({ enabled: false, limit: 8, items: [] });
      if (
        url.startsWith("/api/workspaces/") &&
        url.includes("/availability?")
      ) {
        const studioScope = url.includes("/studio/");
        const refreshed =
          ++availabilityReads > 1 ? options.refreshedSlot : undefined;
        return json({
          date: "2026-11-18",
          timeZone: "Europe/Budapest",
          serverNow: now,
          room: studioScope
            ? { id: "ash", name: "Ash", enabled: true }
            : { id: "oak", name: "Oak", enabled: true },
          slots: [
            {
              startAt: held.startAt,
              endAt: held.endAt,
              availability: conflict ? "BOOKED" : (refreshed ?? "AVAILABLE"),
              holdExpiresAt: refreshed === "HELD" ? held.expiresAt : null,
            },
          ],
        });
      }
      if (url.endsWith("/holds")) {
        const headers = new Headers(init.headers);
        if (!headers.get("Idempotency-Key") || !headers.get("X-CSRF-TOKEN")) {
          return json(
            {
              code: "VALIDATION_ERROR",
              detail: "Required request headers missing.",
            },
            400,
          );
        }
        if (options.rateLimited)
          return json(
            {
              code: "RATE_LIMITED",
              status: 429,
              detail: "Too many requests.",
              requestId: "limit",
            },
            429,
            { "Retry-After": "12" },
          );
        if (options.conflict) {
          conflict = true;
          return json(
            {
              code: "SLOT_UNAVAILABLE",
              status: 409,
              detail: "This slot is no longer available. Choose another time.",
              requestId: "conflict",
            },
            409,
          );
        }
        if (url === "/api/workspaces/studio/holds") {
          booking = {
            ...held,
            id: "studio-hold",
            workspaceId: studio.id,
            roomId: ash.id,
          };
          return json(booking, 201);
        }
        booking = options.expired ? { ...held, expiresAt: now } : { ...held };
        if (options.lostReceipt) {
          if (!committedKey) {
            committedKey = headers.get("Idempotency-Key");
            if (options.lostReceipt === "unavailable")
              return json({ status: 503, code: "SERVICE_UNAVAILABLE" }, 503);
            throw new TypeError("Synthetic lost receipt after commit");
          }
          return committedKey === headers.get("Idempotency-Key")
            ? json({ ...booking, replayed: true })
            : json({ status: 409, code: "SLOT_UNAVAILABLE" }, 409);
        }
        return json(booking, 201);
      }
      if (options.expireOn && url.endsWith("/" + options.expireOn)) {
        booking = { ...held, status: "EXPIRED", serverNow: held.expiresAt };
        return json(
          { status: 409, code: "HOLD_EXPIRED", requestId: "expiry" },
          409,
        );
      }
      if (url.endsWith("/confirm")) {
        booking = { ...held, status: "CONFIRMED", confirmedAt: now };
        return json(booking);
      }
      if (url.endsWith("/cancel")) {
        booking = { ...held, status: "CANCELLED" };
        return json(booking);
      }
      if (url.includes("/my-bookings?"))
        return json({
          items: booking ? [booking] : [],
          page: 0,
          size: 20,
          hasMore: false,
        });
      if (url.endsWith("/reservations/reservation-one"))
        return json(booking ?? held);
      if (url.endsWith("/analytics")) return json({ enabled: false });
      if (url.includes("/activity?"))
        return json({
          items: [
            {
              id: "event-one",
              kind: "CONFIRMED",
              reservationId: "reservation-one",
              actorId: "alex",
              roomId: "oak",
              occurredAt: now,
            },
          ],
          page: 0,
          size: 20,
          hasMore: false,
        });
      if (url === "/api/workspaces/harbor/rooms" && method === "POST") {
        const input = JSON.parse(String(init.body));
        const created = { ...oak, ...input, id: "created-room" };
        rooms.push(created);
        return json(created, 201);
      }
      if (url.includes("/rooms/") && method === "PATCH")
        return json({ ...oak, ...JSON.parse(String(init.body)) });
      throw new Error(`Unmatched synthetic request: ${method} ${url}`);
    }),
  );
  return requests;
}

export async function selectAvailableSlot() {
  const slot = await screen.findByRole("button", {
    name: /12:00.*12:30.*available/i,
  });
  await userEvent.click(slot);
}
