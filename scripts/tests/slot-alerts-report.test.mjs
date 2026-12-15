import assert from "node:assert/strict";
import { test } from "node:test";
import { summarize } from "../slot-alerts-report.mjs";

const watch = {
  cycle: 1,
  mode: "cancel",
  stage: "watching",
  at: "2026-12-15T12:00:00.000Z",
};
const delivered = {
  cycle: 1,
  mode: "cancel",
  result: "PASS",
  observedMs: [532, 31030],
  at: "2026-12-15T12:00:32.000Z",
};
const log = (...items) =>
  items.map((item) => JSON.stringify(item)).join("\r\n") + "\r\n";

test("both clients count and slow deliveries stay in the reported range", () => {
  const summary = summarize(log(watch, delivered), 1);
  assert.deepEqual(summary, {
    result: "PASS",
    cycles: 1,
    observations: 2,
    minMs: 532,
    medianMs: 15781,
    maxMs: 31030,
  });
});

test("the midpoint is calculated across both subscribers and the full rotation", () => {
  const input = ["cancel", "expiry", "confirm-cancel"].flatMap((mode, i) => {
    const cycle = i + 1;
    return [
      {
        ...watch,
        cycle,
        mode,
        at: new Date(Date.parse(watch.at) + i * 300000).toISOString(),
      },
      {
        ...delivered,
        cycle,
        mode,
        at: new Date(Date.parse(delivered.at) + i * 300000).toISOString(),
        observedMs: [
          [41, 52],
          [30, 20],
          [60, 10],
        ][i],
      },
    ];
  });
  const summary = summarize(log(...input), 3);
  assert.equal(summary.observations, 6);
  assert.equal(summary.medianMs, 35.5);
});

test("incomplete or duplicated cycles cannot certify a run", () => {
  for (const input of [
    "",
    log(watch),
    log(watch, delivered),
    log(watch, delivered, watch, delivered),
  ]) {
    assert.equal(summarize(input, 2).result, "INCOMPLETE");
  }
  assert.equal(summarize(log(watch, delivered, watch), 1).result, "INCOMPLETE");
});

test("a recorded error is preserved without echoing private input", () => {
  const row = {
    cycle: 1,
    result: "ERROR",
    type: "private diagnostic",
    at: watch.at,
  };
  assert.deepEqual(summarize(log(watch, row), 1), { result: "ERROR" });
  assert.deepEqual(summarize(log(row), 1), { result: "ERROR" });
  assert.deepEqual(summarize("broken line", 1), { result: "INCOMPLETE" });
});

test("rejects malformed, unordered and mismatched observations", () => {
  for (const replacement of [
    { mode: "expiry" },
    { cycle: 2 },
    { result: "FAIL" },
    { at: "not a time" },
    { at: "2026-12-14T12:00:00.000Z" },
    { observedMs: [0] },
    { observedMs: [0, -5] },
    { observedMs: ["400", 50] },
    { observedMs: [1, 2, 3] },
  ]) {
    assert.notEqual(
      summarize(log(watch, { ...delivered, ...replacement }), 1).result,
      "PASS",
    );
  }
  assert.equal(
    summarize(log(watch, { ...delivered, result: "FAIL" }), 1).result,
    "FAIL",
  );
});

test("only accepts explicit cycle counts supported by the observation driver", () => {
  for (const count of [0, -1, 25, 1.5, NaN]) {
    assert.equal(summarize("", count).result, "INCOMPLETE");
  }
});
