-- The old pointer stream remains active for counters, fixtures and v1 deployments.
-- A booking snapshot is immutable even if a room is renamed before publication.
ALTER TABLE analytics_events
 ADD COLUMN envelope jsonb,
 ADD COLUMN published timestamptz,
 ADD COLUMN risk_received timestamptz;

CREATE INDEX booking_publish_due ON analytics_events(due,id)
 WHERE envelope IS NOT NULL AND published IS NULL;
CREATE INDEX booking_assessment_due ON analytics_events(happened,id)
 WHERE assessed IS NULL AND (CASE WHEN envelope IS NULL THEN received ELSE risk_received END) IS NOT NULL;

CREATE OR REPLACE FUNCTION capture_booking() RETURNS trigger
LANGUAGE plpgsql SET search_path = pg_catalog, slotkeeper AS $$
BEGIN
 INSERT INTO analytics_events(id,workspace,member,kind,room,reservation,slot,happened,envelope)
 SELECT NEW.id,NEW.workspace_id,analytics_member_ref(NEW.workspace_id,NEW.actor_id),
        NEW.kind,NEW.room_id,NEW.reservation_id,r.slot_id,NEW.occurred_at,
        CASE WHEN current_setting('slotkeeper.envelope',true)='v2' THEN
          jsonb_build_object(
            'schemaVersion',2,'source','slotkeeper','eventId',NEW.id,'eventType',NEW.kind,
            'occurredAt',to_char(NEW.occurred_at AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
            'correlationId',NEW.reservation_id,'workspaceId',NEW.workspace_id,'workspace',w.name,
            'memberReference',analytics_member_ref(NEW.workspace_id,NEW.actor_id),
            'roomId',NEW.room_id,'room',room.name,
            'startAt',to_char(r.start_at AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
            'endAt',to_char(r.end_at AT TIME ZONE 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"'),
            'status',CASE WHEN NEW.kind='HOLD_CREATED' THEN 'HELD' ELSE NEW.kind END)
        END
 FROM reservations r JOIN rooms room ON room.workspace_id=r.workspace_id AND room.id=r.room_id
 JOIN workspaces w ON w.id=r.workspace_id
 WHERE r.workspace_id=NEW.workspace_id AND r.id=NEW.reservation_id;
 IF NOT FOUND THEN RAISE EXCEPTION 'Missing booking snapshot'; END IF;
 RETURN NEW;
END;
$$;
