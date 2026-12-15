import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import App from "../App";
import { selectAvailableSlot, server } from "../test/bookingFixture";

describe("Booking availability and manual retries", () => {
  it("waits for a requested availability refresh before sending a fresh hold", async () => {
    const requests = server();
    render(<App />);
    await selectAvailableSlot();
    const original = globalThis.fetch;
    let finish!: () => void;
    const pending = new Promise<void>((resolve) => {
      finish = resolve;
    });
    vi.stubGlobal(
      "fetch",
      async (input: RequestInfo | URL, init?: RequestInit) => {
        if (String(input).includes("/availability?")) await pending;
        return original(input, init);
      },
    );
    await userEvent.click(
      screen.getByRole("button", { name: "Refresh availability" }),
    );
    const submit = screen.getByRole("button", { name: "Hold this time" });
    expect(submit).toBeDisabled();
    await userEvent.click(submit);
    expect(requests.some(({ url }) => url.endsWith("/holds"))).toBe(false);
    await act(async () => {
      finish();
    });
    expect(submit).toBeEnabled();
  });

  it("drops an unsent selection when refreshed availability shows it is taken", async () => {
    const requests = server({ refreshedSlot: "BOOKED" });
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Refresh availability" }),
    );
    const taken = await screen.findByRole("button", {
      name: /12:00.*12:30.*Booked/i,
    });
    expect(taken).toHaveAttribute("aria-pressed", "false");
    expect(screen.queryByRole("button", { name: "Hold this time" })).toBeNull();
    expect(
      screen.getByText(/selected time is no longer available/i),
    ).toBeVisible();
    expect(requests.some(({ url }) => url.endsWith("/holds"))).toBe(false);
  });

  it.each([
    ["network", "AVAILABLE"],
    ["network", "HELD"],
    ["unavailable", "HELD"],
  ] as const)(
    "recovers a lost receipt after a failed request (%s) when the refreshed slot is %s",
    async (lostReceipt, refreshedSlot) => {
      const requests = server({ refreshedSlot, lostReceipt });
      render(<App />);
      await selectAvailableSlot();
      await userEvent.click(
        screen.getByRole("button", { name: "Hold this time" }),
      );
      await screen.findByRole("alert");
      expect(screen.getByText(/same request/i)).toBeVisible();
      await userEvent.click(
        screen.getByRole("button", { name: /Oak.*quiet room/i }),
      );
      await userEvent.click(
        screen.getByRole("button", { name: /18 November/i }),
      );
      await userEvent.click(
        screen.getByRole("button", { name: "Refresh availability" }),
      );
      const option = await screen.findByRole("button", {
        name:
          refreshedSlot === "HELD" ? /12:00.*On hold/i : /12:00.*Available/i,
      });
      if (refreshedSlot === "AVAILABLE") await userEvent.click(option);
      else expect(option).toHaveTextContent("On hold");
      await userEvent.click(
        screen.getByRole("button", { name: "Hold this time" }),
      );
      const submissions = requests.filter(({ url }) => url.endsWith("/holds"));
      expect(submissions).toHaveLength(2);
      expect(submissions[1].init.body).toBe(submissions[0].init.body);
      const [initial, retry] = submissions.map(({ init }) =>
        new Headers(init.headers).get("Idempotency-Key"),
      );
      expect(retry).toBe(initial);
      expect(
        await screen.findByRole("button", { name: "Confirm booking" }),
      ).toBeVisible();
    },
  );

  it("does not carry a pending retry into another workspace at the same time", async () => {
    const requests = server({ lostReceipt: "network" });
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await screen.findByText(/send the same request/i);
    await userEvent.selectOptions(screen.getByLabelText("Workspace"), "studio");
    await selectAvailableSlot();
    expect(screen.queryByText(/send the same request/i)).toBeNull();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    const holds = requests.filter(({ url }) => url.endsWith("/holds"));
    expect(holds.map(({ url }) => url)).toEqual([
      "/api/workspaces/harbor/holds",
      "/api/workspaces/studio/holds",
    ]);
    const [first, second] = holds.map(({ init }) =>
      new Headers(init.headers).get("Idempotency-Key"),
    );
    expect(second).toBeTruthy();
    expect(second).not.toBe(first);
    expect(
      await screen.findByRole("button", { name: "Confirm booking" }),
    ).toBeEnabled();
  });

  it("reuses the same hold identity after an uncertain network response", async () => {
    server();
    const originalFetch = globalThis.fetch;
    const keys: (string | null)[] = [];
    vi.stubGlobal(
      "fetch",
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        if (String(input).endsWith("/holds")) {
          keys.push(new Headers(init?.headers).get("Idempotency-Key"));
          if (keys.length === 1)
            return Promise.reject(new TypeError("Synthetic lost response"));
        }
        return originalFetch(input, init);
      }),
    );
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await screen.findByRole("alert");
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await screen.findByRole("button", { name: "Confirm booking" });
    expect(keys).toHaveLength(2);
    expect(keys[0]).toMatch(/^[A-Za-z0-9][A-Za-z0-9._:-]{7,127}$/);
    expect(keys[1]).toBe(keys[0]);
  });

  it("reuses the same confirmation identity after an uncertain network response", async () => {
    server();
    const originalFetch = globalThis.fetch;
    const keys: (string | null)[] = [];
    vi.stubGlobal(
      "fetch",
      vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
        if (String(input).endsWith("/confirm")) {
          keys.push(new Headers(init?.headers).get("Idempotency-Key"));
          if (keys.length === 1)
            return Promise.reject(new TypeError("Synthetic lost response"));
        }
        return originalFetch(input, init);
      }),
    );
    render(<App />);
    await selectAvailableSlot();
    await userEvent.click(
      screen.getByRole("button", { name: "Hold this time" }),
    );
    await userEvent.click(
      await screen.findByRole("button", { name: "Confirm booking" }),
    );
    await screen.findByRole("alert");
    await userEvent.click(
      screen.getByRole("button", { name: "Confirm booking" }),
    );
    await screen.findByText("Your room is booked.");
    expect(keys).toHaveLength(2);
    expect(keys[1]).toBe(keys[0]);
  });
});
