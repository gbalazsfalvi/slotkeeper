# A five-minute system tour

Use two browser profiles so each person has an independent session. The account details in the repository guide are for local synthetic data. Pick a future slot that can be released at the end of the exercise.

## Set up the experiment

1. From the repository root run `./slotkeeper.ps1 distributed-demo` in PowerShell or `./slotkeeper.sh distributed-demo` in Bash. Wait for the gateway message before opening the browser.
2. Open `http://127.0.0.1:4208` as Morgan in Harbor Works. Choose Activity, then Watch Kafka live. Leave Live running. An empty table is expected before the next transition.
3. In the other profile, sign in as Alex. Select a room and place a hold. Record the time and room. Release the hold using the same profile.
4. In Kafka expand the two newest records. Compare `eventId`, `correlationId` and `memberReference`. In Activity refresh Event explorer and compare the IDs. Use History for the committed transitions.

## Predict before inspecting

| Observation | Expected result |
| --- | --- |
| Event IDs | Two distinct values, one for each transition |
| Correlation ID | One value shared by the same reservation |
| Event order | Live rows may show the newer cancellation first |
| Search initially empty | Check the scoped ledger first, then refresh after indexing |
| No retry or DLT rows | Ordinary delivery has no reason to create them |

> Cleanup · A released hold frees capacity. It leaves history and the issuer charge intact. Avoid repeatedly creating fresh intents to refresh the screen. Use the Newest mode to read existing Kafka records.

---

[WALKTHROUGH.md](../../docs/WALKTHROUGH.md) · [product.spec.ts](../../web/e2e/product.spec.ts) · [intelligence.journey.ts](../../web/e2e/intelligence.journey.ts) · [slot-alerts.journey.ts](../../web/e2e/slot-alerts.journey.ts)
