import { ArrowUpRight, BellRing, RefreshCw } from "lucide-react";
import type { SlotAlert } from "../api/contracts";
import { EmptyState } from "../shared/Feedback";
import { instantDateLabel, timeLabel } from "../shared/time";
import type { SlotAlerts } from "./useSlotAlerts";

const labels: Record<SlotAlert["state"], string> = {
  WATCHING: "Watching",
  PENDING: "Checking release",
  TAKEN: "Taken again",
  OPEN: "Open now",
  UNAVAILABLE: "Room closed",
};

interface Props {
  alerts: SlotAlerts;
  zone: string;
  onReview: (item: SlotAlert) => void;
  onBrowse: () => void;
}

export function SlotAlertsView({ alerts, zone, onReview, onBrowse }: Props) {
  const { inbox, busy, readError } = alerts;
  const items = inbox?.items ?? [];
  return (
    <section className="alert-sheet surface" aria-label="Your time alerts">
      <div className="alert-toolbar">
        <span className="step-label">
          {items.length} / {inbox?.limit ?? 8} TIME ALERTS
        </span>
        <button
          className="text-button compact"
          onClick={() => void alerts.refresh()}
          disabled={busy}
        >
          <RefreshCw size={14} aria-hidden="true" /> Refresh alerts
        </button>
      </div>
      {readError && (
        <p role="alert">
          We couldn't refresh your alerts. Check again before choosing a time.
        </p>
      )}
      {items.length > 0 ? (
        <ul>
          {items.map((item) => {
            const open = item.state === "OPEN";
            const watching = item.state === "WATCHING";
            return (
              <li key={item.id} className={open ? "alert-open" : undefined}>
                <div className="alert-when">
                  <strong>
                    {timeLabel(item.startAt, zone)} –{" "}
                    {timeLabel(item.endAt, zone)}
                  </strong>
                  <span>{instantDateLabel(item.startAt, zone)}</span>
                </div>
                <div className="alert-room">
                  <strong>{item.roomName}</strong>
                  <span>
                    {item.releasedAt
                      ? "Released at " + timeLabel(item.releasedAt, zone)
                      : "30 minutes"}
                  </span>
                </div>
                <span className="alert-state">
                  {open && <BellRing size={16} aria-hidden="true" />}
                  {labels[item.state]}
                </span>
                <div className="alert-actions">
                  {(open || item.state === "TAKEN") && (
                    <button
                      className="button button-primary"
                      onClick={() => onReview(item)}
                      disabled={busy || readError}
                    >
                      Check time <ArrowUpRight size={14} aria-hidden="true" />
                    </button>
                  )}
                  <button
                    className="text-button"
                    disabled={busy}
                    onClick={() => void alerts.dismiss(item.id)}
                  >
                    {watching ? "Stop watching" : "Dismiss"}
                  </button>
                </div>
              </li>
            );
          })}
        </ul>
      ) : (
        !readError && (
          <EmptyState
            title="No alerts yet"
            action={
              <button className="text-button" onClick={onBrowse}>
                Browse times
              </button>
            }
          >
            Choose “Notify me” on a held or booked time to see when it opens up.
          </EmptyState>
        )
      )}
      <p className="alert-guidance">
        Alerts appear here when someone releases a time or their hold expires.
        They don't reserve it for you. Times disappear once they start.
      </p>
    </section>
  );
}
