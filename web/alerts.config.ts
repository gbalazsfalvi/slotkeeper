import { defineConfig } from "@playwright/test";
import base from "./playwright.config";

// The legacy rehearsal is broker-free. Run this journey against an owned Compose launch.
export default defineConfig(base, {
  testMatch: "**/slot-alerts.journey.ts",
  timeout: 90000,
  outputDir: "../.local/browser/alerts-results",
  reporter: [["list"]],
});
