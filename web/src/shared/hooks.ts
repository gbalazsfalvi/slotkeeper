import { useEffect, useMemo, useState } from "react";
import type { DependencyList } from "react";
import { ApiError } from "../api/client";
import { holdDeadline } from "./time";

export function useResource<T>(
  load: (signal: AbortSignal) => Promise<T>,
  dependencies: DependencyList,
) {
  const [data, setData] = useState<T>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<unknown>();
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const abort = new AbortController();
    let active = true;
    setData(undefined);
    setError(undefined);
    setLoading(true);
    void load(abort.signal)
      .then((result) => {
        if (active) setData(result);
      })
      .catch((failure: unknown) => {
        if (active) setError(failure);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      abort.abort();
    };
    // Callers declare every scope and input that can change the request.
  }, [...dependencies, revision]);
  return {
    data,
    loading,
    error,
    refresh: () => setRevision((value) => value + 1),
  };
}

export function useCooldown(error: unknown): number {
  const [seconds, setSeconds] = useState(0);
  useEffect(() => {
    if (!(error instanceof ApiError) || error.status !== 429) {
      setSeconds(0);
      return;
    }
    const deadline = performance.now() + Math.max(1, error.retryAfter) * 1000;
    const tick = () =>
      setSeconds(Math.max(0, Math.ceil((deadline - performance.now()) / 1000)));
    tick();
    const timer = window.setInterval(tick, 250);
    return () => window.clearInterval(timer);
  }, [error]);
  return seconds;
}

/** Advance the last server observation with elapsed monotonic time, never the wall clock. */
export function useHoldTimer(serverNow: string, expiresAt: string | null) {
  const deadline = useMemo(
    () => holdDeadline(serverNow, expiresAt),
    [serverNow, expiresAt],
  );
  return {
    remaining: useSecondsRemaining(deadline),
    // A resumed tab can process the next input before its queued timer.
    hasElapsed: () => deadline === null || performance.now() >= deadline,
  };
}

/** Schedule a single repaint at the next visible change, without polling. */
export function useWakeAt(next: number | null) {
  const [, refresh] = useState(0);
  useEffect(() => {
    if (next === null) return;
    let timer: number;
    const wake = () => {
      // Recheck the monotonic clock if the browser delivered an early timer.
      const delay = Math.ceil(next - performance.now());
      if (delay > 0) timer = window.setTimeout(wake, delay);
      else refresh((tick) => tick + 1);
    };
    wake();
    return () => window.clearTimeout(timer);
  }, [next]);
}

/** Reopening a dialog must not restart a countdown from the original response. */
export function useSecondsRemaining(deadline: number | null): number {
  const remaining =
    deadline === null
      ? 0
      : Math.max(0, Math.ceil((deadline - performance.now()) / 1000));
  useWakeAt(
    deadline !== null && remaining > 0
      ? deadline - (remaining - 1) * 1000
      : null,
  );
  return remaining;
}
