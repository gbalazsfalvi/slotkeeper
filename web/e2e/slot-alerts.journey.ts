import { test, expect } from "@playwright/test";
import type { Page } from "@playwright/test";
import { readFile } from "node:fs/promises";

async function openCalendar(page: Page, actor: string) {
  await page.goto("/");
  await page.getByLabel("Username", { exact: true }).fill(actor);
  await page
    .getByLabel("Password", { exact: true })
    .fill("Slotkeeper-Local-Only!");
  await page.getByRole("button", { name: "Sign in", exact: true }).click();
  await expect(page.getByRole("button", { name: "Slot alerts" })).toBeVisible();
  const response = page.waitForResponse(
    (r) => r.url().includes("/availability?") && r.ok(),
  );
  await page.getByRole("button", { name: "Next day" }).click();
  await response;
}

test("another member releases a hold and the watcher checks the time", async ({
  page,
  browser,
  request,
  baseURL,
}, info) => {
  const config = await readFile("../.local/runtime/compose.env", "utf8");
  const marker = /^SLOTKEEPER_APP_INSTANCE_ID=([\da-f-]{36})\r?$/im.exec(
    config,
  )?.[1];
  expect(marker).toBeTruthy();
  const instance = await request.get("/api/instance", { maxRedirects: 0 });
  expect(await instance.json()).toMatchObject({
    instanceId: marker,
    project: "Slotkeeper",
    mode: "LOCAL",
  });
  const owner = await browser.newPage({ baseURL });
  try {
    await openCalendar(owner, "alex");
    const free = owner.getByRole("button", { name: /to .*Available$/ }).first();
    const label = await free.getAttribute("aria-label");
    expect(label).toBeTruthy();
    await free.click();
    await owner.getByRole("button", { name: "Hold this time" }).click();
    await expect(
      owner.getByRole("button", { name: "Release this hold" }),
    ).toBeVisible();

    await openCalendar(page, "morgan");
    const when = label!.split(",")[0];
    const watch = page.getByRole("button", {
      name: when + ", On hold, Notify me",
    });
    await watch.click();
    await expect(
      page.getByRole("button", { name: when + ", On hold, Watching" }),
    ).toBeVisible();
    await page.screenshot({
      path: info.outputPath("watching.png"),
      fullPage: true,
    });
    await page.getByRole("button", { name: "Slot alerts" }).click();
    await expect(page.getByText("Watching", { exact: true })).toBeVisible();
    await owner.getByRole("button", { name: "Release this hold" }).click();
    await owner
      .getByRole("dialog")
      .getByRole("button", { name: "Release hold" })
      .click();
    await expect(page.getByText("Open now", { exact: true })).toBeVisible({
      timeout: 30000,
    });
    await page.screenshot({
      path: info.outputPath("open.png"),
      fullPage: true,
    });
    const navigation = page.getByRole("navigation", {
      name: "Workspace navigation",
    });
    expect(
      await navigation.evaluate((node) => node.scrollWidth <= node.clientWidth),
    ).toBe(true);
    await expect(
      navigation.getByRole("button", { name: "Activity" }),
    ).toBeInViewport();
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= window.innerWidth,
      ),
    ).toBe(true);
    await page.getByRole("button", { name: "Check time" }).click();
    const available = page.getByRole("button", { name: label!, exact: true });
    await expect(available).toBeFocused();
    await expect(
      page.getByRole("button", { name: "Hold this time" }),
    ).toHaveCount(0);
    await available.click();
    await expect(
      page.getByRole("button", { name: "Hold this time" }),
    ).toBeEnabled();
    await page.getByRole("button", { name: /Slot alerts/ }).click();
    await page.getByRole("button", { name: "Dismiss", exact: true }).click();
    await expect(page.getByText("No alerts yet")).toBeVisible();
  } finally {
    await owner.close();
  }
});
