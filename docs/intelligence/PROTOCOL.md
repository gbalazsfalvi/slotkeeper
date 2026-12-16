# Intelligence experiment 01 • pre-run protocol

Compare crisp rules, a zero-order Sugeno system and Isolation Forest. Unit of analysis is a member's one-hour episode. Use the same event-time history for all models and evaluate every episode, including rule negatives. Exclude active holds from outcome denominators. Model inputs do not include scenario or truth labels. Use 10 disjoint seed groups, normal-only training, independent calibration and later unseen test members (at least 100,000 test episodes combined). Include benign competition, changed plans, abandoned sessions, recurring holds and a held-out pattern. Labels describe simulated intent, not guilt. Never learn from investigator dispositions.

Set a 1% empirical false-positive ceiling per model on calibration negatives, accepting conservative ties. Freeze before testing. Report precision, recall, FPR, average precision (step PR area), counts, detection delay, latency, CPU and peak memory. Bootstrap by seed for 95% intervals. Separate live thresholds from calibrated comparisons. Retain all observed outcomes including missing or failed runs. No assumption of ML superiority.

Measure the same signed booking requests with and without the analytics profile. Preserve all existing acceptance thresholds. Test duplicate delivery, rebuilding, service interruption, cross-workspace access, review races and the signed workflow. No public actions in these commands.

## Sensitivity run 02

Run 01 generated nearly periodic hold intervals conditional on volume. Preserve that result and repeat all splits with independently sampled slack around a minimum 201-second interval (every fourth approval remains legal). Keep the same scoring code, calibration rule and test size. Refit on the new normal-only population. Report the 70-point exploratory operating point separately. Use the calibrated rule cutoff in the demo. This is a sensitivity analysis, not independent confirmation on real users.
