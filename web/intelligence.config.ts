import { defineConfig } from "@playwright/test";
import base from "./playwright.config";
export default defineConfig(base, {
  testMatch: "**/intelligence.journey.ts",
  timeout: 90000,
  outputDir: "../.local/browser/intelligence-results",
  reporter: [["list"]],
});
