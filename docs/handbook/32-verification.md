# How to challenge these claims

Choose a claim, find the smallest reproducible counterexample and identify the observation that would overturn it. Keep the tested revision, launch profile, input seed and denominator with every result.

| Claim | Falsifying observation | Reproduction entry |
| --- | --- | --- |
| One live assignment | Two active owners after a concurrent commit | PostgresBookingTest and the signed race |
| Single-use authority | A second booking redeems an already used nonce | PqcSecurityRehearsalTest |
| Retried create is safe | The same intent creates a second reservation | SignedHoldCreationTest and holdRecovery.test.tsx |
| Alert delivery is recoverable | The inbox changes without matching the watched assignment | Alert integration cases and the slot-alert journey |
| Handoffs are independent | A risk failure prevents search from obtaining its receipt | events-verify with a controlled risk failure |
| A case has one current version | Two initial decisions both increment version zero | DecisionTest and the intelligence rehearsal |
| Daily comparison is fair | The four lists use different eligible populations | RankingTest and ranking-research |

## Reproduce the reading

```
python -B -m unittest discover -s scripts/tests
python -B scripts/evidence.py
node scripts/handbook/build.cjs --check
```

The first two commands check stored observations and supporting scripts. The third checks the handbook against its sources. To repeat live behaviour, use the named launcher profiles. Frozen reports remain evidence for their original inputs. A passing verification today cannot certify a different revision or a real deployment.

---

[ArchitectureTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/architecture/ArchitectureTest.java) · [EvidenceIngestionTest.java](../../measurement/src/test/java/io/github/gbalazsfalvi/slotkeeper/measurement/EvidenceIngestionTest.java) · [Evidence-check](../../scripts/evidence.py) · [Delivery-log](../../docs/DELIVERY.md)
