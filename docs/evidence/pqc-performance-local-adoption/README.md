# Performance correction: canonical local adoption

The reviewed correction was integrated into local `main`, built and started through the normal `up` command at http://127.0.0.1:4190. Its existing V001–V004 database was retained without a schema change, history reset, password change or key rotation. All **23 earlier reservation IDs**, **30 complete receipt rows**, **50 complete event rows**, **17 configuration values** and **12 material files** survived the adoption checks.

A real signed hold completed with HTTP 201; the full attempt-status list remains in the observations. A distinct second Docker receiver recovered the exact receipt with HTTP 200, then cancellation completed. The two receiver containers used the same current image. Booking-scoped SQL observed one grant, redemption, reservation and receipt, plus two events. Receiver mounts exclude the issuer private key. The issuer role cannot read/write bookings or update the clock directly, but can execute its bounded clock capability. The temporary second receiver was stopped afterward; the ordinary local product, issuer and database remain running.

## Exact source qualification

The [complete native performance collection](../pqc-scoped-mutation-performance/README.md) has measured input SHA-256 `7c879772ba9f7564c8e282fa00c579761cf82911185e32d54ac9edc5fb28be5c`. The normal Git checkout follows LF attributes and has exact input SHA-256 `eafb503cd8f0f9f4cff5355281efd0159431fdc82be679f06da641f43db99836`. Of 265 inputs, 260 are byte-identical; the same five previously recorded non-Java files differ only by line endings. Every Java source/test is byte-identical. Git-normalized contents agree. [Observations](observations.json) identify the five paths, both hashes and normalized blobs; the actual [canonical manifest](source-manifest.json) preserves its own input bytes.

The normal build and signed HTTP/SQL adoption are independent functional observations. The timed comparison was not rerun under the normalized byte identity, and its 54 passing gates are not reassigned to this new hash as a new experiment. Native timing does not establish Docker throughput or production capacity. The [earlier adoption record](../pqc-admission-local-adoption/README.md), original failed collections and their identities remain immutable.

Private configuration values, material bytes, session state, complete permits, process logs and booking identifiers are excluded. [Byte inventory](sha256sums.txt) covers these public files. This is local verification; no GitHub or website deployment is included.
