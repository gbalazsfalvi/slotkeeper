# Canonical local adoption

The local `main` checkout was built and started through the normal `up` command against its existing V001/V002 PostgreSQL volume. V003/V004 were additive. All 22 earlier reservation IDs, 29 complete receipt rows, 48 complete event rows and the original eight private configuration values were preserved.

An actual signed hold returned 201. The second Docker receiver recovered the same committed receipt with 200; cancellation followed. SQL scoped to that booking observed one grant, redemption, hold and receipt, plus two events. Receiver mounts exclude the issuer's private key. The issuer cannot read/write bookings or update the clock directly; it can invoke the bounded clock capability. The temporary second receiver was stopped afterward; the normal product remains at http://127.0.0.1:4190.

## Exact source qualification

The final [measured collection](../pqc-admission-fenced/README.md) identifies exact execution-input bytes with SHA-256 `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`. A normal Git checkout follows this repository's LF attributes. Five measured working files contained CRLF bytes; the canonical checkout's exact input SHA-256 is `31ada5cdcee03d1bf1ccaa07e8d5b6c6e9698bb32115e993518e9597e32a221e`.

All 261 execution inputs have the same Git-normalized contents. Of those, 256 are byte-identical; the five remaining files differ only by CRLF-to-LF conversion. No Java source or test differs. [Observations](observations.json) enumerate each difference, both exact hashes and the identical normalized Git blob. The actual `SourceSnapshot` implementation captured the [canonical manifest](source-manifest.json); its bytes are preserved here.

The normal build and signed two-receiver HTTP/SQL adoption are independent observations on this checkout. The timed comparison was not rerun after checkout normalization, and its original identity and failed gates are unchanged. No performance result is transferred to the canonical byte hash as a new measurement. This is local verification, not remote deployment or production validation.

Private passwords, keys, complete permits, session state, process logs and booking identifiers are excluded. [SHA-256 inventory](sha256sums.txt) covers the public files.
