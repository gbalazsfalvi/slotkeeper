# Choose a runtime deliberately

Use a Java 21 JDK, Node 24.14 or newer within the 24.x line, Git, Python 3 and local Docker with Compose. On Windows use PowerShell 7.4 or newer. The Bash path expects a native Linux environment with flock.

## Command map

Replace ACTION with one entry below. Invoke the launcher from the root of the owned checkout. The long experiments use separate resources and can run for hours.

```
./slotkeeper.ps1 ACTION
./slotkeeper.sh ACTION
```

| Action | Use and stopping point |
| --- | --- |
| up, status, down | Ordinary receiver on 4190 with private issuer, database and slot alerts. Stop using down. |
| verify | Locked build, formatting, Javadoc, web checks and integration tasks. No publication. |
| rehearse | Original scenario runner with separate teaching control. Use an owned synthetic fixture. |
| pqc-rehearse, pqc-measure | Signed security cases and comparative load study. Keep experimental arms confined to measurement. |
| intelligence-demo | Embedded analysis profile. Use intelligence-down to stop it. |
| distributed-demo | Two receivers, separate publisher and workers, search, inference, Registry, viewer and metrics. Use distributed-down. |
| events-verify | Fresh contract, failure, replay and paired handoff experiment. |
| distributed-verify, resilience-test | Distributed checks and fault drills on separate fixtures. |
| distributed-benchmark, ranking-research | Earlier transport studies and deterministic ranking reproduction. |

The launcher checks resource ownership. A port collision is a reason to identify the existing project. Keep named volumes and private runtime material together. Never resolve a conflict by pruning shared Docker resources.

---

[slotkeeper.ps1](../../slotkeeper.ps1) · [slotkeeper.sh](../../slotkeeper.sh) · [LOCAL PQC RUNTIME.md](../../docs/LOCAL_PQC_RUNTIME.md) · [DEPENDENCY VERIFICATION.md](../../docs/DEPENDENCY_VERIFICATION.md)
