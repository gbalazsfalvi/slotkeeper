import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import App from "../App";
import { held, json, server } from "../test/bookingFixture";

function alertsFixture(watchable = true) {
  const requests = server();
  const original = globalThis.fetch;
  const actions: RequestInit[] = [];
  let watched = false;
  let state = "WATCHING";
  let reads = 0;
  let booked = true;
  vi.stubGlobal(
    "fetch",
    async (input: RequestInfo | URL, init: RequestInit = {}) => {
      const url = String(input);
      if (url.includes("/slot-alerts")) {
        if (init.method === "POST") {
          actions.push(init);
          watched = !url.endsWith("/dismiss");
          return watched
            ? json({ id: "watch-one" })
            : new Response(null, { status: 204 });
        }
        reads++;
        return json({
          enabled: true,
          limit: 8,
          items:
            watched && url.includes("/harbor/")
              ? [
                  {
                    id: "watch-one",
                    roomId: "oak",
                    roomName: "Oak",
                    startAt: held.startAt,
                    endAt: held.endAt,
                    state,
                    releasedAt: state === "OPEN" ? held.expiresAt : null,
                  },
                ]
              : [],
        });
      }
      const response = await original(input, init);
      if (!url.includes("/availability?")) return response;
      const body = await response.json();
      body.slots[0].availability = booked ? "BOOKED" : "AVAILABLE";
      body.slots[0].watchable = booked && watchable;
      return json(body);
    },
  );
  return {
    actions,
    requests,
    reads: () => reads,
    release(stillBooked = false) {
      booked = stillBooked;
      state = "OPEN";
    },
  };
}

describe("Slot alerts", () => {
  it("watches an occupied time, refreshes the inbox and dismisses with CSRF", async () => {
    const fixture = alertsFixture();
    render(<App />);
    await userEvent.click(
      await screen.findByRole("button", { name: /12:00.*notify me/i }),
    );
    expect(
      await screen.findByRole("button", { name: /12:00.*watching/i }),
    ).toBeInTheDocument();
    expect(JSON.parse(String(fixture.actions[0].body))).toEqual({
      roomId: "oak",
      startAt: held.startAt,
    });
    expect(new Headers(fixture.actions[0].headers).has("X-CSRF-TOKEN")).toBe(
      true,
    );
    await userEvent.click(screen.getByRole("button", { name: /slot alerts/i }));
    expect(await screen.findByText("Watching")).toBeVisible();
    await userEvent.click(
      screen.getByRole("button", { name: /stop watching/i }),
    );
    expect(await screen.findByText("No alerts yet")).toBeVisible();
    expect(new Headers(fixture.actions[1].headers).has("X-CSRF-TOKEN")).toBe(
      true,
    );
    expect(fixture.requests.some((r) => r.url.endsWith("/holds"))).toBe(false);
  });

  it.each([false, true])(
    "rechecks an opening before offering a hold, taken=%s",
    async (taken) => {
      const fixture = alertsFixture();
      render(<App />);
      await userEvent.click(
        await screen.findByRole("button", { name: /12:00.*notify me/i }),
      );
      await screen.findByRole("button", { name: /12:00.*watching/i });
      fixture.release(taken);
      const before = fixture.reads();
      await act(async () => {
        window.dispatchEvent(new Event("focus"));
      });
      await waitFor(() => expect(fixture.reads()).toBeGreaterThan(before));
      await userEvent.click(
        screen.getByRole("button", { name: /slot alerts/i }),
      );
      await userEvent.click(
        await screen.findByRole("button", { name: /check time/i }),
      );
      const target = await screen.findByRole("button", {
        name: taken ? /12:00.*booked/i : /12:00.*available/i,
      });
      await waitFor(() => expect(target).toHaveFocus());
      expect(
        screen.queryByRole("button", { name: "Hold this time" }),
      ).not.toBeInTheDocument();
      expect(fixture.requests.some((r) => r.url.endsWith("/holds"))).toBe(
        false,
      );
    },
  );

  it("stops automatic session touches while idle and resumes on focus", async () => {
    const fixture = alertsFixture();
    let elapsed = 100;
    vi.spyOn(performance, "now").mockImplementation(() => elapsed);
    const interval = vi.spyOn(window, "setInterval");
    render(<App />);
    await screen.findByRole("button", { name: /slot alerts/i });
    const tick = interval.mock.calls.find(([, delay]) => delay === 30000)?.[0];
    if (typeof tick !== "function") throw new Error("Missing inbox refresh");
    const start = fixture.reads();
    elapsed += 180000;
    await act(async () => {
      tick();
    });
    expect(fixture.reads()).toBe(start);
    await act(async () => {
      window.dispatchEvent(new Event("focus"));
    });
    expect(fixture.reads()).toBe(start + 1);
  });

  it("shows a clear limit and preserves the previous list when registration fails", async () => {
    const fixture = alertsFixture();
    const previous = globalThis.fetch;
    vi.stubGlobal(
      "fetch",
      async (input: RequestInfo | URL, init: RequestInit = {}) => {
        if (String(input).endsWith("/slot-alerts") && init.method === "POST")
          return json({ code: "QUOTA_EXCEEDED", status: 409 }, 409);
        return previous(input, init);
      },
    );
    render(<App />);
    await userEvent.click(
      await screen.findByRole("button", { name: /12:00.*notify me/i }),
    );
    expect(await screen.findByText(/alert list is full/i)).toBeVisible();
    expect(
      screen.getByRole("button", { name: /12:00.*notify me/i }),
    ).toBeEnabled();
    expect(fixture.actions).toHaveLength(0);
  });

  it("does not offer alerts for the caller's own booking", async () => {
    alertsFixture(false);
    render(<App />);
    expect(
      await screen.findByRole("button", { name: /12:00.*booked/i }),
    ).toBeDisabled();
    expect(
      screen.queryByRole("button", { name: /notify me/i }),
    ).not.toBeInTheDocument();
  });
});
