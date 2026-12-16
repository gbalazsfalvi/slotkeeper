# The code behind the process map

A Gradle dependency says which types an artifact may use. A runtime connection says which process can exercise a capability. Confusing the two would put the signing key on the wrong side of the design.

![Selected dependency paths. Application also uses core directly. The protocol exposes core to the issuer.](figures/modules.svg)

## Eight modules, four responsibilities

| Area | Modules | Boundary |
| --- | --- | --- |
| Product | core, application | Values and ports stay independent of JDBC, HTTP and Spring. The application assembles adapters. |
| Authority | admission-protocol, issuer | Shared verification profile, separate signer, private grant ledger. |
| Analysis | analytics | Java event windows, features and reference models. Python serves forest scores separately. |
| Evidence | verification, training-target, measurement | Independent observations, isolated teaching fixture and controlled comparison arms. |

The browser lives under `web/`. The normal application packages its build. A measurement process may compose both executables and select an experimental comparison arm. That ability stays outside the product classpath. Treat any proposed dependency from a shipping module to a fixture as an architecture change.

---

[settings.gradle.kts](../../settings.gradle.kts) · [build.gradle.kts](../../application/build.gradle.kts) · [ArchitectureTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/architecture/ArchitectureTest.java) · [MeasurementBoundaryTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/MeasurementBoundaryTest.java)
