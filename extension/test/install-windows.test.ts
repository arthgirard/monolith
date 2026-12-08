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
