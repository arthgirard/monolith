import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const dir = join(__dirname, "..", "_locales");
const load = (l: string) => JSON.parse(readFileSync(join(dir, l, "messages.json"), "utf8")) as Record<string, { message: string; placeholders?: Record<string, unknown> }>;
const en = load("en");

describe("locales", () => {
  it("has the app's seven languages", () => {
    expect(readdirSync(dir).sort()).toEqual(["de", "en", "es", "fr", "it", "nl", "pt_BR"]);
  });

  for (const locale of ["de", "es", "fr", "it", "nl", "pt_BR"]) {
    it(`${locale} has exactly the English keys and placeholders`, () => {
      const m = load(locale);
      expect(Object.keys(m).sort()).toEqual(Object.keys(en).sort());
      for (const [key, value] of Object.entries(en)) {
        expect(Object.keys(m[key].placeholders ?? {}).sort(), key).toEqual(Object.keys(value.placeholders ?? {}).sort());
        for (const name of Object.keys(value.placeholders ?? {})) expect(m[key].message, key).toContain(`$${name.toUpperCase()}$`);
      }
    });
  }

  it("no message uses an em-dash", () => {
    for (const locale of readdirSync(dir)) {
      for (const [key, value] of Object.entries(load(locale))) expect(value.message, `${locale}.${key}`).not.toContain("—");
    }
  });
});
