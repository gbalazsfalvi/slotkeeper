# Local issuer-backed runtime

The normal product now requires signed admission for fresh holds. Use the owned
launcher; starting an old standalone web process is not an unsigned fallback.

```powershell
./slotkeeper.ps1 up
./slotkeeper.ps1 status
./slotkeeper.ps1 down

# A separate checkout can coexist with another local Slotkeeper instance.
./slotkeeper.ps1 up -Port 4196 -DatabasePort 55429
```

```bash
./slotkeeper.sh up
./slotkeeper.sh up --port 4196 --database-port 55429
```

Windows Git Bash delegates to the PowerShell launcher. The native Linux branch has
equivalent private configuration/material checks and ownership guards; distinguish
its syntax/shared-bootstrap checks from a full observed native Linux launch.

Ports are stored with the checkout's private runtime identity. A later explicit
port argument cannot silently relocate an existing owned database/runtime. Host
ports bind only to loopback. The issuer has no published host port and is reachable
only on the owned private Compose network.

## Startup and existing volumes

The launcher validates ownership labels on containers, exact-name volumes and
networks, validates the local Docker endpoint, builds locked artifacts and checks
the complete private-material inventory before starting services. Existing v1
configuration receives new issuer/TLS fields while retaining its original project,
owner, database credentials and instance identities. Its prior file is retained
privately as `compose.env.pre-pqc`; no database volume is deleted.

All configured receiver writers and the issuer are stopped before the upgrade.
An owner-only provisioning container installs the restricted issuer login for a
fresh **or existing** PostgreSQL volume. The migration process receives only the
migrator identity, validates the original migration checksums and applies additive
V003/V004 for admission and V005 for slot alerts. It never receives the database owner password. The issuer starts next;
the primary receiver starts only after the issuer's authenticated health check.
The second receiver is an explicit rehearsal service.

| Process | Database authority | Private material |
| --- | --- | --- |
| Owner-only provisioner | Role provisioning | No service/signing keys |
| One-shot migrator | Schema migrations and synthetic fixture seeding | No service/signing keys |
| Issuer | Grant ledger and fixed clock/retention capabilities | Issuer TLS key and ML-DSA-65 key; health-only probe identity |
| Receiver one | Existing booking/session role and nonce redemption | Its own TLS key and signing **public** key |
| Receiver two | Same scoped booking role, separate process | Its own different TLS key and signing **public** key |
| KRaft broker | No database role or database network membership | No booking, session or signing keys |
| Teaching fixture | No product database/network membership | No product keys or credentials |

Compose starts Kafka on the internal `releases` network. The receivers join
both networks. No Kafka or controller port is published. Each receiver runs an
independent publisher and a member of the shared delivery group. The broker
has its own labelled volume. Ordinary shutdown preserves that volume alongside
the database. See [Slot alerts](SLOT_ALERTS.md) for a two-session walkthrough.

The issuer role cannot select or mutate booking tables or directly access/update
the clock table. Runtime cleanup uses fixed argument-free functions and bounded
batches, without arbitrary deletion permissions on admission tables.

## Private files

Each checkout generates independent identities under ignored
`.local/runtime/pqc-material/`. Four self-signed EC transport identities support
mutual TLS; a separate ML-DSA-65 key signs permits. Public leaf pins are checked
against the persisted configuration. No password or private key is printed. The
bootstrap password is passed through a process-scoped environment variable, not a
command argument.

Receivers mount exactly their own identity, issuer trust and signing-public-key
files, individually and read-only. They do not mount the parent material folder
or issuer signing-key file. Missing host files cannot become empty Docker-created
directories: private mounts set `create_host_path: false`. Corrupt, partial,
unexpected, escaping or symlinked inventories fail before startup. A changed leaf
pin requires an explicit stopped/drained trust replacement rather than silent
regeneration.

On Linux, the private runtime directory is owner-only; individually mounted key
files are readable by the non-root container UID through the specific read-only
mount. This does not protect secrets from the local account/Docker administrator.
PKCS#8 signing material is a local file, not a KMS/HSM-backed production key service.

## Operational boundaries

`down` stops only the checkout's owned resources and retains its database volume.
No command performs Docker prune, remote Docker operations, global configuration
changes, a Git push or a deployment. The original published v0.1.0 tag and frozen
evidence remain historical records.

Trust replacement must stop issuance and **all** receiver writers that share the
database, drain them, replace material/trust, restart all processes and resume
writes. A receiver left running can still trust its old key. This milestone does
not provide instantaneous online key revocation.

The browser remains a local HTTP session/CSRF application. The internal mTLS link
is classical TLS 1.3; the application permits use ML-DSA-65. See
[the trust and replay contract](ADMISSION.md) for that distinction and the residual
many-account/compromised-receiver risks.


## Disposable evidence commands

`pqc-rehearse` (also `rehearse`) runs fresh strict checks and exports the current signed-admission catalog. `pqc-measure` runs the frozen historical-baseline/four-signed-arm experiment. `pqc-browser` starts a fresh signed fixture for each desktop/mobile browser project, so one viewport cannot consume the other's nonrefundable allowance.

These commands create their own loopback-only PostgreSQL fixture and independent Java processes. They do not reuse/reset the persistent Compose database or require stopping its normal product. Private synthetic sessions, keys, raw process logs and diagnostic data remain under `.local/`; public typed reports go to fresh `artifacts/` directories. Normal product launch and neither evidence command has a publication capability.

The comparison's historical baseline binary is an explicit local prerequisite; a missing or different binary remains an error. See [the complete method](PQC_MEASUREMENTS.md). An interrupted run without a completed report remains incomplete. The frozen shared host/JVM constraints also mean a failed latency/headroom gate must not be presented as a passing production-capacity result.
