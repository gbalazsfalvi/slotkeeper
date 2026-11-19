-- Issuer metadata has no foreign keys into booking data: its role sees no business tables.
CREATE TABLE admission_guards (
 actor_id uuid NOT NULL, workspace_id uuid NOT NULL,
 PRIMARY KEY(actor_id,workspace_id)
);
CREATE TABLE admission_grants (
 actor_id uuid NOT NULL, workspace_id uuid NOT NULL, key_digest char(96) NOT NULL,
 room_id uuid NOT NULL, start_at varchar(40) NOT NULL, nonce varchar(22) NOT NULL UNIQUE,
 key_id varchar(64) NOT NULL, charged_at bigint NOT NULL CHECK(charged_at>=0),
 issued_at bigint NOT NULL, expires_at bigint NOT NULL, renewal_count integer NOT NULL CHECK(renewal_count BETWEEN 0 AND 1),
 CHECK(issued_at>=charged_at AND expires_at>issued_at AND expires_at-issued_at<=30),
 PRIMARY KEY(actor_id,workspace_id,key_digest)
);
CREATE INDEX admission_charges ON admission_grants(actor_id,workspace_id,charged_at);
CREATE TABLE admission_redemptions (
 issuer varchar(256) NOT NULL, nonce varchar(22) NOT NULL,
 workspace_id uuid NOT NULL, actor_id uuid NOT NULL, reservation_id uuid NOT NULL,
 key_digest char(96) NOT NULL, redeemed_at timestamptz NOT NULL,
 retained_until timestamptz NOT NULL CHECK(retained_until>=redeemed_at+interval '10 minutes'),
 PRIMARY KEY(issuer,nonce), UNIQUE(reservation_id),
 FOREIGN KEY(workspace_id,actor_id,reservation_id) REFERENCES reservations(workspace_id,owner_id,id)
);
-- Only a pinned argument-free capability crosses the schema privilege boundary.
CREATE FUNCTION observe_admission_time() RETURNS timestamptz
LANGUAGE sql SECURITY DEFINER SET search_path=pg_catalog,slotkeeper
AS $body$
 UPDATE slotkeeper.decision_clock SET last_observed=greatest(last_observed,clock_timestamp())
 WHERE id=1 RETURNING last_observed
$body$;
REVOKE ALL ON FUNCTION observe_admission_time() FROM PUBLIC;
GRANT USAGE ON SCHEMA slotkeeper TO slotkeeper_issuer;
GRANT SELECT,INSERT,UPDATE ON admission_guards,admission_grants TO slotkeeper_issuer;
GRANT EXECUTE ON FUNCTION observe_admission_time() TO slotkeeper_issuer;
GRANT SELECT,INSERT ON admission_redemptions TO slotkeeper_app;
-- No deletion is scheduled in v0.2: conservative retention exceeds the replay horizon.
