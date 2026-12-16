-- Synthetic comparison cohort in the last complete hour. No booking or account writes.
WITH people AS (
 SELECT w.id workspace,r.id room,left(md5('rank-'||m),24) member,m,
 date_trunc('hour',now(),'UTC')-interval '1 hour' anchor
 FROM workspaces w JOIN rooms r ON r.workspace_id=w.id CROSS JOIN generate_series(1,32) m
 WHERE w.name='Harbor Works' AND r.name='Maple'
), attempts AS (
 SELECT *,md5(member||anchor||i)::uuid reservation,md5(member||anchor||(i%(1+m%4)))::uuid slot,
 anchor+interval '1 second'*(25+235*i) held,
 CASE WHEN (i+m)%3=0 OR m%6=0 THEN 'EXPIRED' WHEN i%2=0 OR i>=4 THEN 'CANCELLED' ELSE 'CONFIRMED' END outcome
 FROM people CROSS JOIN LATERAL generate_series(0,m%12) i
)
INSERT INTO analytics_events(id,workspace,member,kind,room,reservation,slot,happened)
SELECT md5(reservation::text||kind)::uuid,workspace,member,kind,room,reservation,slot,
 held+CASE kind WHEN 'HOLD_CREATED' THEN interval '0 seconds' WHEN 'EXPIRED' THEN interval '120 seconds' ELSE interval '42 seconds' END
FROM attempts CROSS JOIN LATERAL (VALUES ('HOLD_CREATED'),(outcome)) e(kind)
ON CONFLICT DO NOTHING;
