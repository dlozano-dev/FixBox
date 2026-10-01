import { fileURLToPath, URL } from "node:url";
import tailwindcss from "@tailwindcss/vite";
import react from "@vitejs/plugin-react";
import type { ProxyOptions } from "vite";
import { defineConfig } from "vitest/config";

// Same-origin in local dev: the session and XSRF cookies just work. The browser's Origin is dropped
// so the backend's CORS list doesn't matter here, e.g. a phone on http://<LAN-IP>:5173 (D-57).
const backend: ProxyOptions = {
  target: "http://localhost:8080",
  configure: (proxy) => proxy.on("proxyReq", (proxyReq) => proxyReq.removeHeader("origin")),
};

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) },
  },
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      "/api": backend,
      "/actuator": backend,
    },
  },
  test: {
    environment: "jsdom",
    globals: true,
    setupFiles: ["./src/test/setup.ts"],
    // Playwright specs live in e2e/ and run with `npm run e2e`.
    include: ["src/**/*.test.{ts,tsx}"],
    // The app's default API client needs an absolute base URL outside the browser (see test/mockApi.ts).
    env: { VITE_API_URL: "http://api.test" },
    css: false,
  },
});
