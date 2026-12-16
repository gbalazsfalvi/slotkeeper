// Run only after the driver checks the local project owner and Grafana UID.
const { chromium } = require("../web/node_modules/playwright");
const path = require("node:path");
(async () => {
  const port = Number(process.argv[2]);
  if (![3017, 3037].includes(port)) throw Error("Unexpected operator port");
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage({
      viewport: { width: 1540, height: 1480 },
    });
    await page.route("**/*", (route) => {
      const url = new URL(route.request().url());
      return url.hostname === "127.0.0.1" ? route.continue() : route.abort();
    });
    await page.goto(
      "http://127.0.0.1:" +
        port +
        "/d/slotkeeper-delivery/slotkeeper?from=now-5m&to=now&kiosk&theme=light",
      { timeout: 90000 },
    );
    await page
      .getByText("Recovery and quarantine", { exact: true })
      .first()
      .waitFor({ timeout: 60000 });
    await page.waitForTimeout(5000);
    await page.screenshot({
      path: path.resolve(__dirname, "../.local/illustrations/delivery.png"),
      fullPage: true,
    });
  } finally {
    await browser.close();
  }
})();
