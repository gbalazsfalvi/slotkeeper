import { act, fireEvent, render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import App from "../App";
import { selectAvailableSlot, server } from "../test/bookingFixture";
import type { FixtureOptions } from "../test/bookingFixture";

// Keep the clock under test control while flushing HTTP promises through React.
async function clickNow(button: HTMLElement) {
  await act(async () => {
    fireEvent.click(button);
  });
}

async function openTimedHold(options: FixtureOptions = {}) {
  vi.useFakeTimers({ toFake: ["performance", "setTimeout", "clearTimeout"] });
  const requests = server(options);
  await act(async () => {
    render(<App />);
  });
  await clickNow(
    screen.getByRole("button", { name: /12:00.*12:30.*available/i }),
  );
  await clickNow(screen.getByRole("button", { name: "Hold this time" }));
  expect(screen.getByRole("button", { name: "Confirm booking" })).toBeVisible();
  return requests;
}

async function advanceHold(milliseconds: number) {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(milliseconds);
  });
}

describe("Hold expiry across booking views", () => {
  it("never allows confirmation when the authoritative hold deadline has passed", async () => {
    server({ expired: true });
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    expect(
      await screen.findByText(/Your hold has expired/i),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("button", { name: "Confirm booking" }),
    ).not.toBeInTheDocument();
  });

  it("dismisses a release prompt at expiry without turning it into a cancellation", async () => {
    const requests = await openTimedHold();
    await clickNow(screen.getByRole("button", { name: "Release this hold" }));
    expect(
      screen.getByRole("dialog", { name: "Release this hold?" }),
    ).toBeVisible();
    await advanceHold(120_000);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(screen.getByText(/Your hold has expired/i)).toBeVisible();
    expect(
      screen.getByRole("button", { name: "Choose another time" }),
    ).toHaveFocus();
    expect(requests.some(({ url }) => url.endsWith("/cancel"))).toBe(false);
  });

  it("keeps keyboard focus on the selected release option as the countdown ticks", async () => {
    await openTimedHold();
    await clickNow(screen.getByRole("button", { name: "Release this hold" }));
    const keep = screen.getByRole("button", { name: "Keep hold" });
    keep.focus();
    await advanceHold(1_000);
    expect(keep).toHaveFocus();
  });

  it("keeps the original deadline while a release prompt covers the booking details", async () => {
    await openTimedHold();
    await clickNow(screen.getByRole("button", { name: "My bookings" }));
    const card = screen.getByRole("article");
    await clickNow(within(card).getByRole("button", { name: "View booking" }));
    const detail = screen.getByRole("dialog", {
      name: "Booking details",
    });
    await clickNow(
      within(detail).getByRole("button", { name: "Release hold" }),
    );
    await advanceHold(110_000);
    await clickNow(screen.getByRole("button", { name: "Keep hold" }));
    const reopened = screen.getByRole("dialog", { name: "Booking details" });
    expect(within(reopened).getByRole("status")).toHaveTextContent("0:10");
    await advanceHold(10_000);
    expect(
      within(reopened).queryByRole("button", { name: "Confirm booking" }),
    ).toBeNull();
    expect(within(card).getByText("Expired")).toBeVisible();
  });

  it("retires a hold on its card and closes a pending release at the same deadline", async () => {
    await openTimedHold();
    await clickNow(screen.getByRole("button", { name: "My bookings" }));
    const card = screen.getByRole("article");
    await clickNow(within(card).getByRole("button", { name: "Release hold" }));
    await advanceHold(119_750);
    expect(
      screen.getByRole("dialog", { name: "Release this hold?" }),
    ).toBeVisible();
    await advanceHold(250);
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(within(card).getByText("Expired")).toBeVisible();
    expect(
      within(card).getByRole("button", { name: "View booking" }),
    ).toHaveFocus();
    expect(
      within(card).queryByRole("button", { name: "Release hold" }),
    ).toBeNull();
  });

  it.each(["confirm", "cancel"] as const)(
    "uses a server expiry during %s in every booking view",
    async (action) => {
      await openTimedHold({ expireOn: action });
      await clickNow(screen.getByRole("button", { name: "My bookings" }));
      const card = screen.getByRole("article");
      await clickNow(
        within(card).getByRole("button", { name: "View booking" }),
      );
      const detail = screen.getByRole("dialog", {
        name: "Booking details",
      });
      if (action === "cancel") {
        await clickNow(
          within(detail).getByRole("button", { name: "Release hold" }),
        );
        await clickNow(
          within(screen.getByRole("dialog")).getByRole("button", {
            name: "Release hold",
          }),
        );
      } else {
        await clickNow(
          within(detail).getByRole("button", {
            name: "Confirm booking",
          }),
        );
      }
      expect(screen.getByRole("alert")).toHaveTextContent(/expired/i);
      expect(within(card).getByText("Expired")).toBeVisible();
      const current = screen.getByRole("dialog", { name: "Booking details" });
      expect(
        within(current).queryByRole("button", { name: "Confirm booking" }),
      ).toBeNull();
      await clickNow(
        within(current).getByRole("button", { name: "Close details" }),
      );
      await clickNow(screen.getByRole("button", { name: "Book a room" }));
      expect(screen.getByText(/Your hold has expired/i)).toBeVisible();
    },
  );

  it.each(["confirm", "cancel"] as const)(
    "blocks a late %s click even if the summary timer has not fired",
    async (action) => {
      const requests = await openTimedHold();
      if (action === "cancel") {
        await clickNow(
          screen.getByRole("button", { name: "Release this hold" }),
        );
      }
      const button = screen.getByRole("button", {
        name: action === "confirm" ? "Confirm booking" : "Release hold",
      });
      // A background tab can resume with an input event before a queued timer.
      vi.spyOn(performance, "now").mockReturnValue(120_000);
      fireEvent.click(button);
      await advanceHold(1000);
      expect(requests.some(({ url }) => url.endsWith("/" + action))).toBe(
        false,
      );
      expect(screen.getByText(/Your hold has expired/i)).toBeVisible();
    },
  );
});
