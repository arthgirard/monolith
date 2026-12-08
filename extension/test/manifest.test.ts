import { readFileSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const gecko = JSON.parse(readFileSync(join(__dirname, "..", "manifest.json"), "utf8")).browser_specific_settings.gecko;

describe("Firefox data collection", () => {
  it("declares the site list as required and technical data as opt-in", () => {
    expect(gecko.data_collection_permissions).toEqual({ required: ["browsingActivity"], optional: ["technicalAndInteraction"] });
  });

  it("asks for a Firefox that shows and enforces that choice", () => {
    expect(Number.parseFloat(gecko.strict_min_version)).toBeGreaterThanOrEqual(140);
  });
});
