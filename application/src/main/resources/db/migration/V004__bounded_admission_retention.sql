-- Fixed, argument-free cleanup capabilities cannot shorten a live grant or replay horizon.
CREATE INDEX admission_grant_retention ON admission_grants(charged_at);
CREATE INDEX admission_redemption_retention ON admission_redemptions(retained_until);
CREATE FUNCTION purge_admission_grants() RETURNS integer
LANGUAGE sql SECURITY DEFINER SET search_path=pg_catalog,slotkeeper
AS $body$
 WITH obsolete AS (
  SELECT ctid FROM slotkeeper.admission_grants
  WHERE charged_at <= (SELECT floor(extract(epoch FROM last_observed))::bigint-86400 FROM slotkeeper.decision_clock WHERE id=1)
  ORDER BY charged_at LIMIT 200 FOR UPDATE SKIP LOCKED
 ), removed AS (
  DELETE FROM slotkeeper.admission_grants g USING obsolete o WHERE g.ctid=o.ctid RETURNING 1
 ) SELECT count(*)::integer FROM removed
$body$;
CREATE FUNCTION purge_admission_redemptions() RETURNS integer
LANGUAGE sql SECURITY DEFINER SET search_path=pg_catalog,slotkeeper
AS $body$
 WITH obsolete AS (
  SELECT ctid FROM slotkeeper.admission_redemptions
  WHERE retained_until <= (SELECT last_observed FROM slotkeeper.decision_clock WHERE id=1)
  ORDER BY retained_until LIMIT 200 FOR UPDATE SKIP LOCKED
 ), removed AS (
  DELETE FROM slotkeeper.admission_redemptions r USING obsolete o WHERE r.ctid=o.ctid RETURNING 1
 ) SELECT count(*)::integer FROM removed
$body$;
REVOKE ALL ON FUNCTION purge_admission_grants(),purge_admission_redemptions() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION purge_admission_grants() TO slotkeeper_issuer;
GRANT EXECUTE ON FUNCTION purge_admission_redemptions() TO slotkeeper_app;

