package io.github.gbalazsfalvi.slotkeeper.measurement;

import static io.github.gbalazsfalvi.slotkeeper.measurement.JUnitObservations.Selector;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/** Maps explicit required tests and same-run process counters into the fixed public catalog. */
final class SecurityCollector {
  private SecurityCollector() {}

  static SecurityReport collect(
      Path root, Path processOutput, Instant started, String runId, String source, int exitCode)
      throws Exception {
    var tests = new JUnitObservations(root, started);
    var cases = new ArrayList<CaseObservation>();
    cases.add(
        new CaseObservation(
            SecurityCase.VERIFICATION_RUN,
            exitCode == 0 ? Outcome.PASS : Outcome.ERROR,
            Map.of(Observation.COMMANDS, exitCode == -1 ? 0L : 1L)));
    cases.add(
        tests.observe(
            SecurityCase.STRICT_PROFILE,
            protocol("PermitCodecTest", "verifiesAnActualMlDsa65Jws", 1),
            protocol("PermitCodecTest", "rejectsChangedSignature", 1),
            protocol("PermitCodecTest", "rejectsAnAlteredActor", 1),
            protocol("PermitCodecTest", "rejectsWrongPolicyBefore", 6),
            protocol("PermitCodecTest", "rejectsMalformedAnd", 5),
            protocol("PermitCodecTest", "rejectsAnOversized", 1),
            protocol("PermitCodecTest", "rejectsWrongClaimPolicyBefore", 8)));
    cases.add(
        tests.observe(
            SecurityCase.PROVIDER_VECTOR,
            protocol("MlDsa65SignaturesTest", "verifiesRfc9964", 1),
            protocol("MlDsa65SignaturesTest", "persistsOnlyTheFixedParameterSet", 1)));
    cases.add(
        tests.observe(
            SecurityCase.ISSUANCE_POLICY,
            issuer("JdbcGrantLedgerTest", "threeDistinctIntents"),
            issuer("JdbcGrantLedgerTest", "renewalKeepsItsNonce"),
            issuer("JdbcGrantLedgerTest", "concurrentRecoveryHasOneCharge"),
            issuer("JdbcGrantLedgerTest", "roleCanObserveClock"),
            issuer("JdbcGrantLedgerTest", "missingClockCapability")));
    cases.add(
        tests.observe(
            SecurityCase.SERVICE_IDENTITY,
            issuer("IssuerHttpsTest", "receiverReceivesVerifiableAuthority"),
            issuer("IssuerHttpsTest", "missingClientIdentity"),
            protocol("LeafPinningTest", "everyJsseEntryPoint", 1)));
    cases.add(
        tests.observe(
            SecurityCase.POST_LOCK_EXPIRY,
            application("PostgresBookingTest", "permitExpiryDuringAnObservedSqlLockWait")));
    cases.add(
        tests.observe(
            SecurityCase.ATOMIC_REDEMPTION,
            application("PostgresBookingTest", "aSpentNonceCannotCreate")));
    cases.add(
        tests.observe(
            SecurityCase.OUTAGE_RECEIPT,
            application("HttpSecurityTest", "lostResponseReplaysAfterPermitExpiry"),
            application("HttpSecurityTest", "anotherOwnerCannotCancelAndRevocation")));
    cases.add(
        tests.observe(
            SecurityCase.NONREFUNDABLE_BUDGET,
            application("HttpSecurityTest", "cancellingDoesNotRefundSignedApprovalBudget")));
    cases.add(
        tests.observe(
            SecurityCase.RENEWAL_RACE,
            issuer("JdbcGrantLedgerTest", "concurrentRenewalAndSigningFailure"),
            application("PqcSecurityRehearsalTest", "theSameGrantAcrossReceiverJvms")));
    cases.add(
        process(
            tests.observe(
                SecurityCase.ADMITTED_CONTENTION,
                application("PqcSecurityRehearsalTest", "oneHundredVerifiedAdmissions")),
            processOutput.resolve("contention.json"),
            runId,
            source));
    cases.add(
        process(
            tests.observe(
                SecurityCase.REPLICA_REPLAY,
                application("PqcSecurityRehearsalTest", "theSameGrantAcrossReceiverJvms")),
            processOutput.resolve("replay.json"),
            runId,
            source));
    cases.add(
        process(
            tests.observe(
                SecurityCase.TRUST_CUTOVER,
                application("PqcSecurityRehearsalTest", "stoppedAndDrainedReceivers")),
            processOutput.resolve("cutover.json"),
            runId,
            source));
    cases.add(
        tests.observe(
            SecurityCase.RETENTION_WINDOW,
            issuer("JdbcGrantLedgerTest", "retentionPreservesTheRenewalWindow"),
            application("PostgresBookingTest", "redemptionRetentionCannotShorten")));
    cases.add(
        tests.observe(
            SecurityCase.LEGACY_RECEIPT, application("HttpSecurityTest", "aHistoricalV1Receipt")));
    return new SecurityReport(source, cases);
  }

  private static Selector protocol(String type, String method, int count) {
    return new Selector("admission-protocol", "test", type, method, count);
  }

  private static Selector issuer(String type, String method) {
    return new Selector("issuer", "test", type, method, 1);
  }

  private static Selector application(String type, String method) {
    return new Selector("application", "integrationTest", type, method, 1);
  }

  static CaseObservation process(CaseObservation test, Path file, String runId, String source)
      throws Exception {
    if (test.outcome() != Outcome.PASS) return test;
    if (!Files.isRegularFile(file))
      return new CaseObservation(test.scenario(), Outcome.INCOMPLETE, test.observations());
    if (Files.size(file) > 16384)
      return new CaseObservation(test.scenario(), Outcome.ERROR, test.observations());
    var node = JsonMapper.builder().build().readTree(Files.readAllBytes(file));
    if (!Set.copyOf(node.propertyNames())
            .equals(Set.of("schema", "runId", "sourceSha256", "observations"))
        || !node.path("schema").asString("").equals("slotkeeper.process-observation.v1")
        || !node.path("runId").asString("").equals(runId)
        || !node.path("sourceSha256").asString("").equals(source))
      return new CaseObservation(test.scenario(), Outcome.INCOMPLETE, test.observations());
    var allowed =
        Map.ofEntries(
            Map.entry("admitted", Observation.ADMITTED),
            Map.entry("workers", Observation.WORKERS),
            Map.entry("earlyRejections", Observation.EARLY_REJECTIONS),
            Map.entry("sqlPeakWaiters", Observation.SQL_PEAK_WAITERS),
            Map.entry("overlappingWorkers", Observation.OVERLAPPING_WORKERS),
            Map.entry("chargedIntents", Observation.CHARGED_INTENTS),
            Map.entry("reservations", Observation.RESERVATIONS),
            Map.entry("receipts", Observation.RECEIPTS),
            Map.entry("redemptions", Observation.REDEMPTIONS),
            Map.entry("events", Observation.EVENTS),
            Map.entry("invariantViolations", Observation.INVARIANT_VIOLATIONS),
            Map.entry("oldTrustAccepted", Observation.OLD_TRUST_ACCEPTED),
            Map.entry("removedTrustRejected", Observation.REMOVED_TRUST_REJECTED),
            Map.entry("newTrustAccepted", Observation.NEW_TRUST_ACCEPTED),
            Map.entry("replayed", Observation.REPLAYED),
            Map.entry("slotConflicts", Observation.SLOT_CONFLICTS),
            Map.entry("databaseTimeouts", Observation.DATABASE_TIMEOUTS));
    var values = new EnumMap<Observation, Long>(Observation.class);
    values.putAll(test.observations());
    for (var entry : node.path("observations").properties()) {
      if (!allowed.containsKey(entry.getKey())
          || !entry.getValue().isIntegralNumber()
          || !entry.getValue().canConvertToLong())
        return new CaseObservation(test.scenario(), Outcome.ERROR, test.observations());
      values.put(allowed.get(entry.getKey()), entry.getValue().asLong());
    }
    Set<Observation> required =
        test.scenario() == SecurityCase.TRUST_CUTOVER
            ? Set.of(
                Observation.OLD_TRUST_ACCEPTED,
                Observation.REMOVED_TRUST_REJECTED,
                Observation.NEW_TRUST_ACCEPTED,
                Observation.WORKERS)
            : Set.of(
                Observation.ADMITTED,
                Observation.WORKERS,
                Observation.EARLY_REJECTIONS,
                Observation.SQL_PEAK_WAITERS,
                Observation.OVERLAPPING_WORKERS,
                Observation.CHARGED_INTENTS,
                Observation.RESERVATIONS,
                Observation.RECEIPTS,
                Observation.REDEMPTIONS,
                Observation.EVENTS,
                Observation.INVARIANT_VIOLATIONS,
                Observation.REPLAYED,
                Observation.SLOT_CONFLICTS,
                Observation.DATABASE_TIMEOUTS);
    if (!values.keySet().containsAll(required))
      return new CaseObservation(test.scenario(), Outcome.INCOMPLETE, values);
    boolean valid;
    if (test.scenario() == SecurityCase.TRUST_CUTOVER)
      valid =
          values.get(Observation.WORKERS) == 2
              && values.get(Observation.OLD_TRUST_ACCEPTED) == 2
              && values.get(Observation.REMOVED_TRUST_REJECTED) == 2
              && values.get(Observation.NEW_TRUST_ACCEPTED) == 2;
    else {
      long admissions = test.scenario() == SecurityCase.ADMITTED_CONTENTION ? 100 : 2;
      valid =
          values.get(Observation.ADMITTED) == admissions
              && values.get(Observation.WORKERS) == 2
              && values.get(Observation.OVERLAPPING_WORKERS) == 2
              && values.get(Observation.SQL_PEAK_WAITERS) >= 2
              && values.get(Observation.CHARGED_INTENTS) == (admissions == 100 ? 100 : 1)
              && values.get(Observation.RESERVATIONS) == 1
              && values.get(Observation.RECEIPTS) == 1
              && values.get(Observation.REDEMPTIONS) == 1
              && values.get(Observation.EVENTS) == 1
              && values.get(Observation.INVARIANT_VIOLATIONS) == 0
              && values.get(Observation.REPLAYED)
                      + (values.get(Observation.SLOT_CONFLICTS))
                      + values.get(Observation.DATABASE_TIMEOUTS)
                  == admissions - 1;
      if (admissions == 2) valid &= values.get(Observation.REPLAYED) == 1;
    }
    return new CaseObservation(test.scenario(), valid ? Outcome.PASS : Outcome.FAIL, values);
  }
}
