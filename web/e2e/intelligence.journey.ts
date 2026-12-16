import { test, expect } from "@playwright/test";
import { readFile, mkdir } from "node:fs/promises";
for (const width of [1440, 390]) {
  test(
    "investigations and event filters at " + width,
    async ({ page, request, baseURL }) => {
      const config = await readFile("../.local/runtime/compose.env", "utf8");
      const id = /^SLOTKEEPER_APP_INSTANCE_ID=([\da-f-]{36})\r?$/im.exec(
        config,
      )?.[1];
      expect(id).toBeTruthy();
      const expected = new Set([id]);
      if (baseURL && new URL(baseURL).port === "4208") {
        const second = /^SLOTKEEPER_APP2_INSTANCE_ID=([\da-f-]{36})\r?$/im.exec(
          config,
        )?.[1];
        expect(second).toBeTruthy();
        expect(second).not.toBe(id);
        expected.add(second);
      }
      // Check both local receivers before sending the synthetic login.
      const seen = new Set<string>();
      for (
        let attempt = 0;
        attempt < 8 && seen.size < expected.size;
        attempt++
      ) {
        const marker = await (
          await request.get("/api/instance", { maxRedirects: 0 })
        ).json();
        expect(marker).toMatchObject({ project: "Slotkeeper", mode: "LOCAL" });
        expect(expected.has(marker.instanceId)).toBe(true);
        seen.add(marker.instanceId);
      }
      expect(seen).toEqual(expected);
      await page.setViewportSize({ width, height: width === 390 ? 844 : 980 });
      await page.goto("/");
      await page.getByLabel("Username", { exact: true }).fill("morgan");
      await page
        .getByLabel("Password", { exact: true })
        .fill("Slotkeeper-Local-Only!");
      await page.getByRole("button", { name: "Sign in", exact: true }).click();
      await page.getByRole("button", { name: "Activity", exact: true }).click();
      const button = (name: string) =>
        page.getByRole("button", { name, exact: true });
      await button("Intelligence").click();
      const shot = async (name: string) => {
        await page.evaluate(() => document.fonts.ready);
        expect(
          await page.evaluate(() => document.documentElement.scrollWidth),
        ).toBeLessThanOrEqual(width);
        await mkdir("../.local/illustrations", { recursive: true });
        await page.screenshot({
          path: "../.local/illustrations/" + name + "-" + width + ".png",
          fullPage: true,
          animations: "disabled",
        });
      };
      await expect(page.getByText("Hourly activity")).toBeVisible();
      await shot("overview");
      await button("Model comparison").click();
      await expect(page.getByText("Review budget")).toBeVisible();
      await page.getByLabel("Review budget").selectOption("5");
      await expect(
        page.getByRole("heading", { name: "Four rankings, one shortlist" }),
      ).toBeVisible();
      await page
        .getByRole("button", { name: /^Inspect member/ })
        .first()
        .click();
      await expect(page.getByText("Hybrid breakdown")).toBeVisible();
      await expect(
        page.getByText("Hour leading to this assessment"),
      ).toBeVisible();
      await expect(page.locator(".intel-event").first()).toBeVisible();
      expect(
        await page
          .locator(".compare-scroll")
          .evaluate((el) => el.scrollWidth - el.clientWidth),
      ).toBeLessThanOrEqual(1);
      await page.locator(".compare").screenshot({
        path: "../.local/illustrations/ranks-" + width + ".png",
        animations: "disabled",
      });
      await shot("comparison");
      await page.getByLabel("Review budget").selectOption("10");
      await expect(page.getByText("Hybrid breakdown")).toHaveCount(0);
      await button("Investigations").click();
      await expect(
        page.getByText("Isolation Forest", { exact: true }),
      ).toBeVisible();
      await expect(
        page.getByText("if-v2-seed-721", { exact: false }),
      ).toBeVisible();
      await shot("review");
      await button("Model observations").click();
      await expect(
        page.getByText("Observed", { exact: true }).first(),
      ).toBeVisible();
      await button("Event explorer").click();
      const kafka = page.getByRole("link", { name: "Watch Kafka live" });
      if (baseURL && new URL(baseURL).port === "4208") {
        await expect(kafka).toBeVisible();
        await expect(kafka).toHaveAttribute("target", "_blank");
        await expect(kafka).toHaveAttribute(
          "href",
          "http://localhost:8087/ui/clusters/slotkeeper/all-topics/slotkeeper.booking-analytics.v1/messages?limit=100&mode=TAILING",
        );
        if (width === 1440) {
          const [live] = await Promise.all([
            page.waitForEvent("popup"),
            kafka.click(),
          ]);
          try {
            await expect(
              live.getByText("Live", { exact: true }).first(),
            ).toBeVisible({ timeout: 30000 });
            await expect(
              live.getByRole("button", { name: "Produce Message" }).first(),
            ).toBeDisabled();
            await expect(
              live.getByRole("button", { name: "Stop loading" }),
            ).toBeVisible();
          } finally {
            await live.close();
          }
        }
        await expect(
          page.locator(".intel-event").first().getByText("Event ID"),
        ).toBeVisible();
      } else {
        await expect(kafka).toHaveCount(0);
      }
      await page.getByLabel("Event type").selectOption("EXPIRED");
      await button("Apply filters").click();
      await expect(page.locator(".intel-event").first()).toContainText(
        "Expired",
      );
      await shot("events");
    },
  );
}
