/**
 * Optional, synthetic end-to-end observation for a disposable Slotkeeper launch.
 * Uses real admission, real-time expiry and signed-in member sessions. The broker
 * and database are deliberately not reachable from this script.
 */
import { readFile } from "node:fs/promises";
import { randomUUID } from "node:crypto";
import { setTimeout as sleep } from "node:timers/promises";
import assert from "node:assert/strict";

const cycles = Number(process.argv[3] ?? 1);
if (
  process.argv[2] !== "--run" ||
  !Number.isInteger(cycles) ||
  cycles < 1 ||
  cycles > 24
) {
  throw new Error(
    "Usage on a disposable launch: node scripts/slot-alerts-soak.mjs --run [1..24]",
  );
}

const config = await readFile(
  new URL("../.local/runtime/compose.env", import.meta.url),
  "utf8",
);
const port = /^SLOTKEEPER_HTTP_PORT=(\d{4,5})\r?$/m.exec(config)?.[1];
const instance = /^SLOTKEEPER_APP_INSTANCE_ID=([\da-f-]{36})\r?$/im.exec(
  config,
)?.[1];
assert.ok(port && instance, "Missing local instance marker");
const origin = "http://127.0.0.1:" + port;

async function verifyTarget() {
  const marker = await fetch(origin + "/api/instance", {
    redirect: "error",
    signal: AbortSignal.timeout(5000),
  });
  const body = await marker.json();
  assert.ok(
    marker.ok &&
      body.project === "Slotkeeper" &&
      body.mode === "LOCAL" &&
      body.instanceId === instance,
    "Refusing an unrecognised target",
  );
}

async function member(username) {
  let cookie;
  let csrf;
  async function request(path, body, key) {
    const headers = {};
    if (cookie) headers.Cookie = cookie;
    if (key) headers["Idempotency-Key"] = key;
    if (body) {
      headers[csrf.headerName] = csrf.token;
      if (!(body instanceof URLSearchParams)) {
        headers["Content-Type"] = "application/json";
        body = JSON.stringify(body);
      }
    }
    const response = await fetch(origin + "/api" + path, {
      method: body ? "POST" : "GET",
      headers,
      body,
      redirect: "error",
      signal: AbortSignal.timeout(15000),
    });
    for (const value of response.headers.getSetCookie()) {
      if (value.startsWith("SLOTKEEPER_SESSION=")) cookie = value.split(";")[0];
    }
    if (!response.ok) throw new Error("Unexpected HTTP " + response.status);
    return response.status === 204 ? undefined : response.json();
  }
  csrf = await request("/csrf");
  await request(
    "/session",
    new URLSearchParams({ username, password: "Slotkeeper-Local-Only!" }),
  );
  csrf = await request("/csrf");
  return request;
}

async function observe(cycle) {
  await verifyTarget();
  const [book, ...subscribers] = await Promise.all(
    ["alex", "morgan", "jordan"].map(member),
  );
  const workspace = (await book("/workspaces")).items.find(
    (w) => w.name === "Harbor Works",
  );
  const base = "/workspaces/" + workspace.id;
  const room = (await book(base + "/rooms")).items.find(
    (r) => r.name === "Maple",
  );
  // Keep the sample under the normal daily confirmation limit as well as the issuer budget.
  const daysAhead = 2 + Math.floor(cycle / 9);
  const date = new Intl.DateTimeFormat("sv-SE", {
    timeZone: workspace.timeZone,
  }).format(new Date(Date.now() + daysAhead * 86400000));
  const query = new URLSearchParams({ date, roomId: room.id });
  const slots = (await book(base + "/availability?" + query)).slots;
  const slot = slots.findLast((s) => s.availability === "AVAILABLE");
  const selection = { roomId: room.id, startAt: slot.startAt };
  const path = base + "/slot-alerts";
  const hold = await book(base + "/holds", selection, randomUUID());
  assert.equal(hold.status, "HELD");
  const ids = await Promise.all(
    subscribers.map(async (client) => {
      const first = await client(path, selection);
      const second = await client(path, selection);
      assert.ok(
        first.id && first.id === second.id,
        "Duplicate subscription identity",
      );
      const items = (await client(path)).items.filter(
        (item) => item.id === first.id,
      );
      assert.ok(
        items.length === 1 && items[0].state === "WATCHING",
        "Missing watch",
      );
      return first.id;
    }),
  );
  assert.equal(new Set(ids).size, subscribers.length);
  const reservation = base + "/reservations/" + hold.id;
  const mode = ["cancel", "expiry", "confirm-cancel"][cycle % 3];
  console.log(
    JSON.stringify({
      cycle: cycle + 1,
      mode,
      stage: "watching",
      at: new Date(),
    }),
  );
  if (mode === "expiry") {
    const observation = await book(reservation);
    const remaining =
      Date.parse(hold.expiresAt) - Date.parse(observation.serverNow);
    assert.ok(remaining > 0 && remaining <= 120000);
    await sleep(remaining);
  } else {
    if (mode === "confirm-cancel") {
      const confirmed = await book(reservation + "/confirm", {}, randomUUID());
      assert.equal(confirmed.status, "CONFIRMED");
    }
    const cancelled = await book(reservation + "/cancel", {});
    assert.equal(cancelled.status, "CANCELLED");
  }
  const started = performance.now();
  const elapsed = await Promise.all(
    subscribers.map(async (client, i) => {
      while (performance.now() - started < 90000) {
        const items = (await client(path)).items.filter(
          (item) => item.id === ids[i],
        );
        assert.equal(items.length, 1);
        const item = items[0];
        if (item.state === "OPEN") {
          assert.ok(
            item.releasedAt &&
              item.startAt === slot.startAt &&
              item.roomId === room.id,
          );
          const observed = Math.round(performance.now() - started);
          await client(path + "/" + item.id + "/dismiss", {});
          assert.ok(
            !(await client(path)).items.some((entry) => entry.id === item.id),
          );
          return observed;
        }
        assert.ok(["WATCHING", "PENDING"].includes(item.state));
        await sleep(500);
      }
      throw new Error("Release was not observed within 90 seconds");
    }),
  );
  assert.equal(
    (await book(reservation)).status,
    mode === "expiry" ? "EXPIRED" : "CANCELLED",
  );
  await Promise.all(
    [book, ...subscribers].map((client) => client("/logout", {})),
  );
  console.log(
    JSON.stringify({
      cycle: cycle + 1,
      mode,
      result: "PASS",
      observedMs: elapsed,
      at: new Date(),
    }),
  );
}

// One approval every five minutes stays inside the unmodified rolling allowance.
const began = performance.now();
for (let cycle = 0; cycle < cycles; cycle++) {
  await sleep(Math.max(0, began + cycle * 300000 - performance.now()));
  try {
    await observe(cycle);
  } catch (failure) {
    console.error(
      JSON.stringify({
        cycle: cycle + 1,
        result: "ERROR",
        type: failure.name,
        at: new Date(),
      }),
    );
    process.exitCode = 1;
    break;
  }
}
