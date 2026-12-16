-- Disposable process telemetry is independent of the product audit trail.
CREATE TABLE analytics_nodes(
 id uuid PRIMARY KEY, role text NOT NULL CHECK(role IN ('publisher','worker')),
 heartbeat timestamptz NOT NULL, healthy boolean NOT NULL, lag bigint NOT NULL,
 active int NOT NULL, idle int NOT NULL
);
GRANT SELECT ON analytics_nodes TO slotkeeper_app;
CREATE INDEX analytics_claimable ON analytics_events(due,id) WHERE received IS NULL;
CREATE INDEX analytics_next_observation ON analytics_events(happened,id)
 WHERE received IS NOT NULL AND assessed IS NULL;
CREATE INDEX analytics_projection ON analytics_events(id)
 WHERE received IS NOT NULL AND indexed IS NULL AND NOT failed;
CREATE INDEX analytics_inference ON analytics_assessments(observed) WHERE forest IS NULL;
CREATE INDEX analytics_window ON analytics_assessments(workspace,member,observed)
 WHERE state='OBSERVED';
