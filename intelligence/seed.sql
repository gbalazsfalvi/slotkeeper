-- Synthetic history only. No updates to real reservations or the admission ledger.
SET search_path=slotkeeper;
WITH fixture AS (
 SELECT w.id AS workspace,r.id AS room,
 date_trunc('hour',now(),'UTC')-interval '1 hour' AS anchor
 FROM workspaces w JOIN rooms r ON r.workspace_id=w.id
 WHERE w.name='Harbor Works' AND r.name='Maple'
), sessions AS (
 SELECT workspace,room,anchor-n*interval '1 hour' AS base,n,
 left(md5('illustrative-member-'||n),24) AS member
 FROM fixture CROSS JOIN generate_series(0,20) n
), intentions AS (
 SELECT *,base+(i*225+30)*interval '1 second' AS held,
 md5(member||base::text||i)::uuid AS reservation,
 md5(member||base::text||'slot'||(CASE WHEN n%5=0 THEN 0 ELSE i END))::uuid AS slot,
 CASE WHEN n%5=0 THEN CASE WHEN i<4 THEN 'EXPIRED' ELSE 'CANCELLED' END
 WHEN n%4=1 THEN 'EXPIRED' WHEN i%3=1 THEN 'CANCELLED' ELSE 'CONFIRMED' END AS outcome
 FROM sessions CROSS JOIN LATERAL generate_series(0,CASE WHEN n%5=0 THEN 7 ELSE n%4 END) i
)
INSERT INTO analytics_events(id,workspace,member,kind,room,reservation,slot,happened)
SELECT md5(reservation::text||kind)::uuid,workspace,member,kind,room,reservation,slot,
 held + CASE kind WHEN 'HOLD_CREATED' THEN interval '0 seconds' WHEN 'EXPIRED' THEN interval '120 seconds' ELSE interval '40 seconds' END
FROM intentions CROSS JOIN LATERAL (VALUES ('HOLD_CREATED'),(outcome)) e(kind)
ON CONFLICT DO NOTHING;
