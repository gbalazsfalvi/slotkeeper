import { useCallback, useEffect, useRef, useState } from "react";
import {
  CalendarDays,
  Bell,
  BellRing,
  Check,
  ChevronLeft,
  ChevronRight,
  DoorOpen,
  Plus,
  RefreshCw,
} from "lucide-react";
import type {
  Reservation,
  Room,
  Slot,
  Workspace,
  SlotAlert,
} from "../api/contracts";
import type { SlotAlerts } from "./useSlotAlerts";
import { ApiError, operationKey } from "../api/client";
import { useSession } from "../session/SessionProvider";
import { EmptyState, ErrorNotice, Loading } from "../shared/Feedback";
import { useCooldown, useResource } from "../shared/hooks";
import {
  addDays,
  dateLabel,
  timeLabel,
  timeZoneLabel,
  workspaceDate,
} from "../shared/time";
import { ReservationSummary } from "./ReservationSummary";

interface Props {
  alerts: SlotAlerts;
  review?: SlotAlert;
  workspace: Workspace;
  rooms: Room[];
  serverNow: string;
  latestReservation?: Reservation;
  onBookingChanged: (reservation: Reservation) => void;
  onManageRooms?: () => void;
}

interface HoldSelection {
  slot: Slot;
  key: string;
  uncertain: boolean;
}

export function AvailabilityView({
  alerts,
  review,
  workspace,
  rooms,
  serverNow,
  latestReservation,
  onBookingChanged,
  onManageRooms,
}: Props) {
  const { api } = useSession();
  const today = workspaceDate(serverNow, workspace.timeZone);
  const [date, setDate] = useState(today);
  const [roomId, setRoomId] = useState(
    rooms.find((room) => room.enabled)?.id ?? "",
  );
  const [selection, setSelection] = useState<HoldSelection | "unavailable">();
  const intent = selection === "unavailable" ? undefined : selection;
  const [reservation, setReservation] = useState<Reservation>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>();
  const [availabilityVersion, setAvailabilityVersion] = useState(0);
  const confirmKeys = useRef(new Map<string, string>());
  const reviewed = useRef<SlotAlert | undefined>(undefined);
  const focusTime = useRef<HTMLButtonElement>(null);
  const [highlight, setHighlight] = useState<string>();
  const [reviewNote, setReviewNote] = useState("");
  const room = rooms.find((item) => item.id === roomId);
  const cooldown = useCooldown(error);
  const availability = useResource(
    async (signal) =>
      roomId ? api.availability(workspace.id, roomId, date, signal) : undefined,
    [api, workspace.id, roomId, date, availabilityVersion, latestReservation],
  );
  const refreshAvailability = useCallback(
    () => setAvailabilityVersion((value) => value + 1),
    [],
  );

  // Availability cannot tell us whether a hold belongs to the caller. A lost
  // response can only be resolved by replaying the original intent.
  const offered = availability.data?.slots.some(
    (item) =>
      item.startAt === intent?.slot.startAt &&
      item.availability === "AVAILABLE",
  );
  const stale = intent && !intent.uncertain && !busy && offered === false;
  const holdMode = intent?.uncertain ? "retry" : offered ? "new" : "waiting";
  useEffect(() => {
    if (!review || reviewed.current === review) return;
    reviewed.current = review;
    // Never discard an in-flight hold or the key needed to recover an uncertain one.
    if (busy || intent?.uncertain || reservation?.status === "HELD") {
      setReviewNote("Finish your current hold before checking another time.");
      return;
    }
    if (!rooms.some((r) => r.id === review.roomId && r.enabled)) {
      setReviewNote("This room is no longer available.");
      return;
    }
    setRoomId(review.roomId);
    setDate(workspaceDate(review.startAt, workspace.timeZone));
    setSelection(undefined);
    setReservation(undefined);
    setHighlight(review.startAt);
    setReviewNote("Check the highlighted time. Availability can change.");
    refreshAvailability();
  }, [
    review,
    busy,
    intent?.uncertain,
    reservation?.status,
    rooms,
    workspace.timeZone,
    refreshAvailability,
  ]);

  useEffect(() => {
    if (highlight && availability.data && !availability.loading) {
      focusTime.current?.focus();
    }
  }, [highlight, availability.data, availability.loading]);
  useEffect(() => {
    if (stale) setSelection("unavailable");
  }, [stale]);

  useEffect(() => {
    if (latestReservation)
      setReservation((current) =>
        current?.id === latestReservation.id ? latestReservation : current,
      );
  }, [latestReservation]);

  useEffect(() => {
    if (roomId && !rooms.some((item) => item.id === roomId && item.enabled)) {
      setRoomId(rooms.find((item) => item.enabled)?.id ?? "");
      setSelection(undefined);
    }
  }, [rooms, roomId]);

  const clearSelectionError = () => {
    setHighlight(undefined);
    setReviewNote("");
    alerts.clear();
    setError((current: unknown) =>
      current instanceof ApiError && current.status === 429 && cooldown > 0
        ? current
        : undefined,
    );
  };
  const chooseDate = (next: string) => {
    if (next === date) return;
    setDate(next);
    setSelection(undefined);
    clearSelectionError();
  };
  const chooseRoom = (next: string) => {
    if (next === roomId) return;
    setRoomId(next);
    setSelection(undefined);
    clearSelectionError();
  };
  const chooseSlot = (next: Slot) => {
    if (intent?.slot.startAt === next.startAt) return;
    setSelection({ slot: next, key: operationKey(), uncertain: false });
    clearSelectionError();
  };
  const handleFailure = (failure: unknown) => {
    setError(failure);
    if (failure instanceof ApiError && [404, 409].includes(failure.status)) {
      setSelection(undefined);
      refreshAvailability();
      if (failure.code === "HOLD_EXPIRED")
        setReservation((current) =>
          current ? { ...current, status: "EXPIRED" } : current,
        );
    }
  };
  const hold = async () => {
    if (!intent || holdMode === "waiting" || !room || busy || cooldown > 0)
      return;
    setBusy(true);
    setError(undefined);
    try {
      const result = await api.hold(
        workspace.id,
        room.id,
        intent.slot.startAt,
        intent.key,
      );
      setReservation(result);
      setSelection(undefined);
      refreshAvailability();
      onBookingChanged(result);
    } catch (failure) {
      if (
        failure instanceof ApiError &&
        (failure.status === 0 || failure.status >= 500)
      ) {
        setSelection((current) =>
          current === intent ? { ...intent, uncertain: true } : current,
        );
      }
      handleFailure(failure);
    } finally {
      setBusy(false);
    }
  };
  const confirm = async () => {
    if (!reservation || busy || cooldown > 0) return;
    setBusy(true);
    setError(undefined);
    const key = confirmKeys.current.get(reservation.id) ?? operationKey();
    confirmKeys.current.set(reservation.id, key);
    try {
      const result = await api.confirm(workspace.id, reservation.id, key);
      setReservation(result);
      refreshAvailability();
      onBookingChanged(result);
    } catch (failure) {
      handleFailure(failure);
    } finally {
      setBusy(false);
    }
  };
  const cancel = async () => {
    if (!reservation || busy || cooldown > 0) return;
    setBusy(true);
    setError(undefined);
    try {
      const result = await api.cancel(workspace.id, reservation.id);
      setReservation(result);
      refreshAvailability();
      onBookingChanged(result);
    } catch (failure) {
      handleFailure(failure);
    } finally {
      setBusy(false);
    }
  };
  const startAgain = () => {
    setReservation(undefined);
    setSelection(undefined);
    setError(undefined);
    refreshAvailability();
  };

  if (rooms.length === 0)
    return (
      <div className="surface">
        <EmptyState
          title="This workspace has room to grow"
          action={
            onManageRooms && (
              <button className="button button-primary" onClick={onManageRooms}>
                <Plus size={16} />
                Add a room
              </button>
            )
          }
        >
          {onManageRooms
            ? "Add your first room so your team can start booking."
            : "There are no rooms here yet. Your workspace administrator can add one."}
        </EmptyState>
      </div>
    );

  return (
    <div className="booking-layout">
      <aside className="room-rail surface" aria-label="Choose a room">
        <div className="panel-topline">
          <span className="step-label">01 / ROOM</span>
          <span className="quiet-count">
            {rooms.filter((item) => item.enabled).length} open
          </span>
        </div>
        <h2>Find your space.</h2>
        <p className="panel-intro">Choose a room for your booking.</p>
        <div className="room-list">
          {rooms.map((item, index) => (
            <button
              key={item.id}
              className={`room-option ${roomId === item.id ? "is-selected" : ""}`}
              onClick={() => chooseRoom(item.id)}
              disabled={!item.enabled}
              aria-pressed={roomId === item.id}
            >
              <span
                className={`room-illustration room-tone-${index % 3}`}
                aria-hidden="true"
              >
                <DoorOpen size={25} strokeWidth={1.3} />
                <span className="room-illustration-line" />
              </span>
              <span className="room-option-copy">
                <strong>{item.name}</strong>
                <span>
                  {item.description || "A space for your working day."}
                </span>
                {!item.enabled && (
                  <span className="room-disabled-label">
                    Closed for new bookings
                  </span>
                )}
              </span>
              {roomId === item.id && (
                <Check
                  size={16}
                  className="room-selection-check"
                  aria-hidden="true"
                />
              )}
            </button>
          ))}
        </div>
        <div className="room-rail-note">
          <DoorOpen size={17} aria-hidden="true" />
          <p>
            Every booking is for one room,
            <br />
            for 30 minutes.
          </p>
        </div>
      </aside>
      <section
        className="availability-panel surface"
        aria-labelledby="availability-heading"
      >
        <div className="panel-topline">
          <span className="step-label">02 / TIME</span>
          <button
            className="text-button compact"
            onClick={refreshAvailability}
            disabled={availability.loading}
            aria-label="Refresh availability"
          >
            <RefreshCw size={13} aria-hidden="true" /> Refresh
          </button>
        </div>
        <div className="availability-title">
          <div>
            <h2 id="availability-heading">{room?.name ?? "Choose a room"}</h2>
            <p>{dateLabel(date)}</p>
          </div>
          <span className="duration-tag">
            <CalendarDays size={13} aria-hidden="true" /> 30 min
          </span>
        </div>
        <div className="day-strip" aria-label="Choose a booking day">
          {Array.from({ length: 7 }, (_, index) => {
            const day = addDays(today, index);
            return (
              <button
                key={day}
                className={date === day ? "is-selected" : ""}
                aria-label={dateLabel(day)}
                aria-pressed={date === day}
                onClick={() => chooseDate(day)}
              >
                <span>
                  {index === 0 ? "Today" : dateLabel(day, { weekday: "short" })}
                </span>
                <strong>{dateLabel(day, { day: "numeric" })}</strong>
                <span className="day-indicator" aria-hidden="true" />
              </button>
            );
          })}
        </div>
        <div className="date-toolbar">
          <div className="date-field">
            <label htmlFor="booking-date" className="sr-only">
              Booking date
            </label>
            <input
              type="date"
              id="booking-date"
              value={date}
              min={today}
              max={addDays(today, 6)}
              onChange={(event) => {
                if (
                  event.target.value >= today &&
                  event.target.value <= addDays(today, 6)
                )
                  chooseDate(event.target.value);
              }}
            />
          </div>
          <div className="date-arrows">
            <button
              className="icon-button"
              aria-label="Previous day"
              disabled={date <= today}
              onClick={() => chooseDate(addDays(date, -1))}
            >
              <ChevronLeft size={17} />
            </button>
            <button
              className="icon-button"
              aria-label="Next day"
              disabled={date >= addDays(today, 6)}
              onClick={() => chooseDate(addDays(date, 1))}
            >
              <ChevronRight size={17} />
            </button>
          </div>
        </div>
        <div className="availability-body" aria-busy={availability.loading}>
          {!roomId ? (
            <EmptyState title="No rooms open for booking">
              Your workspace administrator can reopen a room when it is ready.
            </EmptyState>
          ) : availability.error ? (
            <ErrorNotice
              error={availability.error}
              onRetry={refreshAvailability}
            />
          ) : availability.loading ? (
            <Loading>Checking available times…</Loading>
          ) : !availability.data?.slots.length ? (
            <EmptyState title="No times for this day">
              Choose another day or room to see more availability.
            </EmptyState>
          ) : (
            <>
              <div className="slots-intro">
                <span>Choose a time</span>
                <span>
                  {timeZoneLabel(
                    availability.data.slots[0]?.startAt ??
                      availability.data.serverNow,
                    workspace.timeZone,
                  )}
                </span>
              </div>
              <div className="slot-grid">
                {availability.data.slots.map((item) => {
                  const label =
                    item.availability === "HELD"
                      ? "On hold"
                      : item.availability.charAt(0) +
                        item.availability.slice(1).toLowerCase();
                  const selected =
                    item.availability === "AVAILABLE" &&
                    intent?.slot.startAt === item.startAt;
                  const watched = alerts.inbox?.items.find(
                    (w) =>
                      w.roomId === roomId &&
                      w.startAt === item.startAt &&
                      (w.state === "WATCHING" || w.state === "PENDING"),
                  );
                  const canWatch = Boolean(
                    alerts.inbox?.enabled &&
                    item.watchable &&
                    (item.availability === "BOOKED" ||
                      item.availability === "HELD"),
                  );
                  const watchLabel = watched ? "Watching" : "Notify me";
                  return (
                    <button
                      key={item.startAt}
                      ref={highlight === item.startAt ? focusTime : undefined}
                      className={`slot-option slot-${item.availability.toLowerCase()} ${selected ? "is-selected" : ""} ${canWatch ? "slot-watch" : ""} ${highlight === item.startAt ? "slot-highlight" : ""}`}
                      disabled={
                        busy ||
                        (!canWatch && item.availability !== "AVAILABLE") ||
                        (canWatch && alerts.busy)
                      }
                      aria-pressed={canWatch ? Boolean(watched) : selected}
                      onClick={() => {
                        if (!canWatch) chooseSlot(item);
                        else if (watched) void alerts.dismiss(watched.id);
                        else void alerts.watch(roomId, item.startAt);
                      }}
                      aria-label={`${timeLabel(item.startAt, workspace.timeZone)} to ${timeLabel(item.endAt, workspace.timeZone)}, ${label}${canWatch ? ", " + watchLabel : ""}`}
                    >
                      <span className="slot-times">
                        {timeLabel(item.startAt, workspace.timeZone)}
                        <span>
                          – {timeLabel(item.endAt, workspace.timeZone)}
                        </span>
                      </span>
                      <span className="slot-state">
                        {canWatch ? (
                          <>
                            {watched ? (
                              <BellRing size={12} aria-hidden="true" />
                            ) : (
                              <Bell size={12} aria-hidden="true" />
                            )}
                            {label} · {watchLabel}
                          </>
                        ) : selected ? (
                          <>
                            <Check size={12} aria-hidden="true" />
                            Selected
                          </>
                        ) : (
                          <>
                            <span className="slot-dot" aria-hidden="true" />
                            {label}
                          </>
                        )}
                      </span>
                    </button>
                  );
                })}
              </div>
              {!availability.data.slots.some(
                (item) => item.availability === "AVAILABLE",
              ) && (
                <p className="all-booked-note">
                  No available times here. Try a different room or day.
                </p>
              )}
              <div className="availability-legend">
                <span>
                  <span className="legend-dot available-dot" />
                  Available
                </span>
                <span>
                  <span className="legend-dot held-dot" />
                  On hold
                </span>
                <span>
                  <span className="legend-dot booked-dot" />
                  Booked / unavailable
                </span>
              </div>
            </>
          )}
        </div>
        <div className="availability-footnote" role="status">
          {reviewNote ||
            (selection === "unavailable"
              ? "Your selected time is no longer available. Choose another time."
              : "Availability can change. Your time is reserved when you place a hold.")}
        </div>
      </section>
      <ReservationSummary
        workspace={workspace}
        selectedRoom={room}
        selectedSlot={stale ? undefined : intent?.slot}
        holdMode={holdMode}
        reservation={reservation}
        reservationRoom={rooms.find((item) => item.id === reservation?.roomId)}
        busy={busy}
        cooldown={cooldown}
        error={error}
        onHold={() => {
          void hold();
        }}
        onConfirm={() => {
          void confirm();
        }}
        onCancel={() => {
          void cancel();
        }}
        onExpired={refreshAvailability}
        onStartAgain={startAgain}
      />
    </div>
  );
}
