# Where a request travels

The same booking code can run behind one loopback port or a gateway with two receivers. The distributed profile moves publication, indexing and scoring out of the request process.

![The gateway and issuer serve different traffic. Both receivers share the booking database.](figures/topology.svg)

## Follow the process boundary

The normal launch serves the React bundle and same-origin API from the receiver on port 4190. The distributed launch exposes the gateway on 4208 and receivers on 4206 and 4207. Session rows live in PostgreSQL, so subsequent requests can reach a different receiver.

The issuer has a private HTTPS endpoint. Only it mounts the signing key. An API receiver runs the rejection flusher and the slot-alert relay. The dedicated analytics publisher and workers run a separate entry point from the application artifact. Each process has its own pool and identity.

## What scale-out leaves shared

A second receiver can handle a request while its peer is unavailable. The pair still depends on one database and one issuer. The two analytics workers share the broker and data store. A single broker with replication factor one provides no replica failover. A process diagram alone cannot establish availability.

---

[compose.yaml](../../compose.yaml) · [compose.distributed.yaml](../../compose.distributed.yaml) · [compose.events.yaml](../../compose.events.yaml) · [Worker.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Worker.java)
