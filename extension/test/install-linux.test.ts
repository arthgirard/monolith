import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const script = join(__dirname, "..", "install", "linux.sh");
const chromium = ["opt/chrome", "chromium", "brave", "opt/edge"].map((d) => `etc/${d}/policies/managed/monolith.json`);
const firefox = "etc/firefox/policies/policies.json";

function run(root: string, ...args: string[]) {
  return execFileSync("bash", [script, "--root", root, "--browsers", "chrome,chromium,brave,edge,firefox", ...args], { encoding: "utf8" });
}

describe("install/linux.sh", () => {
  it("writes the policy for each Chromium browser, incognito off", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    run(root);
    for (const file of chromium) {
      const policy = JSON.parse(readFileSync(join(root, file), "utf8"));
      expect(policy.ExtensionInstallForcelist).toEqual(["hakholjedemainjbegadmkgjkobfhncj;https://clients2.google.com/service/update2/crx"]);
    }
    expect(JSON.parse(readFileSync(join(root, chromium[0]), "utf8")).IncognitoModeAvailability).toBe(1);
    expect(JSON.parse(readFileSync(join(root, chromium[3]), "utf8")).InPrivateModeAvailability).toBe(1);
  });

  it("merges into Firefox's policies and keeps what was there", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    mkdirSync(join(root, "etc/firefox/policies"), { recursive: true });
    writeFileSync(join(root, firefox), JSON.stringify({ policies: { DisableTelemetry: true } }));
    run(root);
    const policies = JSON.parse(readFileSync(join(root, firefox), "utf8")).policies;
    expect(policies.DisableTelemetry).toBe(true);
    expect(policies.ExtensionSettings["monolith-browser@monolith"]).toEqual({
      installation_mode: "force_installed",
      install_url: "https://addons.mozilla.org/firefox/downloads/latest/monolith-browser/latest.xpi",
      private_browsing: true,
    });
  });

  it("is idempotent", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    run(root);
    const once = readFileSync(join(root, firefox), "utf8");
    run(root);
    expect(readFileSync(join(root, firefox), "utf8")).toBe(once);
  });

  it("uninstall puts everything back", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    mkdirSync(join(root, "etc/firefox/policies"), { recursive: true });
    const before = JSON.stringify({ policies: { DisableTelemetry: true } });
    writeFileSync(join(root, firefox), before);
    run(root);
    run(root, "--uninstall");
    expect(readFileSync(join(root, firefox), "utf8")).toBe(before);
    for (const file of chromium) expect(existsSync(join(root, file))).toBe(false);
  });

  it("uninstall removes a Firefox file it created", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    run(root);
    run(root, "--uninstall");
    expect(existsSync(join(root, firefox))).toBe(false);
  });
});
