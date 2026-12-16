# Keys that preserve history

The database retains many attempts for one room and start. Capacity is represented by a single current assignment. This separation makes a historical query possible without allowing history to allocate the room again.

![Selected relationships. The arrows show logical links. Consult the migrations for foreign keys.](figures/data.svg)

## Which identity answers which question?

| Question | Identity and check |
| --- | --- |
| Which slot? | Workspace, room and start identify one slot. The end follows the fixed 30-minute schedule. |
| Who may see it? | Active membership and the current actor. An owner read also constrains the reservation owner. |
| Which command? | Workspace, actor, operation and retry key select the receipt. A fingerprint protects its input. |
| Which authority? | Issuer and nonce identify the redemption. A grant can exist without a redemption. |
| Which event? | Event UUID identifies one transition. Several events can share one reservation ID. |

The diagrams omit guards, sessions, maintenance and review tables. The repository atlas lists their introducing migrations. Changing a key requires reviewing both its uniqueness constraint and every query that uses it to establish scope.

---

[V001](../../application/src/main/resources/db/migration/V001__baseline.sql) · [V003](../../application/src/main/resources/db/migration/V003__signed_hold_admission.sql) · [V005](../../application/src/main/resources/db/migration/V005__slot_alerts.sql) · [V008](../../application/src/main/resources/db/migration/V008__booking_envelopes.sql)
