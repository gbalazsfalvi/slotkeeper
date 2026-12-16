# Find the last durable fact

Start from one affected workspace and one time interval. Identify which durable fact exists before restarting a process. Use the dashboard to choose the next check, then confirm the underlying receipt.

| Symptom | Check first | Safe next action |
| --- | --- | --- |
| Create response lost | My bookings and the original intent | Retry the same typed intent with the same key if it is still available. |
| Fresh holds fail but reads work | Issuer health, private identity, clock and charge window | Restore the issuer dependency. Preserve verification and the grant budget. |
| History present, Kafka empty | Topic generation, Live versus Newest, outbox age and publication timestamp | Allow a 30-second failed lease to become eligible. Verify schema lookup and publisher status. |
| Search current, risk stale | Risk lag, retries, dead letters and risk receipt | Separate a missing handoff from pending feature computation or inference. |
| Both receipts present, search empty | Workspace, filters, index backlog and individual bulk failures | Check the active alias and reconcile retained rows. |
| Alert arrives but slot taken | The watch ID and current assignment | Explain the intervening owner. The alert did not reserve the room. |
| Gateway returns 502 after a rebuild | Receiver health and gateway routing | Relaunch distributed-demo to recreate the gateway and check both instance identities. |

## Local instruments

Open Kafka UI on localhost port 8087. Grafana runs on 127.0.0.1 port 3017, Prometheus on 9097 and Kibana on 5629. Retry and DLT gauges reset on worker restart. Pending receipts come from the shared database. Summing that gauge across identical worker observations double-counts the queue.

---

[Telemetry.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Telemetry.java) · [Pipeline.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Pipeline.java) · [SearchIndex.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/SearchIndex.java) · [Driver](../../scripts/distributed.py)
