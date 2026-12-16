// Render the local, self-contained studies using the pinned browser toolchain.
const { chromium } = require("../web/node_modules/playwright");
const path = require("node:path");
const { pathToFileURL } = require("node:url");
(async () => {
  const browser = await chromium.launch({ headless: true });
  try {
    for (const name of process.argv.slice(2)) {
      if (!["ranking", "scaling"].includes(name)) throw Error("Unknown study");
      const file = path.resolve(__dirname, "../docs/distributed", name);
      const page = await browser.newPage();
      const errors = [];
      page.on("pageerror", (error) => errors.push(String(error)));
      await page.goto(pathToFileURL(file + ".html").href);
      await page.emulateMedia({ media: "print" });
      const problems = await page.evaluate(() =>
        [...document.querySelectorAll("section")].flatMap((s, i) => {
          const footer = s.querySelector("footer");
          return footer.getBoundingClientRect().bottom >
            s.getBoundingClientRect().bottom - 20 ||
            s.scrollWidth > s.clientWidth
            ? [i + 1]
            : [];
        }),
      );
      if (problems.length || errors.length)
        throw Error(JSON.stringify({ name, problems, errors }));
      // Keep local file navigation in HTML only. PDF annotations must never
      // resolve a repository-relative link into the author's filesystem path.
      await page.evaluate(() => {
        for (const link of document.querySelectorAll("a[href]")) {
          if (link.protocol === "file:") link.removeAttribute("href");
        }
      });
      await page.pdf({
        path: file + ".pdf",
        preferCSSPageSize: true,
        printBackground: true,
        tagged: true,
        outline: true,
      });
      await page.emulateMedia({ media: "screen" });
      const prior = await page.locator("#chart").innerText();
      await page.locator("#scenario").selectOption({ index: 0 });
      if ((await page.locator("#chart").innerText()) === prior)
        throw Error("Chart did not change");
      await page.setViewportSize({ width: 390, height: 844 });
      if (await page.evaluate(() => document.documentElement.scrollWidth > 390))
        throw Error("Mobile overflow");
      console.log(name, await page.locator("section").count(), "pages");
      await page.close();
    }
  } finally {
    await browser.close();
  }
})();
