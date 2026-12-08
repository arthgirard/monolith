import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const css = readFileSync(join(__dirname, "..", "src", "popup", "popup.css"), "utf8");

describe("popup.css", () => {
  it("site icons go grey only at night", () => {
    expect(css).toMatch(/\.night \.fav \{[^}]*grayscale/);
    expect(css).not.toMatch(/(^|\n)\.fav \{[^}]*grayscale/);
  });

  it("declares each selector once", () => {
    const selectors = [...css.matchAll(/(^|\n)([^@\n{][^{\n]*)\{/g)].map((m) => m[2].trim());
    expect(selectors.filter((s, i) => selectors.indexOf(s) !== i)).toEqual([]);
  });
});
