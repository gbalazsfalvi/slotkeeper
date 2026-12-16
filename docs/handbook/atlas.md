# Implementation atlas

Generated from the local checkout. Follow a link to inspect the exact contract. [Handbook](README.md)

## Build graph

| Module | Declared project edges including test scopes |
| --- | --- |
| [core](../../core/build.gradle.kts) | None |
| [application](../../application/build.gradle.kts) | implementation → core, implementation → analytics, implementation → admission-protocol |
| [verification](../../verification/build.gradle.kts) | None |
| [training-target](../../training-target/build.gradle.kts) | None |
| [admission-protocol](../../admission-protocol/build.gradle.kts) | api → core |
| [issuer](../../issuer/build.gradle.kts) | implementation → admission-protocol |
| [measurement](../../measurement/build.gradle.kts) | implementation → core, implementation → admission-protocol, implementation → application, implementation → issuer |
| [analytics](../../analytics/build.gradle.kts) | None |

## API surface

Controller routes plus the two Spring Security actions. The issuer is private. See the [API guide](../API.md) for request bodies and status codes.

| Service | Method | Route | Handler |
| --- | --- | --- | --- |
| application | POST | `/api/workspaces/{workspace}/holds` | [ReservationController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/ReservationController.java) |
| application | POST | `/api/workspaces/{workspace}/reservations/{id}/confirm` | [ReservationController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/ReservationController.java) |
| application | POST | `/api/workspaces/{workspace}/reservations/{id}/cancel` | [ReservationController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/ReservationController.java) |
| application | GET | `/api/workspaces/{workspace}/reservations/{id}` | [ReservationController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/ReservationController.java) |
| application | GET | `/api/workspaces/{workspace}/my-bookings` | [ReservationController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/ReservationController.java) |
| application | POST | `/api/workspaces/{workspace}/rooms` | [RoomController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/RoomController.java) |
| application | PATCH | `/api/workspaces/{workspace}/rooms/{id}` | [RoomController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/RoomController.java) |
| application | GET | `/api/session` | [SessionController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/SessionController.java) |
| application | GET | `/api/csrf` | [SessionController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/SessionController.java) |
| application | GET | `/api/instance` | [SessionController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/SessionController.java) |
| application | GET | `/api/workspaces/{workspace}/slot-alerts` | [SlotAlertController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/SlotAlertController.java) |
| application | POST | `/api/workspaces/{workspace}/slot-alerts` | [SlotAlertController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/SlotAlertController.java) |
| application | POST | `/api/workspaces/{workspace}/slot-alerts/{id}/dismiss` | [SlotAlertController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/SlotAlertController.java) |
| application | GET | `/api/workspaces` | [WorkspaceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/WorkspaceController.java) |
| application | GET | `/api/workspaces/{workspace}/rooms` | [WorkspaceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/WorkspaceController.java) |
| application | GET | `/api/workspaces/{workspace}/availability` | [WorkspaceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/WorkspaceController.java) |
| application | GET | `/api/workspaces/{workspace}/activity` | [WorkspaceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/http/WorkspaceController.java) |
| application | GET | `/api/workspaces/{workspace}/analytics` | [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) |
| application | GET | `/api/workspaces/{workspace}/analytics/rankings` | [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) |
| application | GET | `/api/workspaces/{workspace}/events` | [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) |
| application | GET | `/api/workspaces/{workspace}/investigations` | [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) |
| application | POST | `/api/workspaces/{workspace}/investigations/{id}/decisions` | [IntelligenceController.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/IntelligenceController.java) |
| issuer | POST | `/v1/hold-permits` | [IssuerController.java](../../issuer/src/main/java/io/github/gbalazsfalvi/slotkeeper/issuer/IssuerController.java) |
| issuer | GET | `/health` | [IssuerController.java](../../issuer/src/main/java/io/github/gbalazsfalvi/slotkeeper/issuer/IssuerController.java) |
| application | POST | `/api/session` | [SecurityConfiguration.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/security/SecurityConfiguration.java) |
| application | POST | `/api/logout` | [SecurityConfiguration.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/security/SecurityConfiguration.java) |

## Database evolution

Objects listed here are table introductions. For triggers, policies, grants, new columns and maintenance functions inspect the full migration.

| Migration | Introduced tables |
| --- | --- |
| [V001__baseline.sql](../../application/src/main/resources/db/migration/V001__baseline.sql) | `users`, `workspaces`, `workspace_memberships`, `rooms`, `slots`, `reservations`, `actor_booking_guards`, `workspace_room_guards`, `idempotency_records`, `booking_events`, `rate_buckets`, `spring_session`, `spring_session_attributes` |
| [V002__durable_decision_clock.sql](../../application/src/main/resources/db/migration/V002__durable_decision_clock.sql) | `decision_clock` |
| [V003__signed_hold_admission.sql](../../application/src/main/resources/db/migration/V003__signed_hold_admission.sql) | `admission_guards`, `admission_grants`, `admission_redemptions` |
| [V004__bounded_admission_retention.sql](../../application/src/main/resources/db/migration/V004__bounded_admission_retention.sql) | See migration |
| [V005__slot_alerts.sql](../../application/src/main/resources/db/migration/V005__slot_alerts.sql) | `slot_alerts`, `slot_alert_outbox` |
| [V006__intelligence.sql](../../application/src/main/resources/db/migration/V006__intelligence.sql) | `analytics_events`, `analytics_assessments`, `analytics_reviews`, `analytics_quarantine` |
| [V007__distributed_analytics.sql](../../application/src/main/resources/db/migration/V007__distributed_analytics.sql) | `analytics_nodes` |
| [V008__booking_envelopes.sql](../../application/src/main/resources/db/migration/V008__booking_envelopes.sql) | See migration |

## Test entry points

Classes and browser journeys grouped by source tree. See the delivery log for execution status.

### core

[HoldPermitTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/admission/HoldPermitTest.java) · [SlotAlertPolicyTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/alert/SlotAlertPolicyTest.java) · [BookingPolicyTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/BookingPolicyTest.java) · [DomainContractTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/DomainContractTest.java) · [ReservationServiceTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/ReservationServiceTest.java)

### application

[IssuerClientTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/admission/IssuerClientTest.java) · [SignedHoldCreationTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/admission/SignedHoldCreationTest.java) · [ReleaseMessageTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/alerts/ReleaseMessageTest.java) · [ArchitectureTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/architecture/ArchitectureTest.java) · [HttpSecurityTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/http/HttpSecurityTest.java) · [PqcSecurityRehearsalTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/http/PqcSecurityRehearsalTest.java) · [BookingContractTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingContractTest.java) · [BookingWireTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingWireTest.java) · [DecisionTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/DecisionTest.java) · [DeliveryPlanTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/DeliveryPlanTest.java) · [DistributionTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/DistributionTest.java) · [RankingTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/RankingTest.java) · [TelemetryTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/TelemetryTest.java) · [DatabaseTimeTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/DatabaseTimeTest.java) · [JdbcBookingUnitOfWorkTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/JdbcBookingUnitOfWorkTest.java) · [PostgresBookingTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/PostgresBookingTest.java) · [ApiProblemsTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/security/ApiProblemsTest.java) · [PasswordWorkBudgetTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/security/PasswordWorkBudgetTest.java)

### verification

[BoundedBodySubscriberTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/BoundedBodySubscriberTest.java) · [DatabaseStateProbeTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/DatabaseStateProbeTest.java) · [EvidenceSafetyTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/EvidenceSafetyTest.java) · [HttpRequestBatchTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/HttpRequestBatchTest.java) · [PreparationFailureHttpTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/PreparationFailureHttpTest.java) · [RateWindowVerdictTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/RateWindowVerdictTest.java) · [RunnerSemanticsTest.java](../../verification/src/test/java/io/github/gbalazsfalvi/slotkeeper/verification/RunnerSemanticsTest.java)

### training-target

[TrainingFixtureTest.java](../../training-target/src/test/java/io/github/gbalazsfalvi/slotkeeper/training/TrainingFixtureTest.java) · [TrainingTargetOptionsTest.java](../../training-target/src/test/java/io/github/gbalazsfalvi/slotkeeper/training/TrainingTargetOptionsTest.java)

### admission-protocol

[LeafPinningTest.java](../../admission-protocol/src/test/java/io/github/gbalazsfalvi/slotkeeper/permit/LeafPinningTest.java) · [MlDsa65SignaturesTest.java](../../admission-protocol/src/test/java/io/github/gbalazsfalvi/slotkeeper/permit/MlDsa65SignaturesTest.java) · [PermitCodecTest.java](../../admission-protocol/src/test/java/io/github/gbalazsfalvi/slotkeeper/permit/PermitCodecTest.java) · [WorkspaceCapacityTest.java](../../admission-protocol/src/test/java/io/github/gbalazsfalvi/slotkeeper/permit/WorkspaceCapacityTest.java)

### issuer

[IssuerHttpsTest.java](../../issuer/src/test/java/io/github/gbalazsfalvi/slotkeeper/issuer/IssuerHttpsTest.java) · [JdbcGrantLedgerTest.java](../../issuer/src/test/java/io/github/gbalazsfalvi/slotkeeper/issuer/JdbcGrantLedgerTest.java)

### measurement

[BenchmarkGateTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/BenchmarkGateTest.java) · [ComparisonExportTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/ComparisonExportTest.java) · [ComparisonMethodsTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/ComparisonMethodsTest.java) · [EvidenceIngestionTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/EvidenceIngestionTest.java) · [FixtureConnectionReuseTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/FixtureConnectionReuseTest.java) · [FixtureSmokeTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/FixtureSmokeTest.java) · [LocalExecutionTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/LocalExecutionTest.java) · [MeasurementBoundaryTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/MeasurementBoundaryTest.java) · [ResponseAcknowledgementsTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/ResponseAcknowledgementsTest.java) · [SecurityReportTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/SecurityReportTest.java) · [ServerWorkFenceTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/ServerWorkFenceTest.java) · [SourceSnapshotTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/SourceSnapshotTest.java) · [TelemetryWiringTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/TelemetryWiringTest.java) · [TimedHoldDriverTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/TimedHoldDriverTest.java)

### analytics

[BehaviourTest.java](../../analytics/src/test/java/io/github/gbalazsfalvi/slotkeeper/analytics/BehaviourTest.java)

### Web and Python

[intelligence.journey.ts](../../web/e2e/intelligence.journey.ts) · [product.spec.ts](../../web/e2e/product.spec.ts) · [slot-alerts.journey.ts](../../web/e2e/slot-alerts.journey.ts) · [App.test.tsx](../../web/src/App.test.tsx) · [holdExpiry.test.tsx](../../web/src/reservations/holdExpiry.test.tsx) · [holdRecovery.test.tsx](../../web/src/reservations/holdRecovery.test.tsx) · [slotAlerts.test.tsx](../../web/src/reservations/slotAlerts.test.tsx) · [hooks.test.tsx](../../web/src/shared/hooks.test.tsx) · [Launcher.Tests.ps1](../../scripts/tests/Launcher.Tests.ps1) · [PqcMaterial.Tests.ps1](../../scripts/tests/PqcMaterial.Tests.ps1) · [slot-alerts-report.test.mjs](../../scripts/tests/slot-alerts-report.test.mjs) · [test_booking_evidence.py](../../scripts/tests/test_booking_evidence.py) · [test_evidence.py](../../scripts/tests/test_evidence.py) · [test_kafka_ui.py](../../scripts/tests/test_kafka_ui.py) · [test_warmup.py](../../scripts/tests/test_warmup.py) · [test_experiment.py](../../intelligence/test_experiment.py) · [test_ranking.py](../../intelligence/test_ranking.py)
