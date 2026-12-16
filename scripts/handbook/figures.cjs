// SVG coordinates use the same 900-unit grid in the reader, Markdown and print.
const ink = "#102f3c",
  sea = "#006e67",
  warm = "#ae432c",
  muted = "#425f6a",
  white = "#ffffff";
const tones = {
  plain: ["#ffffff", ink, "#a1b7bb"],
  teal: ["#ddf2eb", sea, "#93c4b8"],
  rust: ["#fce9df", warm, "#dfa791"],
  dark: [ink, white, ink],
};
const esc = (s) =>
  String(s)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;");
const line = (x, y, u, v, col = "#9aafb3", dash = "") =>
  `<path d="M${x} ${y} L${u} ${v}" stroke="${col}" stroke-width="1.5" stroke-dasharray="${dash}" fill="none"/>`;
const text = (x, y, s, size = 18, c = ink, w = 400, a = "middle") =>
  `<text x="${x}" y="${y}" text-anchor="${a}" fill="${c}" font-size="${size}" font-weight="${w}">${esc(s)}</text>`;
const rect = (x, y, w, h, fill, c = "none", r = 6) =>
  `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${fill}" stroke="${c}" stroke-width="1.5"/>`;
function box(x, y, w, s) {
  const [title, detail, tone = "plain"] = s.split("|"),
    [bg, fg, stroke] = tones[tone];
  return (
    rect(x, y, w, 70, bg, stroke) +
    text(x + w / 2, y + 29, title, 20, fg, 700) +
    text(x + w / 2, y + 53, detail, 17, tone === "dark" ? "#d8ecec" : fg)
  );
}
const arrow = (d, c = sea) =>
  `<path d="${d}" stroke="${c}" stroke-width="2.4" fill="none" marker-end="url(#${c === sea ? "tip" : "end"})"/>`;
function fig(title, h, body) {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="900" height="${h}" viewBox="0 0 900 ${h}" role="img" aria-label="${esc(title)}">
<title>${esc(title)}</title>
<defs>${[sea, warm].map((c, i) => `<marker id="${i ? "end" : "tip"}" markerWidth="8" markerHeight="8" refX="6" refY="3" orient="auto"><path d="M0 0 L6 3 L0 6Z" fill="${c}"/></marker>`).join("")}</defs>
<rect width="100%" height="100%" fill="#fffefa"/><g font-family="Arial, Helvetica, sans-serif">${body}</g></svg>\n`;
}
function row(y, items) {
  const step = 880 / items.length,
    w = step - 44;
  return items
    .map(
      (item, i) =>
        box(32 + i * step, y, w, item) +
        (i ? arrow(`M${i * step - 9} ${y + 35}h37`) : ""),
    )
    .join("");
}
function lanes(title, rows) {
  return fig(
    title,
    rows.length * 123 + 10,
    rows
      .map(
        ([label, ...items], i) =>
          text(32, 23 + i * 123, label, 16, muted, 700, "start") +
          row(36 + i * 123, items),
      )
      .join(""),
  );
}
function sequence(title, actors, steps) {
  const x = (i) => 108 + (i * 684) / (actors.length - 1),
    h = 58 + steps.length * 42;
  let body = actors
    .map(
      (name, i) =>
        rect(x(i) - 95, 5, 190, 38, i === 0 ? ink : "#dfefeb") +
        text(x(i), 30, name, 18, i === 0 ? white : ink, 700) +
        line(x(i), 44, x(i), h - 3, "#9bb2bb", "5 5"),
    )
    .join("");
  steps.forEach(([a, b, label], i) => {
    const y = 79 + i * 42,
      color = a > b ? warm : sea;
    body +=
      arrow(`M${x(a)} ${y}H${x(b)}`, color) +
      text((x(a) + x(b)) / 2, y - 8, label, 17, color, 600);
  });
  return fig(title, h, body);
}
function fork(title, source, paths) {
  const h = paths.length * 98 + 6,
    cy = h / 2;
  let body = box(18, cy - 35, 232, source);
  paths.forEach(([mid, dest], i) => {
    let y = 52 + i * 98;
    body +=
      arrow(`M250 ${cy}H286V${y}H322`) +
      box(326, y - 35, 244, mid) +
      arrow(`M570 ${y}H615`) +
      box(620, y - 35, 262, dest);
  });
  return fig(title, h, body);
}
function bars(title, entries, ceiling, unit) {
  const h = 62 + entries.length * 48,
    x = 246,
    w = 503;
  let body = "";
  for (let i = 0; i < 5; i++) {
    const a = x + (i * w) / 4;
    body +=
      line(a, 12, a, h - 40, "#d7e1e1") +
      text(a, h - 12, (ceiling * i) / 4, 16, muted);
  }
  entries.forEach(([label, value, c = sea], i) => {
    const y = 18 + i * 48;
    body +=
      text(225, y + 20, label, 18, ink, 600, "end") +
      rect(x, y, (w * value) / ceiling, 28, c, "none", 2) +
      text(765, y + 20, value + " " + unit, 18, c, 700, "start");
  });
  return fig(title, h, body);
}
function clock() {
  let body =
    text(30, 34, "DECISION TIME", 17, muted, 700, "start") +
    line(45, 126, 855, 126);
  for (const [x, time, label, c] of [
    [85, "09:58:30", "Hold created", sea],
    [510, "09:59:59", "Confirm allowed", sea],
    [775, "10:00:00", "Slot starts", warm],
  ]) {
    body +=
      line(x, 77, x, 165, c) +
      text(x, 65, time, 20, c, 700) +
      text(x, 193, label, 18, c, 600);
  }
  return fig(
    "A hold can expire earlier than its nominal lifetime",
    226,
    body +
      rect(85, 104, 690, 44, sea, "none", 0) +
      rect(775, 104, 90, 44, warm, "none", 0) +
      text(298, 133, "90 s available", 19, white, 700) +
      text(820, 133, "Closed", 17, white, 700),
  );
}
function system() {
  return fig(
    "Slotkeeper distributed profile, selected paths",
    706,
    rect(2, 2, 896, 702, "#f8faf8", "#d0dfdc", 12) +
      text(25, 34, "01    LIVE RESERVATION", 17, muted, 700, "start") +
      box(25, 57, 214, "React|browser session") +
      arrow("M239 92H336") +
      text(289, 80, "gateway", 16, sea, 600) +
      box(340, 57, 220, "Receivers A / B|booking authority|dark") +
      arrow("M560 92H657") +
      text(609, 80, "mTLS", 16, sea, 600) +
      box(661, 57, 214, "Issuer|signing key|teal") +
      arrow("M450 127V194") +
      text(435, 164, "book and redeem", 17, sea, 600, "end") +
      arrow("M768 127V194") +
      text(750, 164, "charge", 17, sea, 600, "end") +
      rect(25, 198, 850, 85, ink) +
      text(450, 232, "PostgreSQL", 23, white, 700) +
      text(
        450,
        260,
        "Sessions    /    slots    /    receipts    /    grants    /    events    /    outboxes",
        18,
        "#c7eae4",
      ) +
      text(25, 325, "02    BOOKING EVENTS", 17, muted, 700, "start") +
      arrow("M450 283V367") +
      text(431, 333, "lease", 17, sea, 600, "end") +
      box(25, 371, 214, "Schema Registry|contract identity") +
      box(340, 371, 220, "Publisher|JSON snapshot|teal") +
      arrow("M340 406H243") +
      text(290, 394, "register", 16, sea, 600) +
      arrow("M560 406H657") +
      text(609, 394, "publish", 16, sea, 600) +
      box(661, 371, 214, "Kafka|booking-events.v2|dark") +
      box(25, 496, 214, "Read-only UI|Kafka + schemas") +
      arrow("M132 441V492") +
      arrow("M700 441V466H215V492") +
      arrow("M768 441V492") +
      rect(340, 496, 535, 70, "#ddf2eb", "#93c4b8") +
      text(607, 525, "Worker pair", 20, sea, 700) +
      text(607, 550, "One receipt per group in PostgreSQL", 17, sea) +
      text(25, 618, "03    DERIVED VIEWS", 17, muted, 700, "start") +
      arrow("M450 566V606") +
      arrow("M768 566V606") +
      box(340, 610, 220, "Search group|Elasticsearch") +
      box(661, 610, 214, "Risk group|Java + Python"),
  );
}
function states() {
  return fig(
    "Permitted reservation transitions",
    296,
    box(20, 103, 206, "HELD|one assignment|dark") +
      box(355, 15, 209, "CONFIRMED|quota charged|teal") +
      box(662, 103, 220, "CANCELLED|released|rust") +
      box(355, 209, 209, "EXPIRED|released|rust") +
      arrow("M123 103V50H351") +
      text(235, 37, "confirm in time", 18, sea, 600) +
      arrow("M226 138H658", warm) +
      text(442, 126, "release a live hold", 18, warm, 600) +
      arrow("M564 50H771V99", warm) +
      text(664, 37, "cancel", 18, warm, 600) +
      arrow("M123 173V244H351", warm) +
      text(234, 232, "deadline reached", 18, warm, 600),
  );
}
function schema() {
  return fig(
    "Key relationships in the write model",
    340,
    row(18, [
      "Workspace|scope identifier",
      "Room|workspace + room",
      "Slot|room + start|teal",
    ]) +
      arrow("M744 88V134") +
      box(621, 138, 248, "Reservation|slot + owner|dark") +
      arrow("M622 173H574") +
      box(326, 138, 244, "Booking event|reservation + kind") +
      arrow("M326 173H277") +
      box(31, 138, 242, "Analytics row|same event ID|teal") +
      box(30, 256, 245, "Retry receipt|key + request hash") +
      box(326, 256, 244, "Redemption|issuer + nonce") +
      arrow("M275 291H300V230H688V212") +
      arrow("M570 291H800V212") +
      text(602, 112, "0..1 assigned", 17, sea, 600),
  );
}
function fuzzy() {
  let b = "";
  for (let i = 0; i <= 7; i++) {
    const x = 112 + 101 * i;
    b += line(x, 28, x, 202, "#dae5e5") + text(x, 227, i, 17, muted);
  }
  for (const [v, y] of [
    ["1.0", 28],
    ["0.5", 115],
    ["0", 202],
  ])
    b += line(112, y, 819, y) + text(90, y + 6, v, 17, muted, 400, "end");
  return fig(
    "Frequent holds membership and the five-hold rule",
    265,
    b +
      '<path d="M112 202H314L819 28" stroke="#006e67" stroke-width="5" fill="none"/><path d="M112 202H617V28H819" stroke="#ae432c" stroke-width="3" stroke-dasharray="9 6" fill="none"/>' +
      text(136, 56, "Crisp threshold at 5", 18, warm, 700, "start") +
      text(136, 86, "Linear ramp from 2 to 7", 18, sea, 700, "start") +
      text(470, 258, "Holds created in the trailing hour", 17, ink, 600),
  );
}
module.exports = ({ medianP95, rank, volume, receipts }) => ({
  system: system(),
  authority: fork(
    "Three decisions about one booking",
    "A hold request|one typed intent|dark",
    [
      [
        "Admission issuer|may this actor try?",
        "Signed permit|limited authority|teal",
      ],
      [
        "Booking receiver|is this time free?",
        "PostgreSQL commit|owns the slot|teal",
      ],
      [
        "Analytics worker|worth reviewing?",
        "Administrator|human judgment|rust",
      ],
    ],
  ),
  topology: lanes("Read each row as a separate communication path", [
    [
      "01   PUBLIC ENTRY ON LOOPBACK",
      "Browser|React + session",
      "Gateway|127.0.0.1:4208",
      "Receiver A or B|Spring Boot|dark",
      "PostgreSQL|shared state|teal",
    ],
    [
      "02   PRIVATE ADMISSION",
      "Receiver|current identity",
      "Issuer|pinned mTLS|dark",
      "Grant ledger|PostgreSQL|teal",
    ],
    [
      "03   DISTRIBUTED PROJECTION",
      "Outbox|PostgreSQL|teal",
      "Publisher|schema lookup",
      "Kafka|three partitions|dark",
      "Two workers|search + risk",
    ],
  ]),
  modules: lanes("Selected compile-time dependencies", [
    [
      "01   COMMANDS",
      "application|booking HTTP",
      "admission-protocol|permit codec|teal",
      "core|policy and ports|dark",
    ],
    [
      "02   ISSUANCE",
      "issuer|private HTTPS",
      "admission-protocol|pinned TLS|teal",
      "core|typed intent|dark",
    ],
    [
      "03   OBSERVATIONS",
      "application|worker entry point",
      "analytics|feature extraction|teal",
    ],
  ]),
  states: states(),
  data: schema(),
  time: clock(),
  fuzzy: fuzzy(),
  race: sequence(
    "Two authorised contenders for the same slot",
    ["Receiver A", "PostgreSQL", "Receiver B"],
    [
      [0, 1, "1   Lock slot S"],
      [2, 1, "2   Request S and wait"],
      [0, 1, "3   Assign R1 and commit"],
      [1, 2, "4   Lock S with R1 present"],
      [2, 1, "5   Recheck time and state"],
      [1, 2, "6   Live conflict, roll back"],
    ],
  ),
  retry: sequence(
    "A lost response and a second receiver",
    ["Browser", "Receiver B", "Receipt store"],
    [
      [0, 1, "1   Same key and body"],
      [1, 2, "2   Check scope and hash"],
      [2, 1, "3   Reservation ID"],
      [1, 2, "4   Read current owned state"],
      [2, 1, "5   Current view"],
      [1, 0, "6   HTTP 200, replayed"],
    ],
  ),
  permit: sequence(
    "Separate grant and redemption commits",
    ["Receiver", "Issuer", "PostgreSQL"],
    [
      [0, 2, "1   Check for an authorised receipt"],
      [0, 1, "2   Bind intent over mTLS"],
      [1, 2, "3   Charge and store nonce"],
      [2, 1, "4   Grant committed"],
      [1, 0, "5   Signed permit"],
      [0, 2, "6   Lock, recheck, assign and redeem"],
      [2, 0, "7   Booking committed"],
    ],
  ),
  alert: sequence(
    "A release while the broker is unavailable",
    ["Receiver", "PostgreSQL", "Alert relay"],
    [
      [0, 1, "1   Watch assignment R1"],
      [0, 1, "2   Cancel R1 and queue"],
      [1, 0, "3   Commit cancellation"],
      [2, 1, "4   Claim due release"],
      [1, 2, "5   IDs for Kafka"],
      [2, 1, "6   On receipt, apply and retire"],
      [0, 1, "7   Read current assignment"],
    ],
  ),
  groups: fork(
    "Separate delivery receipts",
    "Booking JSON|one main topic|dark",
    [
      ["search.v2|independent offset", "received|search writer|teal"],
      ["risk.v2|independent offset", "risk_received|risk assessment|teal"],
    ],
  ),
  failures: lanes("Two failure policies", [
    [
      "01   HANDOFF FAILS ON ALL FOUR ATTEMPTS",
      "First attempt|time zero",
      "Retry 1|after 1 s",
      "Retry 2|after 2 s",
      "Retry 3|after 4 s|rust",
    ],
    [
      "02   MALFORMED INPUT",
      "Invalid record|reject at boundary",
      "Group DLT|sanitised reason|rust",
      "Operator|inspect source",
    ],
  ]),
  search: lanes("Search publication and rebuild", [
    [
      "01   NORMAL DELIVERY",
      "Receipt|PostgreSQL",
      "Bulk write|alias required",
      "Inspect items|per result",
      "Indexed|acknowledged|teal",
    ],
    [
      "02   REBUILD UNDER THE WRITER LOCK",
      "Retained rows|time bounded",
      "New index|strict mapping",
      "Check + refresh|count gate",
      "Alias switch|atomic|teal",
    ],
  ]),
  review: lanes("One mutable observation and three review states", [
    [
      "01   HOURLY ASSESSMENT",
      "Observed|late data allowed",
      "Rules above 90|strict inequality",
      "Open|frozen evidence|teal",
    ],
    [
      "02   VERSIONED COMMANDS",
      "Open|version 0",
      "In review|version 1",
      "Closed|version 2|dark",
    ],
  ]),
  latency: bars(
    "Median of three per-batch p95 handoff times",
    receipts.flatMap((r, i) =>
      ["v1", "v2"].map((v) => [
        (i ? "Batched" : "Initial") + " / " + v,
        r.comparison
          .filter((b) => b.transport === v)
          .map((b) => b.handoff_p95_ms)
          .sort((a, b) => a - b)[1],
        v === "v1" ? ink : sea,
      ]),
    ),
    2000,
    "ms",
  ),
  scale: bars(
    "Earlier distributed profile, burst drain throughput",
    volume.bursts.map((b) => [
      b.size.toLocaleString("en-US") + " rows",
      b.events_per_second,
      sea,
    ]),
    1200,
    "rows/s",
  ),
  recall: bars(
    "Daily recall for a budget of twenty, ten positives per day",
    Object.entries({
      rules: "Crisp rules",
      fuzzy: "Fuzzy system",
      forest: "Isolation Forest",
      hybrid: "Hybrid",
    }).map(([k, label]) => [
      label,
      (
        100 *
        rank.summary.find((s) => s.k === 20 && s.positives === 10).models[k]
          .recall
      ).toFixed(2),
      k === "hybrid" ? sea : ink,
    ]),
    80,
    "%",
  ),
  comparison: bars(
    "Fenced trial, median benign p95 over three seeds",
    [
      ["V1 baseline", medianP95("V1_BASELINE"), ink],
      ["Ed25519 + budget", medianP95("ED25519_BUDGET_ON"), sea],
      ["ML-DSA-65 + budget", medianP95("ML_DSA_65_BUDGET_ON"), warm],
    ],
    240,
    "ms",
  ),
});
