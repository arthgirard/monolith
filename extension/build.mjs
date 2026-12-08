// Builds dist/chrome and dist/firefox from one source, and zips each for its store.
// Usage: node build.mjs [--worker https://...]
import { build } from "esbuild";
import { execFileSync } from "node:child_process";
import { cpSync, existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);
const workerFlag = args.indexOf("--worker");
const worker = workerFlag >= 0 ? args[workerFlag + 1] : "https://monolith-leaderboard.maude-ferguson.workers.dev";

const entries = {
  background: "src/background.ts",
  "popup/popup": "src/popup/popup.ts",
  "block/block": "src/block/block.ts",
};
const statics = ["src/popup/popup.html", "src/popup/popup.css", "src/block/block.html", "src/block/block.css"];
const folders = ["_locales", "fonts", "icons"];

const out = join(root, "dist");
rmSync(out, { recursive: true, force: true });
const staging = join(out, "staging");

await build({
  entryPoints: Object.fromEntries(Object.entries(entries).filter(([, f]) => existsSync(join(root, f)))),
  outdir: staging,
  bundle: true,
  format: "esm",
  target: "es2022",
  define: { __WORKER_URL__: JSON.stringify(worker) },
  logLevel: "warning",
});
for (const file of statics) {
  if (!existsSync(join(root, file))) continue;
  const dest = join(staging, file.replace(/^src\//, ""));
  mkdirSync(dirname(dest), { recursive: true });
  cpSync(join(root, file), dest);
}
for (const folder of folders) {
  if (existsSync(join(root, folder))) cpSync(join(root, folder), join(staging, folder), { recursive: true });
}

const manifest = JSON.parse(readFileSync(join(root, "manifest.json"), "utf8"));
const targets = {
  chrome: { ...manifest, background: { service_worker: "background.js", type: "module" }, browser_specific_settings: undefined },
  // Firefox has no favicon permission and runs the background as an event page.
  firefox: {
    ...manifest,
    background: { scripts: ["background.js"], type: "module" },
    permissions: manifest.permissions.filter((p) => p !== "favicon"),
    minimum_chrome_version: undefined,
  },
};
for (const [name, m] of Object.entries(targets)) {
  const dir = join(out, name);
  cpSync(staging, dir, { recursive: true });
  writeFileSync(join(dir, "manifest.json"), JSON.stringify(m, null, 2));
  execFileSync("zip", ["-qr", join(out, `${name}.zip`), "."], { cwd: dir });
}
rmSync(staging, { recursive: true, force: true });

// The install-for-good scripts, with the store ids filled in once ids.json has them.
const ids = JSON.parse(readFileSync(join(root, "ids.json"), "utf8"));
mkdirSync(join(out, "install"), { recursive: true });
for (const file of ["linux.sh", "windows.ps1", "macos.mobileconfig", "README.md"]) {
  let text = readFileSync(join(root, "install", file), "utf8");
  if (ids.chromeId) text = text.replaceAll("__CHROME_ID__", ids.chromeId);
  if (ids.firefoxXpiUrl) text = text.replaceAll("__FIREFOX_XPI_URL__", ids.firefoxXpiUrl);
  writeFileSync(join(out, "install", file), text);
}
if (!ids.chromeId || !ids.firefoxXpiUrl) console.log("note: ids.json is empty; dist/install keeps its placeholders");
console.log(`built dist/chrome.zip and dist/firefox.zip for ${worker}`);
