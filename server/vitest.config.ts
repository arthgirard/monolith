import path from "node:path";
import { defineWorkersConfig, readD1Migrations } from "@cloudflare/vitest-pool-workers/config";

export default defineWorkersConfig(async () => {
  const migrations = await readD1Migrations(path.join(__dirname, "migrations"));
  return {
    test: {
      setupFiles: ["./test/apply-migrations.ts"],
      poolOptions: {
        workers: {
          singleWorker: true,
          wrangler: { configPath: "./wrangler.jsonc" },
          miniflare: {
            bindings: {
              TEST_MIGRATIONS: migrations,
              CHROME_STORE_URL: "https://chrome.example/monolith",
              FIREFOX_STORE_URL: "https://addons.example/monolith",
              REVIEW_CODE: "REVW2345",
              ADMIN_SECRET: "admin-test-secret",
            },
          },
        },
      },
    },
  };
});
