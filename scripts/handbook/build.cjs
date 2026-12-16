// Build the repository edition using only Node and the locked web Playwright.
const fs = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
const root = path.resolve(__dirname, "../..");
const base = path.join(root, "docs/handbook");
const check = process.argv.includes("--check");
const read = (f) => fs.readFileSync(f, "utf8").replaceAll("\r\n", "\n");
const data = (f) => JSON.parse(read(path.join(root, f)));
const esc = (s) =>
  s.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;");
const files = fs
  .readdirSync(base)
  .filter((f) => /^\d\d-.*\.md$/.test(f))
  .sort();
const parts = [
  [1, "System map"],
  [5, "Booking correctness"],
  [10, "Authority and trust"],
  [13, "Browser and API"],
  [17, "Event delivery"],
  [21, "Decision support"],
  [25, "Experimental evidence"],
  [29, "Operations and change"],
];
const ranks = data("docs/distributed/ranking.json");
// Benign p95 is the third data cell of the original fenced arm summary.
const comparison = read(
  path.join(root, "docs/evidence/pqc-admission-fenced/comparison/analysis.md"),
);
function medianP95(arm) {
  const rows = comparison
    .split("\n")
    .filter((s) => s.startsWith("| " + arm + " |"));
  assert.equal(rows.length, 1, arm);
  const cell = rows[0].split("|")[3].trim();
  assert.ok(cell.endsWith("(3/3)"), arm);
  const value = Number.parseFloat(cell);
  assert.ok(Number.isFinite(value));
  return value;
}
const figures = require("./figures.cjs")({
  medianP95,
  rank: ranks,
  volume: data("docs/distributed/volume.json"),
  receipts: ["individual", "batched"].map((n) =>
    data("docs/booking-events/" + n + ".json"),
  ),
});
const used = new Set();
function put(name, value) {
  const file = path.join(base, name);
  if (check)
    assert.equal(
      read(file) === value,
      true,
      "Generated output differs: " + name,
    );
  else {
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, value);
  }
}
function inline(s) {
  return esc(s)
    .replace(/`([^`]+)`/g, "<code>$1</code>")
    .replace(/\[([^\]]+)\]\(([^)]+)\)/g, (_, label, url) => {
      const p = path.resolve(base, url);
      assert.ok(p.startsWith(root + path.sep) && fs.statSync(p).isFile(), url);
      return '<a href="' + url + '">' + label + "</a>";
    });
}
const pad = (n) => (typeof n === "number" ? String(n).padStart(2, "0") : n);
function render(block, n) {
  if (block.startsWith("## ")) return "<h2>" + esc(block.slice(3)) + "</h2>";
  if (block.startsWith("![")) {
    const [, caption, key] = block.match(/^!\[(.*)\]\(figures\/(\w+)\.svg\)$/);
    const svg = figures[key];
    assert.ok(svg, key);
    used.add(key);
    return (
      '<figure><img alt="' +
      esc(caption) +
      '" src="data:image/svg+xml;base64,' +
      Buffer.from(svg).toString("base64") +
      '"><figcaption><b>FIG. ' +
      pad(n) +
      (n === 27 ? (key === "latency" ? "a" : "b") : "") +
      "</b>" +
      esc(caption) +
      "</figcaption></figure>"
    );
  }
  if (block.startsWith("```"))
    return (
      "<pre>" +
      esc(block.slice(3, -3).trim().replaceAll("\n \n", "\n\n")) +
      "</pre>"
    );
  if (block.startsWith("|")) {
    const rows = block.split("\n").map((l) =>
      l
        .split("|")
        .slice(1, -1)
        .map((s) => s.trim()),
    );
    const width = rows[0].length;
    assert.ok(
      [2, 3, 4].includes(width) && rows.every((r) => r.length === width),
      "table in " + n,
    );
    return (
      '<div class="tabular"><table class="' +
      (width === 3 ? "three" : "two") +
      '">' +
      rows
        .filter((_, i) => i !== 1)
        .map((cells, i) => {
          const tag = i ? "td" : "th";
          return (
            "<tr>" +
            cells
              .map((c) => "<" + tag + ">" + inline(c) + "</" + tag + ">")
              .join("") +
            "</tr>"
          );
        })
        .join("") +
      "</table></div>"
    );
  }
  if (block.startsWith("> "))
    return (
      "<blockquote>" +
      inline(block.slice(2)).replace(/^(.+?) · /, "<b>$1</b> · ") +
      "</blockquote>"
    );
  if (block.startsWith("1. "))
    return (
      "<ol>" +
      block
        .split("\n")
        .map((l) => "<li>" + inline(l.slice(3)) + "</li>")
        .join("") +
      "</ol>"
    );
  return "<p>" + inline(block) + "</p>";
}
const pages = files.map((f, i) => {
  const n = i + 1;
  assert.ok(f.startsWith(pad(n) + "-"));
  const [main, sources] = read(path.join(base, f)).trim().split("\n---\n");
  // Preserve intentional empty lines in HTTP examples.
  const [title, ...blocks] = main
    .trim()
    .replace(/```[^]*?```/g, (s) => s.replaceAll("\n\n", "\n \n"))
    .split("\n\n");
  const group = parts.findLastIndex(([start]) => start <= n);
  return {
    n,
    group,
    f,
    title: title.slice(2),
    content: blocks.map((b) => render(b, n)).join("\n"),
    refs: inline(sources.trim()),
  };
});
assert.equal(pages.length, 32);
const appendices = ["A-system.md", "B-glossary.md"].map((f) => {
  const [main, sources] = read(path.join(base, f)).trim().split("\n---\n");
  const [title, ...blocks] = main.trim().split("\n\n");
  const id = f[0];
  return `<article id="app${id}" class="sheet chapter compact"><header><a href="#contents">Slotkeeper &nbsp; / &nbsp; Handbook</a><span>Appendix ${id}</span></header>
 <div class="eyebrow">Reference</div><h1>${esc(title.slice(2))}</h1>${blocks.map((b) => render(b, id)).join("\n")}
 <div class="sources"><b>Repository references</b>${inline(sources.trim())}</div>
 <footer><a href="#contents">Contents</a><span>Appendix ${id}</span><a href="${id === "A" ? "#appB" : "#start"}">${id === "A" ? "Glossary" : "Cover"} →</a></footer></article>`;
});
assert.equal(used.size, Object.keys(figures).length);
for (const [k, v] of Object.entries(figures)) put("figures/" + k + ".svg", v);
function floor() {
  let tiles = "",
    raised = "";
  for (let i = 0; i < 8; i++)
    for (let j = 0; j < 6; j++) {
      const x = 369 + (i - j) * 50,
        y = 57 + (i + j) * 27;
      const a = i === 4 && j === 3,
        b = (i === 2 && j === 2) || (i === 6 && j === 1);
      const z = a ? 65 : b ? 24 : 0;
      const face = `<path d="M${x} ${y - z}l46 24 -46 24 -46 -24Z" fill="${a ? "#ffae84" : b ? "#81d6c1" : "#1c4351"}" stroke="${a ? "#ffdbb0" : "#70acac"}" stroke-width="1.3"/>`;
      if (z)
        raised +=
          `<path d="M${x - 46} ${y + 24 - z}l46 24 46 -24v${z}l-46 24 -46 -24Z" fill="${a ? "#bf5439" : "#307d78"}"/><path d="M${x - 46} ${y + 24 - z}l46 24v${z}l-46 -24Z" fill="${a ? "#eb8054" : "#52a99d"}"/>` +
          face;
      else tiles += face;
    }
  return `<svg viewBox="0 0 840 455" role="img" aria-label="One highlighted reservation on a room and time grid">
 <g stroke="#63828b" fill="none" stroke-dasharray="4 6"><path d="M367 22L790 251M105 206L498 419M70 215L387 44"/></g>
 ${tiles}${raised}
 <path d="M419 205V62L551 62" fill="none" stroke="#ffd0b5" stroke-width="2"/><circle cx="419" cy="205" r="5" fill="#102f3c"/>
 <g font-family="Consolas,monospace" font-size="16" letter-spacing="2"><text x="566" y="67" fill="#ffd0b5">MAPLE / 09:00</text><text x="109" y="308" fill="#90dbcf">ROOM</text><text x="690" y="339" fill="#90dbcf">TIME</text></g></svg>`;
}
const cover = `<article id="start" class="sheet cover"><header>Systems engineering<span>Reference edition &nbsp; / &nbsp; 01</span></header>
<h1>Slotkeeper</h1><p>Engineering handbook</p>${floor()}
<section><p>How a shared calendar keeps one promise across concurrent requests, partial failures and late events.</p><div class="tag">Gergő Balázsfalvi<br>December 2026</div></section>
<footer>Design &nbsp; / &nbsp; implementation &nbsp; / &nbsp; evidence<span>Local edition</span></footer></article>`;
const toc = `<article id="contents" class="sheet contents"><header>Slotkeeper<span>Reading guide</span></header>
<div class="eyebrow">32 chapters &nbsp; / &nbsp; 8 parts</div><h1>Contents</h1><p>Start with the lost response in chapter 01. For a live demonstration, go to 04. For the limits of the measurements, go to 25.</p>
<div class="pair">${[0, 4]
  .map(
    (begin) =>
      "<section>" +
      parts
        .slice(begin, begin + 4)
        .map(
          ([, name], j) =>
            "<h2>" +
            name +
            "</h2>" +
            pages
              .filter((p) => p.group === begin + j)
              .map(
                (p) =>
                  '<a href="#ch' +
                  p.n +
                  '"><i>' +
                  pad(p.n) +
                  "</i>" +
                  esc(p.title) +
                  "</a>",
              )
              .join(""),
        )
        .join("") +
      "</section>",
  )
  .join("")}</div>
<section class="pair appendix-links"><a href="#appA"><i>A</i>System map</a><a href="#appB"><i>B</i>Glossary</a></section><footer>Chapter numbers are stable navigation keys<span>Revision e95f56f</span></footer></article>`;
const compact = new Set([1, 3, 4, 5, 6, 7, 9, 12, 14, 21, 25, 29, 31, 32]);
const chapter = (
  p,
) => `<article class="sheet chapter${compact.has(p.n) ? " compact" : ""}" id="ch${p.n}"><header><a href="#contents">Slotkeeper &nbsp; / &nbsp; Handbook</a><span>${parts[p.group][1]}</span></header>
<div class="eyebrow">Chapter ${pad(p.n)}</div><h1>${esc(p.title)}</h1>${p.content}
<div class="sources"><b>Repository references</b>${p.refs}</div>
<footer><a href="#contents">Contents</a><span>${pad(p.n)} &nbsp; / &nbsp; 32</span><a href="${p.n === 32 ? "#appA" : "#ch" + (p.n + 1)}">${p.n === 32 ? "Appendices" : "Next chapter"} →</a></footer></article>`;
const search = `const search=document.querySelector('input'), results=document.querySelector('#results');
const entries=[...document.querySelectorAll('.chapter')].map((el,i)=>({href:'#'+el.id,title:(i<32?String(i+1).padStart(2,'0'):el.id.slice(-1))+'  '+el.querySelector('h1').textContent,body:el.innerText.replace(/\\s+/g,' ')}));
function clearSearch(){results.replaceChildren();search.value='';search.blur()}
function find(){
 results.replaceChildren();
 const q=search.value.trim().toLowerCase();
 if(!q)return;
 for(const entry of entries){
  const pos=entry.body.toLowerCase().indexOf(q);
  if(pos===-1)continue;
  const item=document.createElement('a'), extract=document.createElement('small');
  item.href=entry.href;item.textContent=entry.title;
  extract.textContent='… '+entry.body.slice(Math.max(0,pos-40),pos+100)+' …';
  item.append(extract);results.append(item);
 }
 if(!results.children.length){const empty=document.createElement('span');empty.textContent='No chapters found';results.append(empty)}
}
search.addEventListener('input',find);
results.addEventListener('click',clearSearch);
document.addEventListener('keydown',e=>{
 if(e.key==='Escape')clearSearch();
 if(e.key==='/'&&document.activeElement!==search){e.preventDefault();search.focus()}
 if(e.key==='Enter'&&document.activeElement===search)results.querySelector('a')?.click()
});
document.addEventListener('click',e=>{if(!e.target.closest('nav,#results'))clearSearch()});
document.querySelector('#print').onclick=()=>window.print();
document.querySelector('#openAtlas').onclick=()=>document.querySelector('dialog').showModal();`;
// Derive the repository inventory from this checkout. Only production MVC classes contribute routes.
function walk(dir) {
  return fs
    .readdirSync(path.join(root, dir), { withFileTypes: true })
    .flatMap((e) => {
      const name = dir + "/" + e.name;
      return e.isDirectory() ? walk(name) : [name];
    })
    .sort();
}
const link = (f, label = f.split("/").pop()) =>
  "[" + label + "](../../" + f + ")";
function atlas() {
  const modules = [
    ...read(path.join(root, "settings.gradle.kts")).matchAll(
      /^include\((.+)\)/gm,
    ),
  ].flatMap((m) => m[1].split(",").map((s) => s.trim().replaceAll('"', "")));
  const sources = modules.flatMap((m) => walk(m + "/src"));
  let out =
    "# Implementation atlas\n\nGenerated from the local checkout. Follow a link to inspect the exact contract. [Handbook](README.md)\n\n## Build graph\n\n| Module | Declared project edges including test scopes |\n| --- | --- |\n";
  for (const mod of modules) {
    const f = mod + "/build.gradle.kts";
    const edges = [
      ...read(path.join(root, f)).matchAll(/(\w+)\(project\(":(.+?)"\)\)/g),
    ].map((m) => m[1] + " → " + m[2]);
    out += "| " + link(f, mod) + " | " + (edges.join(", ") || "None") + " |\n";
  }
  out +=
    "\n## API surface\n\nController routes plus the two Spring Security actions. The issuer is private. See the [API guide](../API.md) for request bodies and status codes.\n\n| Service | Method | Route | Handler |\n| --- | --- | --- | --- |\n";
  const routes = new Set();
  function route(service, verb, url, f) {
    const key = service + " " + verb + " " + url;
    assert.ok(!routes.has(key), "Duplicate mapping " + key);
    routes.add(key);
    out +=
      "| " + service + " | " + verb + " | `" + url + "` | " + link(f) + " |\n";
  }
  for (const f of sources.filter(
    (f) => f.includes("/src/main/") && f.endsWith("Controller.java"),
  )) {
    const code = read(path.join(root, f));
    const prefix = code.match(/@RequestMapping\("([^"]+)"\)/)?.[1] || "";
    for (const m of code.matchAll(
      /@(Get|Post|Patch|Put|Delete)Mapping(?:\(([^)]*)\))?/g,
    )) {
      const suffix = m[2]?.match(/"(\/[^"]*)"/)?.[1] || "";
      if (suffix) assert.ok(suffix.startsWith("/"), m[0]);
      route(f.split("/")[0], m[1].toUpperCase(), prefix + suffix, f);
    }
  }
  const security = sources.find((f) =>
    f.endsWith("/SecurityConfiguration.java"),
  );
  for (const endpoint of ["/api/session", "/api/logout"]) {
    assert.ok(read(path.join(root, security)).includes(endpoint));
    route("application", "POST", endpoint, security);
  }
  out +=
    "\n## Database evolution\n\nObjects listed here are table introductions. For triggers, policies, grants, new columns and maintenance functions inspect the full migration.\n\n| Migration | Introduced tables |\n| --- | --- |\n";
  for (const f of sources.filter(
    (f) => f.includes("/db/migration/") && f.endsWith(".sql"),
  )) {
    const tables = [
      ...read(path.join(root, f)).matchAll(/CREATE TABLE (\w+)/gi),
    ].map((m) => "`" + m[1] + "`");
    out +=
      "| " + link(f) + " | " + (tables.join(", ") || "See migration") + " |\n";
  }
  out +=
    "\n## Test entry points\n\nClasses and browser journeys grouped by source tree. See the delivery log for execution status.\n";
  for (const mod of modules) {
    const tests = sources.filter(
      (f) =>
        f.startsWith(mod + "/") &&
        !f.includes("/main/") &&
        f.endsWith("Test.java"),
    );
    if (tests.length)
      out +=
        "\n### " + mod + "\n\n" + tests.map((f) => link(f)).join(" · ") + "\n";
  }
  out +=
    "\n### Web and Python\n\n" +
    [
      ...walk("web/e2e"),
      ...walk("web/src").filter((f) => f.includes(".test.")),
      ...walk("scripts/tests").filter((f) => /\.(py|mjs|ps1)$/.test(f)),
      ...walk("intelligence").filter((f) => /\/test_.*\.py$/.test(f)),
    ]
      .map((f) => link(f))
      .join(" · ") +
    "\n";
  console.log(routes.size + " HTTP operations");
  return out;
}
const index = atlas();
put("atlas.md", index);
const inventory = index
  .trim()
  .split("\n\n")
  .slice(1)
  .map((block) => {
    if (block.startsWith("### ")) return "<h3>" + esc(block.slice(4)) + "</h3>";
    return render(block, 0);
  })
  .join("\n");
put(
  "README.md",
  `# Slotkeeper engineering handbook

[Offline reader](index.html) · [Print edition](slotkeeper-handbook.pdf) · [Code, routes, migrations and test atlas](atlas.md) · [Rebuild and review](../../scripts/handbook/README.md)

The local system at revision **e95f56f**, December 2026. Open the downloaded HTML in a browser to search with **/**. Source links work in the checkout. The PDF has a linked contents page. Each chapter below is also readable directly in Git.

${parts
  .map(
    ([, name], i) =>
      "## " +
      name +
      "\n\n" +
      pages
        .filter((p) => p.group === i)
        .map((p) => "- [" + pad(p.n) + " · " + p.title + "](" + p.f + ")")
        .join("\n"),
  )
  .join("\n\n")}

## Appendices

[A \u00b7 System map](A-system.md) \u00b7 [B \u00b7 Glossary](B-glossary.md)

## Companion material

[Contract examples](../API.md) · [Decisions](../decisions/README.md) · [Threat model](../THREAT_MODEL.md) · [Signed admission](../ADMISSION.md) · [Alert observations](../evidence/slot-alerts/README.md) · [Event receipts](../booking-events/README.md) · [Distributed experiments](../distributed/README.md) · [Observed checks](../DELIVERY.md)
`,
);
const html = `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>Slotkeeper · Engineering handbook</title><style>${read(path.join(__dirname, "reader.css"))}</style></head>
<body><nav aria-label="Handbook"><a href="#start">Slotkeeper</a><a href="#contents">Contents</a><input type="search" aria-label="Search chapters" placeholder="Search chapters   /" autocomplete="off"><button id="openAtlas" type="button">Atlas</button><button id="print" type="button">Print</button></nav>
<div id="results" aria-live="polite"></div><main>${cover}${toc}${pages.map(chapter).join("\n")}${appendices.join("")}</main>
<dialog aria-label="Implementation atlas"><form method="dialog"><strong>Implementation atlas</strong><button>Close</button></form>${inventory}</dialog>
<script>${search}</script></body></html>\n`;
put("index.html", html);
async function proof() {
  const { chromium } = require("../../web/node_modules/playwright");
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage();
    await page.goto(
      require("node:url").pathToFileURL(path.join(base, "index.html")).href,
    );
    await page.getByRole("searchbox").fill("redemption");
    assert.ok((await page.locator("#results a").count()) > 1);
    await page.getByRole("searchbox").press("Enter");
    assert.match(page.url(), /#ch\d+$/);
    for (const width of [390, 1440]) {
      await page.setViewportSize({ width, height: 900 });
      assert.ok(
        await page.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
        "Reader overflow " + width,
      );
    }
    await page.getByRole("button", { name: "Atlas", exact: true }).click();
    assert.ok(await page.getByRole("dialog").isVisible());
    assert.equal(await page.locator("dialog table").count(), 3);
    await page.keyboard.press("Escape");
    assert.equal(
      await page.locator(".contents section a").count(),
      pages.length + appendices.length,
    );
    assert.ok(
      await page.evaluate(() =>
        [...document.links]
          .filter((a) => a.hash)
          .every((a) => document.getElementById(a.hash.slice(1))),
      ),
    );
    await page.emulateMedia({ media: "print" });
    const metrics = await page.evaluate(async () => {
      await document.fonts.ready;
      await Promise.all([...document.images].map((img) => img.decode()));
      for (const a of document.querySelectorAll(".sources a"))
        a.removeAttribute("href");
      return [...document.querySelectorAll(".sheet")].map((sheet) => {
        const slack = () =>
          sheet.clientHeight -
          sheet.querySelector("footer").offsetHeight -
          sheet.querySelector("footer").offsetTop +
          sheet.offsetTop -
          38;
        const normal = slack();

        return {
          id: sheet.id,
          normal,
          remaining: slack(),
          x: sheet.scrollWidth - sheet.clientWidth,
        };
      });
    });
    const errors = metrics.filter((m) => m.remaining < -1 || m.x > 1);
    console.log(
      "Print fit: " +
        (metrics.length - errors.length) +
        " of " +
        metrics.length,
    );
    if (errors.length) {
      console.table(errors);
      throw Error("Page overflow");
    }
    const pdf = path.join(base, "slotkeeper-handbook.pdf");
    if (!check)
      await page.pdf({
        path: pdf,
        preferCSSPageSize: true,
        printBackground: true,
        outline: true,
        tagged: true,
      });
    assert.ok(fs.statSync(pdf).size > 50000);
    const bytes = fs.readFileSync(pdf);
    assert.equal(
      (bytes.toString("latin1").match(/\/Type\s*\/Page\b/g) || []).length,
      metrics.length,
    );
    const digest = require("node:crypto").createHash("sha256");
    for (const entry of [html, bytes]) digest.update(entry);
    put("edition.sha256", digest.digest("hex") + "\n");
    console.log(
      pages.length +
        " chapters, " +
        used.size +
        " diagrams, " +
        metrics.length +
        " print pages",
    );
  } finally {
    await browser.close();
  }
}
proof().catch((e) => {
  console.error(e.message);
  process.exitCode = 1;
});
