# Curated README link corrections — 20 November 2026

Four locally curated comparison READMEs linked to `comparison/provenance.json`, but the comparison exporter never generated that separate file. The original `report.json` already contains the actual revision, start/finish times, execution-input identity and frozen-workload identity. Only each curated README link/label and its outer curation inventory were corrected. No provenance file was synthesized.

All original comparison reports, run observations, source manifests, workload bytes and exporter inventories remain byte-identical. No numerical result, FAIL/ERROR/INCOMPLETE, source identity or earlier ZIP changed. Previously committed curation metadata remains recoverable from its original Git commit. The correction applies to local snapshots introduced during this investigation; no published release tag or frozen original release evidence changed.

| Curated snapshot | README hash before link correction | README hash afterward | Original comparison files verified unchanged |
| --- | --- | --- | --- |
| pqc-observed-load-comparison | `f1a5fa15287c900674db7e5c0a38b91b33fa1fadf8668ede9acc019115cd9de7` | `1656e9c4ce84d83bf7465111564b649011701aeca0079b199b46a5765549fb0e` | 21 |
| pqc-transaction-setup-performance | `0e55db527d8b34a1879639f0ce32068453cba3afb883b7d0e7eae1e4b92957a8` | `1f5e9760c83369c833ff38e030254533b3d38198d18fa4be36cfc36e5595a89d` | 21 |
| pqc-timed-driver-performance | `df48730ce55cb5d3848b4925a93177ad285bc18bb4ffbf0ad4dae07646bd728a` | `0c536d0810615b518119b6f8dee492dddb53e7ab59fd9665422706277a9ffba4` | 21 |
| pqc-timed-driver-complete-performance | `0d8123de455173b40c4e9d5be7e2dd37f88c4aa919d02ec7bacbbb8de540ef0b` | `8805855b9def1e5885e08e858d0c83898aad8618f5161fc389b15c6f377ebc63` | 21 |

The outer curation inventory now covers the corrected README bytes. This is a disclosed metadata correction, not a new experiment or a rewritten measurement. The [evidence index](README.md) identifies all source-specific observations.
