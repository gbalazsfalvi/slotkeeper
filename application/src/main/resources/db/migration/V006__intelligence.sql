-- Local analytics is enabled on individual product connections, never on a global database.
CREATE TABLE analytics_events (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 workspace uuid NOT NULL REFERENCES workspaces(id),
 member varchar(24) NOT NULL,
 kind text NOT NULL CHECK(kind IN ('HOLD_CREATED','CONFIRMED','EXPIRED','CANCELLED',
                                   'SLOT_UNAVAILABLE','QUOTA_EXCEEDED','ADMISSION_LIMITED','RATE_LIMITED')),
 room uuid, reservation uuid, slot uuid,
 happened timestamptz NOT NULL,
 amount int NOT NULL DEFAULT 1 CHECK(amount BETWEEN 1 AND 60),
 enqueued timestamptz NOT NULL DEFAULT now(),
 due timestamptz NOT NULL DEFAULT now(),
 received timestamptz, indexed timestamptz, assessed timestamptz,
 attempts int NOT NULL DEFAULT 0,
 failed boolean NOT NULL DEFAULT false,
 FOREIGN KEY(workspace,room) REFERENCES rooms(workspace_id,id)
);
CREATE UNIQUE INDEX analytics_minute ON analytics_events(workspace,member,kind,happened)
 WHERE reservation IS NULL;
CREATE INDEX analytics_pending ON analytics_events(due) WHERE received IS NULL;
CREATE INDEX analytics_member ON analytics_events(workspace,member,happened);
CREATE INDEX analytics_unindexed ON analytics_events(received) WHERE indexed IS NULL;
CREATE INDEX analytics_unscored ON analytics_events(received) WHERE assessed IS NULL;

CREATE FUNCTION analytics_member_ref(w uuid, a uuid) RETURNS text
LANGUAGE sql IMMUTABLE STRICT AS $$
 SELECT left(encode(sha256(uuid_send(w) || uuid_send(a)), 'hex'),24)
$$;

CREATE FUNCTION capture_booking() RETURNS trigger
LANGUAGE plpgsql SET search_path = pg_catalog, slotkeeper AS $$
BEGIN
 INSERT INTO analytics_events(id,workspace,member,kind,room,reservation,slot,happened)
 SELECT NEW.id,NEW.workspace_id,analytics_member_ref(NEW.workspace_id,NEW.actor_id),
        NEW.kind,NEW.room_id,NEW.reservation_id,r.slot_id,NEW.occurred_at
 FROM reservations r WHERE r.workspace_id=NEW.workspace_id AND r.id=NEW.reservation_id;
 RETURN NEW;
END;
$$;
REVOKE ALL ON FUNCTION capture_booking() FROM PUBLIC;
CREATE TRIGGER capture_booking_event AFTER INSERT ON booking_events
FOR EACH ROW WHEN (current_setting('slotkeeper.analytics',true)='on') EXECUTE FUNCTION capture_booking();

-- One assessment per member / UTC hour. Freeze the first rule alert and its review trail.
CREATE TABLE analytics_assessments (
 id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
 workspace uuid NOT NULL REFERENCES workspaces(id),
 member varchar(24) NOT NULL, hour_start timestamptz NOT NULL, observed timestamptz NOT NULL,
 evidence jsonb NOT NULL, forest jsonb,
 state text NOT NULL CHECK(state IN ('OBSERVED','OPEN','IN_REVIEW','CLOSED')),
 version int NOT NULL DEFAULT 0,
 disposition text CHECK(disposition IN ('EXPECTED','INCONCLUSIVE','SUSPICIOUS')),
 UNIQUE(workspace,member,hour_start),
 UNIQUE(workspace,id)
);
CREATE INDEX analytics_recent ON analytics_assessments(workspace,observed DESC);
CREATE TABLE analytics_reviews (
 workspace uuid NOT NULL, assessment uuid NOT NULL, version int NOT NULL,
 reviewer uuid NOT NULL, decision text NOT NULL, decided timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY(workspace,assessment,version),
 FOREIGN KEY(workspace,assessment) REFERENCES analytics_assessments(workspace,id) ON DELETE CASCADE,
 FOREIGN KEY(workspace,reviewer) REFERENCES workspace_memberships(workspace_id,user_id)
);
CREATE TABLE analytics_quarantine (
 partition_id int NOT NULL, record_offset bigint NOT NULL, created timestamptz NOT NULL DEFAULT now(),
 PRIMARY KEY(partition_id,record_offset)
);
GRANT SELECT,INSERT,UPDATE,DELETE ON analytics_events,analytics_assessments TO slotkeeper_app;
GRANT SELECT,INSERT ON analytics_reviews TO slotkeeper_app;
GRANT SELECT,INSERT,DELETE ON analytics_quarantine TO slotkeeper_app;
