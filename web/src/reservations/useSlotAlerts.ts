import { useCallback, useEffect, useRef, useState } from "react";
import { ApiError } from "../api/client";
import type { AlertInbox } from "../api/contracts";
import { useSession } from "../session/SessionProvider";

// The workspace console is keyed by workspace. An old request can never populate a new inbox.
export function useSlotAlerts(workspaceId: string) {
  const { api } = useSession();
  const [inbox, setInbox] = useState<AlertInbox>();
  const [readError, setReadError] = useState(false);
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(false);
  const current = useRef<AbortController | null>(null);
  const alive = useRef(false);
  const lastInteraction = useRef(performance.now());

  const refresh = useCallback(async () => {
    if (!alive.current) return;
    current.current?.abort();
    const controller = new AbortController();
    current.current = controller;
    try {
      const result = await api.alerts(workspaceId, controller.signal);
      if (controller.signal.aborted) return;
      setInbox(result);
      setReadError(false);
    } catch (error) {
      if (controller.signal.aborted) return;
      if (error instanceof ApiError && [401, 403, 404].includes(error.status))
        setInbox(undefined);
      setReadError(true);
    } finally {
      if (current.current === controller) current.current = null;
    }
  }, [api, workspaceId]);

  useEffect(() => {
    alive.current = true;
    void refresh();
    return () => {
      alive.current = false;
      current.current?.abort();
    };
  }, [refresh]);

  useEffect(() => {
    if (inbox && !inbox.enabled) return;
    const active = () => {
      lastInteraction.current = performance.now();
    };
    const check = () => {
      if (!document.hidden && !current.current) void refresh();
    };
    // Background HTTP traffic would otherwise keep an abandoned JDBC session alive.
    const tick = () => {
      if (performance.now() - lastInteraction.current < 180000) check();
    };
    const resume = () => {
      active();
      check();
    };
    const timer = window.setInterval(tick, inbox?.items.length ? 5000 : 30000);
    window.addEventListener("pointerdown", active);
    window.addEventListener("keydown", active);
    window.addEventListener("focus", resume);
    document.addEventListener("visibilitychange", resume);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener("pointerdown", active);
      window.removeEventListener("keydown", active);
      window.removeEventListener("focus", resume);
      document.removeEventListener("visibilitychange", resume);
    };
  }, [inbox?.enabled, inbox?.items.length, refresh]);

  async function mutate(action: () => Promise<unknown>, success: string) {
    if (busy) return;
    setBusy(true);
    setNotice("");
    try {
      await action();
      setNotice(success);
    } catch (error) {
      const code = error instanceof ApiError ? error.code : "";
      setNotice(
        code === "QUOTA_EXCEEDED"
          ? "Your alert list is full. Remove one to watch another time."
          : code === "INVALID_STATE"
            ? "This time has changed. Check availability again."
            : code === "RATE_LIMITED"
              ? "Too many changes. Wait a moment and try again."
              : "We couldn't verify the change. Check your alerts before trying again.",
      );
    } finally {
      await refresh();
      setBusy(false);
    }
  }

  return {
    inbox,
    busy,
    notice,
    readError,
    refresh,
    clear: () => setNotice(""),
    watch: (roomId: string, startAt: string) =>
      mutate(
        () => api.watchSlot(workspaceId, roomId, startAt),
        "Watching this time. Check Slot alerts for updates.",
      ),
    dismiss: (id: string) =>
      mutate(() => api.dismissAlert(workspaceId, id), "Alert removed."),
  };
}

export type SlotAlerts = ReturnType<typeof useSlotAlerts>;
