import { execFileSync } from "node:child_process";
import { chmodSync, existsSync, mkdirSync, mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const script = join(__dirname, "..", "install", "linux.sh");
const chromium = ["opt/chrome", "chromium", "chromium-browser", "brave", "opt/edge"].map((d) => `etc/${d}/policies/managed/monolith.json`);
const firefox = "etc/firefox/policies/policies.json";
const zenFlatpak = "var/lib/flatpak/extension/app.zen_browser.zen.systemconfig/x86_64/stable/policies/policies.json";
const chromiumFlatpak = "var/lib/flatpak/extension/org.chromium.Chromium.Extension.monolith/x86_64/1/policies/managed/monolith.json";

function run(root: string, ...args: string[]) {
  return runWith(root, "chrome,chromium,brave,edge,firefox", ...args);
}

function runWith(root: string, browsers: string, ...args: string[]) {
  const env = { ...process.env, PATH: `${join(root, "fakebin")}:${process.env.PATH}` };
  return execFileSync("bash", [script, "--root", root, "--browsers", browsers, ...args], { encoding: "utf8", env });
}

// A stand-in for the flatpak command: Zen and Chromium installed, with their real metadata's
// extension points, and Zen shipping its own policies.json.
function fakeFlatpak(root: string) {
  const zen = join(root, "flatpak-app/zen");
  mkdirSync(join(zen, "files/bin/distribution"), { recursive: true });
  writeFileSync(join(zen, "files/bin/distribution/policies.json"), JSON.stringify({ policies: { DisableAppUpdate: true } }));
  mkdirSync(join(root, "fakebin"), { recursive: true });
  const bin = join(root, "fakebin/flatpak");
  writeFileSync(
    bin,
    `#!/bin/bash
app="\${@: -1}"
case "$1 $2" in
  "info --show-ref") case "$app" in app.zen_browser.zen) echo "app/$app/x86_64/stable" ;; org.chromium.Chromium) echo "app/$app/x86_64/stable" ;; *) exit 1 ;; esac ;;
  "info --show-location") echo "${zen}" ;;
  "info --show-metadata")
    case "$app" in
      app.zen_browser.zen) printf '[Application]\nname=%s\n\n[Extension app.zen_browser.zen.systemconfig]\ndirectory=etc/zen\nno-autodownload=true\n' "$app" ;;
      org.chromium.Chromium) printf '[Application]\nname=%s\n\n[Extension org.chromium.Chromium.Extension]\nversion=1\ndirectory=chromium/extensions\n' "$app" ;;
      *) printf '[Application]\nname=%s\n' "$app" ;;
    esac ;;
esac
`,
  );
  chmodSync(bin, 0o755);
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
    expect(JSON.parse(readFileSync(join(root, chromium[4]), "utf8")).InPrivateModeAvailability).toBe(1);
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

  it("covers the Firefox-family forks in their own /etc folders, keeping what they ship", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    mkdirSync(join(root, "usr/lib/librewolf/distribution"), { recursive: true });
    writeFileSync(join(root, "usr/lib/librewolf/distribution/policies.json"), JSON.stringify({ policies: { DisableTelemetry: true } }));
    runWith(root, "zen,librewolf,floorp,waterfox");
    for (const name of ["zen", "librewolf", "floorp", "waterfox"]) {
      const policies = JSON.parse(readFileSync(join(root, `etc/${name}/policies/policies.json`), "utf8")).policies;
      expect(policies.ExtensionSettings["monolith-browser@monolith"].installation_mode, name).toBe("force_installed");
    }
    expect(JSON.parse(readFileSync(join(root, "etc/librewolf/policies/policies.json"), "utf8")).policies.DisableTelemetry).toBe(true);
    runWith(root, "zen", "--uninstall");
    for (const name of ["zen", "librewolf", "floorp", "waterfox"]) expect(existsSync(join(root, `etc/${name}/policies/policies.json`)), name).toBe(false);
  });

  it("reaches Flatpak browsers through extensions only root can write", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    fakeFlatpak(root);
    const out = runWith(root, "flatpak:app.zen_browser.zen,flatpak:org.chromium.Chromium,flatpak:net.waterfox.waterfox");
    const zen = JSON.parse(readFileSync(join(root, zenFlatpak), "utf8")).policies;
    expect(zen.DisableAppUpdate).toBe(true);
    expect(zen.ExtensionSettings["monolith-browser@monolith"].private_browsing).toBe(true);
    expect(JSON.parse(readFileSync(join(root, chromiumFlatpak), "utf8")).ExtensionInstallForcelist).toEqual([
      "hakholjedemainjbegadmkgjkobfhncj;https://clients2.google.com/service/update2/crx",
    ]);
    expect(out).toContain("Installed for Zen (Flatpak)");
    runWith(root, "", "--uninstall");
    expect(existsSync(join(root, zenFlatpak))).toBe(false);
    expect(existsSync(join(root, "var/lib/flatpak/extension/org.chromium.Chromium.Extension.monolith"))).toBe(false);
  });

  it("uninstall also cleans the Firefox distribution folders earlier versions wrote", () => {
    const root = mkdtempSync(join(tmpdir(), "mono-"));
    const legacy = join(root, "usr/lib64/firefox/distribution/policies.json");
    mkdirSync(join(root, "usr/lib64/firefox/distribution"), { recursive: true });
    writeFileSync(legacy, "{}");
    writeFileSync(`${legacy}.monolith-created`, "");
    run(root, "--uninstall");
    expect(existsSync(legacy)).toBe(false);
  });
});
