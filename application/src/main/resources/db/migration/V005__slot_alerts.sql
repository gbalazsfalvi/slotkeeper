-- A watch is private to one member and one assignment. Rebooking the same slot
-- cannot redirect an older release to someone watching the new assignment.
CREATE TABLE slot_alerts (
    id uuid PRIMARY KEY,
    workspace_id uuid NOT NULL,
    user_id uuid NOT NULL,
    slot_id uuid NOT NULL,
    reservation_id uuid NOT NULL,
    released_at timestamptz,
    UNIQUE (workspace_id, user_id, slot_id),
    FOREIGN KEY (workspace_id, user_id) REFERENCES workspace_memberships(workspace_id, user_id),
    FOREIGN KEY (workspace_id, reservation_id, slot_id)
        REFERENCES reservations(workspace_id, id, slot_id)
);
CREATE INDEX slot_alert_audience ON slot_alerts(reservation_id) WHERE released_at IS NULL;

-- Only the outbox is mutable. Its source event remains append-only. A lease is
-- an invitation to send again, never evidence that a consumer has applied it.
CREATE TABLE slot_alert_outbox (
    event_id uuid PRIMARY KEY REFERENCES booking_events(id),
    next_attempt_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX slot_alert_due ON slot_alert_outbox(next_attempt_at, event_id);

-- All release paths append the same booking event while holding the slot lock.
-- This includes lazy expiry during a replacement hold and the periodic sweeper.
CREATE FUNCTION enqueue_slot_release() RETURNS trigger
LANGUAGE plpgsql SET search_path = pg_catalog, slotkeeper AS $$
BEGIN
    INSERT INTO slot_alert_outbox(event_id)
    SELECT NEW.id WHERE EXISTS (
        SELECT 1 FROM slot_alerts
        WHERE reservation_id = NEW.reservation_id AND workspace_id = NEW.workspace_id
          AND released_at IS NULL
    );
    RETURN NEW;
END;
$$;
REVOKE ALL ON FUNCTION enqueue_slot_release() FROM PUBLIC;
CREATE TRIGGER watched_slot_released AFTER INSERT ON booking_events
FOR EACH ROW WHEN (NEW.kind IN ('CANCELLED', 'EXPIRED'))
EXECUTE FUNCTION enqueue_slot_release();

GRANT SELECT, INSERT, UPDATE, DELETE ON slot_alerts, slot_alert_outbox TO slotkeeper_app;
