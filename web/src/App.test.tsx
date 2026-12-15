import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import App from "./App";

import {
  held,
  json,
  now,
  server,
  selectAvailableSlot,
} from "./test/bookingFixture";

describe("Slotkeeper product journeys with synthetic HTTP fixtures", () => {
  it("logs in with a CSRF token and refreshes it before any booking mutation", async () => {
    const requests = server({ anonymous: true });
    render(<App />);
    await userEvent.type(await screen.findByLabelText("Username"), "alex");
    await userEvent.type(
      screen.getByLabelText("Password"),
      "synthetic-password",
    );
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await screen.findByRole("button", { name: "Confirm booking" });
    const mutation = requests.find(({ url }) => url.endsWith("/holds"))!;
    expect(new Headers(mutation.init.headers).get("X-CSRF-TOKEN")).toBe(
      "synthetic-csrf-2",
    );
    expect(JSON.parse(String(mutation.init.body))).toEqual({
      roomId: "oak",
      startAt: held.startAt,
    });
    expect(mutation.init.credentials).toBe("same-origin");
  });

  it("clears a held reservation and changes role navigation when the workspace changes", async () => {
    server();
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await screen.findByRole("button", { name: "Confirm booking" });
    expect(
      screen.queryByRole("button", { name: "Manage rooms" }),
    ).not.toBeInTheDocument();
    await userEvent.selectOptions(screen.getByLabelText("Workspace"), "studio");
    await screen.findByRole("button", { name: /Ash.*Space to collaborate/i });
    expect(
      screen.queryByRole("button", { name: "Confirm booking" }),
    ).not.toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Manage rooms" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByText("Oak", { selector: ".summary-room" }),
    ).not.toBeInTheDocument();
  });

  it("refreshes availability and clears the selected time after a last-slot conflict", async () => {
    server({ conflict: true });
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "no longer available",
    );
    expect(
      await screen.findByRole("button", { name: /12:00.*12:30.*booked/i }),
    ).toBeDisabled();
    expect(
      screen.queryByRole("button", { name: "Hold this time" }),
    ).not.toBeInTheDocument();
  });

  it("completes hold, confirmation, personal booking inspection and cancellation", async () => {
    server();
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await userEvent.click(
      await screen.findByRole("button", { name: "Confirm booking" }),
    );
    expect(await screen.findByText("Your room is booked.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "My bookings" }));
    const card = await screen.findByRole("article", { name: /Oak.*12:00/i });
    expect(within(card).getByText("Confirmed")).toBeInTheDocument();
    await userEvent.click(
      within(card).getByRole("button", { name: "View booking" }),
    );
    const dialog = await screen.findByRole("dialog", {
      name: "Booking details",
    });
    expect(within(dialog).getByText(/reservation-one/)).toBeInTheDocument();
    await userEvent.click(
      within(dialog).getByRole("button", { name: "Close details" }),
    );
    await userEvent.click(
      within(card).getByRole("button", { name: "Cancel booking" }),
    );
    const confirmation = await screen.findByRole("dialog", {
      name: "Cancel this booking?",
    });
    await userEvent.click(
      within(confirmation).getByRole("button", { name: "Cancel booking" }),
    );
    expect(await within(card).findByText("Cancelled")).toBeInTheDocument();
  });

  it("shows an actionable rate-limit delay without clearing the selected time", async () => {
    server({ rateLimited: true });
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(/12 seconds/i);
    expect(
      screen.getByRole("button", { name: "Hold this time" }),
    ).toBeDisabled();
  });

  it("keeps room administration scoped and renders hostile-looking names literally", async () => {
    const requests = server({ admin: true });
    render(<App />);
    await userEvent.click(
      await screen.findByRole("button", { name: "Manage rooms" }),
    );
    await userEvent.click(screen.getByRole("button", { name: "Add room" }));
    await userEvent.type(
      screen.getByRole("textbox", { name: "Room name" }),
      "<img src=x onerror=alert(1)>",
    );
    await userEvent.type(
      screen.getByRole("textbox", { name: "Description" }),
      "Synthetic test room",
    );
    await userEvent.click(screen.getByRole("button", { name: "Create room" }));
    expect(
      await screen.findByRole("heading", {
        name: "<img src=x onerror=alert(1)>",
      }),
    ).toBeInTheDocument();
    expect(document.querySelector("img")).toBeNull();
    const request = requests.find(
      ({ init, url }) => init.method === "POST" && url.endsWith("/rooms"),
    )!;
    expect(JSON.parse(String(request.init.body))).toEqual({
      name: "<img src=x onerror=alert(1)>",
      description: "Synthetic test room",
    });
    await userEvent.click(screen.getByRole("button", { name: "Activity" }));
    expect(await screen.findByText("Booking confirmed")).toBeInTheDocument();
  });

  it("offers a retry when the service cannot be reached and invents no rooms", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockRejectedValue(new TypeError("synthetic network outage")),
    );
    render(<App />);
    expect(await screen.findByRole("alert")).toHaveTextContent(
      /cannot reach Slotkeeper/i,
    );
    expect(
      screen.getByRole("button", { name: "Try again" }),
    ).toBeInTheDocument();
    expect(screen.queryByText("Oak")).not.toBeInTheDocument();
  });

  it("returns to sign-in after a session expires during a workspace request", async () => {
    server();
    render(<App />);
    await selectAvailableSlot();
    vi.stubGlobal(
      "fetch",
      vi.fn(async () =>
        json(
          {
            status: 401,
            code: "AUTHENTICATION_REQUIRED",
            detail: "Sign in to continue.",
            requestId: "expired-session",
          },
          401,
        ),
      ),
    );
    await userEvent.click(screen.getByRole("button", { name: "My bookings" }));
    expect(await screen.findByLabelText("Username")).toBeInTheDocument();
    expect(screen.getByText(/Your session has ended/i)).toBeInTheDocument();
  });

  it("ignores an old workspace response after moving to another workspace", async () => {
    const requests = server();
    const originalFetch = globalThis.fetch;
    let release: ((value: Response) => void) | undefined;
    vi.stubGlobal(
      "fetch",
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        if (String(input).startsWith("/api/workspaces/harbor/availability"))
          return new Promise<Response>((resolve) => {
            release = resolve;
          });
        return originalFetch(input, init);
      }),
    );
    render(<App />);
    await waitFor(() => expect(release).toBeDefined());
    await userEvent.selectOptions(screen.getByLabelText("Workspace"), "studio");
    await screen.findByRole("button", { name: /Ash.*Space to collaborate/i });
    await act(async () => {
      release!(
        json({
          date: "2026-11-18",
          timeZone: "Europe/Budapest",
          serverNow: now,
          room: { id: "oak", name: "Old room", enabled: true },
          slots: [],
        }),
      );
    });
    expect(screen.queryByText("Old room")).not.toBeInTheDocument();
    expect(requests.some(({ url }) => url.includes("/studio/rooms"))).toBe(
      true,
    );
  });

  it("updates the booking summary after cancellation from My bookings", async () => {
    server();
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await userEvent.click(
      await screen.findByRole("button", { name: "Confirm booking" }),
    );
    await screen.findByText("Your room is booked.");
    await userEvent.click(screen.getByRole("button", { name: "My bookings" }));
    const card = await screen.findByRole("article", { name: /Oak.*12:00/i });
    await userEvent.click(
      within(card).getByRole("button", { name: "Cancel booking" }),
    );
    const dialog = await screen.findByRole("dialog", {
      name: "Cancel this booking?",
    });
    await userEvent.click(
      within(dialog).getByRole("button", { name: "Cancel booking" }),
    );
    await within(card).findByText("Cancelled");
    await userEvent.click(screen.getByRole("button", { name: "Book a room" }));
    expect(
      await screen.findByText("Your booking has been cancelled."),
    ).toBeInTheDocument();
    expect(screen.queryByText("Your room is booked.")).not.toBeInTheDocument();
  });

  it("keeps the rate-limit pause when the user changes the selected day", async () => {
    server({ rateLimited: true });
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await screen.findByRole("alert");
    await userEvent.click(screen.getByRole("button", { name: "Next day" }));
    await selectAvailableSlot();
    expect(
      screen.getByRole("button", { name: "Hold this time" }),
    ).toBeDisabled();
  });

  it("labels the selected day's time offset across a daylight-saving boundary", async () => {
    server();
    const originalFetch = globalThis.fetch;
    vi.stubGlobal(
      "fetch",
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url === "/api/session")
          return Promise.resolve(
            json({
              authenticated: true,
              user: { id: "alex", displayName: "Alex" },
              serverNow: "2026-10-24T10:00:00Z",
            }),
          );
        if (url.includes("/availability?")) {
          const day = new URL(url, "http://synthetic.invalid").searchParams.get(
            "date",
          );
          return Promise.resolve(
            json({
              date: day,
              timeZone: "Europe/Budapest",
              serverNow: "2026-10-24T10:00:00Z",
              room: { id: "oak", name: "Oak", enabled: true },
              slots: [
                {
                  startAt: `${day}T11:00:00Z`,
                  endAt: `${day}T11:30:00Z`,
                  availability: "AVAILABLE",
                  holdExpiresAt: null,
                },
              ],
            }),
          );
        }
        return originalFetch(input, init);
      }),
    );
    render(<App />);
    await screen.findByText("GMT+2");
    await userEvent.click(screen.getByRole("button", { name: "Next day" }));
    expect(await screen.findByText("GMT+1")).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: /12:00.*12:30.*available/i }),
    ).toBeInTheDocument();
  });

  it("ignores a late booking detail response after a different booking is opened", async () => {
    server();
    const originalFetch = globalThis.fetch;
    const second = {
      ...held,
      id: "reservation-two",
      startAt: "2026-11-18T12:00:00Z",
      endAt: "2026-11-18T12:30:00Z",
    };
    let release: ((value: Response) => void) | undefined;
    vi.stubGlobal(
      "fetch",
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.includes("/my-bookings?"))
          return Promise.resolve(
            json({ items: [held, second], page: 0, size: 20, hasMore: false }),
          );
        if (url.endsWith("/reservations/reservation-one"))
          return new Promise<Response>((resolve) => {
            release = resolve;
          });
        if (url.endsWith("/reservations/reservation-two"))
          return Promise.resolve(json(second));
        return originalFetch(input, init);
      }),
    );
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(screen.getByRole("button", { name: "My bookings" }));
    const firstCard = await screen.findByRole("article", {
      name: /Oak.*12:00/i,
    });
    await userEvent.click(
      within(firstCard).getByRole("button", { name: "View booking" }),
    );
    await screen.findByRole("dialog", { name: "Booking details" });
    await userEvent.click(
      screen.getByRole("button", { name: "Close details" }),
    );
    const secondCard = screen.getByRole("article", { name: /Oak.*13:00/i });
    await userEvent.click(
      within(secondCard).getByRole("button", { name: "View booking" }),
    );
    const dialog = await screen.findByRole("dialog", {
      name: "Booking details",
    });
    await within(dialog).findByText("reservation-two");
    await act(async () => {
      release!(json(held));
    });
    expect(within(dialog).getByText("reservation-two")).toBeInTheDocument();
    expect(
      within(dialog).queryByText("reservation-one"),
    ).not.toBeInTheDocument();
  });
});
