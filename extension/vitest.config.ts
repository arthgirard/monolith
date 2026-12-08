import { defineConfig } from "vitest/config";

export default defineConfig({
  define: { __WORKER_URL__: JSON.stringify("https://worker.test") },
});
