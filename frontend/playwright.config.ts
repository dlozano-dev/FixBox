import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { defineConfig, devices } from "@playwright/test";

// E2E happy path (FIX-080, D-60). Runs against the local stack: `docker compose up -d` (MySQL + Mailpit)
// plus the backend and Vite, which are started here unless they are already running.
const backendDir = fileURLToPath(new URL("../backend", import.meta.url));
const gradlew = process.platform === "win32" ? join(backendDir, "gradlew.bat") : "./gradlew";

export default defineConfig({
  testDir: "./e2e",
  timeout: 120_000,
  expect: { timeout: 10_000 },
  workers: 1,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    ...devices["Pixel 7"],
    // The installed Chrome: no browser download needed (D-60).
    channel: "chrome",
    baseURL: "http://localhost:5173",
    trace: "retain-on-failure",
  },
  webServer: [
    {
      command: `${gradlew} bootRun`,
      cwd: backendDir,
      url: "http://localhost:8080/actuator/health",
      reuseExistingServer: true,
      timeout: 240_000,
    },
    {
      command: "npm run dev",
      url: "http://localhost:5173",
      reuseExistingServer: true,
      timeout: 60_000,
    },
  ],
});
