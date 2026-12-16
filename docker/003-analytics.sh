#!/usr/bin/env bash
set -euo pipefail
psql -X -U slotkeeper_owner -d slotkeeper -v ON_ERROR_STOP=1 <<'SQL'
\getenv worker WORKER_PASSWORD
\getenv publisher PUBLISHER_PASSWORD
BEGIN;
SELECT 'CREATE ROLE analytics_worker LOGIN' WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname='analytics_worker') \gexec
SELECT 'CREATE ROLE analytics_publisher LOGIN' WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname='analytics_publisher') \gexec
ALTER ROLE analytics_worker PASSWORD :'worker';
ALTER ROLE analytics_publisher PASSWORD :'publisher';
GRANT USAGE ON SCHEMA slotkeeper TO analytics_worker,analytics_publisher;
SET search_path=slotkeeper;
GRANT SELECT,INSERT,UPDATE,DELETE ON analytics_nodes TO analytics_worker,analytics_publisher;
GRANT SELECT(id,workspace,member,due,received,enqueued,envelope,published),UPDATE(due,published) ON analytics_events TO analytics_publisher;
GRANT SELECT,UPDATE(received,risk_received,assessed,indexed,attempts,failed),DELETE ON analytics_events TO analytics_worker;
GRANT SELECT,INSERT,UPDATE(observed,evidence,state,forest),DELETE ON analytics_assessments TO analytics_worker;
GRANT SELECT,INSERT,DELETE ON analytics_quarantine TO analytics_worker;
REVOKE DELETE ON analytics_assessments,analytics_events FROM slotkeeper_app;
REVOKE INSERT,UPDATE ON analytics_assessments FROM slotkeeper_app;
GRANT UPDATE(state,version,disposition) ON analytics_assessments TO slotkeeper_app;
REVOKE UPDATE ON analytics_events FROM slotkeeper_app;
GRANT UPDATE(amount,received,indexed,assessed,due) ON analytics_events TO slotkeeper_app;
COMMIT;
SQL
