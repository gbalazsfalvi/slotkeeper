/** Validate a complete observation before calculating any delivery durations. */
import { readFile } from "node:fs/promises";

const modes = ["cancel", "expiry", "confirm-cancel"];
const incomplete = Object.freeze({ result: "INCOMPLETE" });

function instant(value) {
  if (typeof value !== "string") return NaN;
  const ms = Date.parse(value);
  return Number.isFinite(ms) && new Date(ms).toISOString() === value ? ms : NaN;
}

/**
 * Each cycle emits one watching stage followed by an observation for both clients.
 * An explicit failure survives even if the driver stopped before the first stage.
 * Never copy arbitrary input, diagnostic text or identifiers into the report.
 */
export function summarize(input, cycles) {
  if (!Number.isInteger(cycles) || cycles < 1 || cycles > 24) return incomplete;
  let rows;
  try {
    rows = input
      .trim()
      .split(/\r?\n/)
      .map((line) => JSON.parse(line));
  } catch {
    return incomplete;
  }
  if (rows.some((row) => row?.result === "ERROR")) return { result: "ERROR" };
  if (rows.some((row) => row?.result === "FAIL")) return { result: "FAIL" };
  if (rows.length !== 2 * cycles) return incomplete;

  const values = [];
  let previous = -Infinity;
  for (let i = 0; i < cycles; i++) {
    const start = rows[2 * i];
    const end = rows[2 * i + 1];
    const watchingAt = instant(start?.at);
    const finishedAt = instant(end?.at);
    if (
      start?.stage !== "watching" ||
      start.result !== undefined ||
      end?.result !== "PASS" ||
      end.stage !== undefined ||
      start.cycle !== i + 1 ||
      end.cycle !== start.cycle ||
      start.mode !== modes[i % modes.length] ||
      end.mode !== start.mode ||
      !(previous <= watchingAt && watchingAt <= finishedAt) ||
      !Array.isArray(end.observedMs) ||
      end.observedMs.length !== 2 ||
      !end.observedMs.every((v) => Number.isSafeInteger(v) && v >= 0)
    )
      return incomplete;
    previous = finishedAt;
    values.push(...end.observedMs);
  }

  values.sort((a, b) => a - b);
  const middle = values.length / 2;
  return {
    result: "PASS",
    cycles,
    observations: values.length,
    minMs: values[0],
    medianMs: (values[middle - 1] + values[middle]) / 2,
    maxMs: values.at(-1),
  };
}

if (import.meta.main) {
  let summary;
  try {
    const text = await readFile(process.argv[3], "utf8");
    summary = summarize(text, Number(process.argv[2]));
  } catch {
    summary = { result: "ERROR" };
  }
  console.log(JSON.stringify(summary));
  if (summary.result !== "PASS") process.exitCode = 1;
}
