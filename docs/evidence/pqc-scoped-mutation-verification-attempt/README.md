# First scoped mutation verification attempt

The fresh verification command finished with exit 1 and reported ERROR at source 666b84c27c9152515470267a2521ecc37b53b87d4414ae6bb4981110f2e23d95. The native application integration task ran 63 cases with one failure. DatabaseTimeTest.aPastObservationAheadOfWallTimeDoesNotBreakHoldConfirmOrCancel failed during test setup. The fixture calculated its target from a wall-clock read. PostgreSQL rejected the subsequent update because the target preceded the already recorded decision time. The database kept its recorded decision time.

The [original export](report.json) and [execution provenance](provenance.json) retain this result. This attempt stopped before browser or benchmark execution.
