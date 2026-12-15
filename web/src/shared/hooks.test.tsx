import { act, cleanup, renderHook } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { useHoldTimer } from "./hooks";

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe("server-observed hold countdown", () => {
  it("expires a partial second without waiting for another refresh interval", () => {
    vi.useFakeTimers();
    const { result } = renderHook(() =>
      useHoldTimer("2026-11-18T10:00:00.900Z", "2026-11-18T10:00:01.000Z"),
    );
    act(() => {
      vi.advanceTimersByTime(99);
    });
    expect(result.current.remaining).toBe(1);
    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(result.current.remaining).toBe(0);
    expect(result.current.hasElapsed()).toBe(true);
  });

  it("does not offer a fresh hold when the deadline cannot be parsed", () => {
    const { result } = renderHook(() =>
      useHoldTimer("2026-11-18T10:00:00Z", "invalid"),
    );
    expect(result.current.remaining).toBe(0);
    expect(result.current.hasElapsed()).toBe(true);
  });

  it("provides the full new hold duration on the first render that receives it", () => {
    let firstRender: number | undefined;
    const hook = renderHook(
      ({ now, expiry }) => {
        const seconds = useHoldTimer(now, expiry).remaining;
        if (expiry && firstRender === undefined) firstRender = seconds;
        return seconds;
      },
      { initialProps: { now: "", expiry: null as string | null } },
    );
    hook.rerender({
      now: "2026-11-18T10:00:00Z",
      expiry: "2026-11-18T10:02:00Z",
    });
    expect(firstRender).toBe(120);
  });

  it("expires at the server deadline using monotonic elapsed time despite a wall-clock change", () => {
    vi.useFakeTimers();
    const { result } = renderHook(
      () =>
        useHoldTimer("2026-11-18T10:00:00Z", "2026-11-18T10:02:00Z").remaining,
    );
    expect(result.current).toBe(120);
    vi.setSystemTime(new Date("2035-01-01T00:00:00Z"));
    act(() => {
      vi.advanceTimersByTime(1_250);
    });
    expect(result.current).toBe(119);
    act(() => {
      vi.advanceTimersByTime(118_750);
    });
    expect(result.current).toBe(0);
  });
});
