#!/usr/bin/env bash
# Owner-only, idempotent provisioning for both fresh and existing owned local volumes.
set -euo pipefail
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" --set ON_ERROR_STOP=1 <<'SQL'
\getenv issuer_password SLOTKEEPER_ISSUER_PASSWORD
SELECT 'CREATE ROLE slotkeeper_issuer LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE'
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname='slotkeeper_issuer') \gexec
ALTER ROLE slotkeeper_issuer LOGIN PASSWORD :'issuer_password' NOSUPERUSER NOCREATEDB NOCREATEROLE;
GRANT CONNECT ON DATABASE slotkeeper TO slotkeeper_issuer;
SQL
