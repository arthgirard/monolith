import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

// No PowerShell here to run it: these pin what Windows PowerShell 5.1 (the `powershell` the
// README tells people to run) can and can't do.
const script = readFileSync(join(__dirname, "..", "install", "windows.ps1"), "utf8");

describe("install/windows.ps1", () => {
  it("reads Firefox's settings without PowerShell 7's -AsHashtable", () => {
    expect(script).not.toContain("-AsHashtable");
  });

  it("turns the stored JSON into a hashtable it can add to and remove from", () => {
    expect(script).toMatch(/PSObject\.Properties/);
  });
});

describe("install scripts", () => {
  it("install Firefox's add-on from its listing on addons.mozilla.org", () => {
    for (const name of ["linux.sh", "windows.ps1", "macos.mobileconfig"]) {
      const text = readFileSync(join(__dirname, "..", "install", name), "utf8");
      expect(text, name).toContain("https://addons.mozilla.org/firefox/downloads/latest/monolith-browser/latest.xpi");
      expect(text, name).not.toContain("__FIREFOX_XPI_URL__");
    }
  });

  it("install Chrome's extension by its Chrome Web Store id", () => {
    for (const name of ["linux.sh", "windows.ps1", "macos.mobileconfig"]) {
      const text = readFileSync(join(__dirname, "..", "install", name), "utf8");
      expect(text, name).toContain("hakholjedemainjbegadmkgjkobfhncj");
      expect(text, name).not.toContain("__CHROME_ID__");
    }
  });
});
