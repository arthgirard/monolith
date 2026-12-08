import { readdirSync, readFileSync, statSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

// Firefox's review flags HTML strings put into pages; pages are built from elements instead.
function files(dir: string): string[] {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name);
    return statSync(path).isDirectory() ? files(path) : path.endsWith(".ts") ? [path] : [];
  });
}

describe("pages", () => {
  it("never assign HTML strings", () => {
    const offenders = files(join(__dirname, "..", "src")).filter((f) =>
      /\.(innerHTML|outerHTML)\s*=|insertAdjacentHTML|document\.write/.test(readFileSync(f, "utf8")),
    );
    expect(offenders).toEqual([]);
  });
});
