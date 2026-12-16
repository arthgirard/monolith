import { describe, expect, it } from "vitest";
import { letterTile, phoneIcon, sceneSvg } from "../src/ui/scene";

describe("sceneSvg", () => {
  it("lit at night: pearl grooves and the white core", () => {
    const svg = sceneSvg({ sky: "night", lit: true, viewBox: "0 0 100 150" });
    expect(svg).toContain("M10 170 V10 H50 V170 H20 V20 H40 V160 H30 V37");
    expect(svg).toContain("#D8D7EE");
    expect(svg).toContain("#0A0E1A");
  });
  it("unlit by day: graphite slab, no light", () => {
    const svg = sceneSvg({ sky: "day", lit: false, viewBox: "0 0 100 150" });
    expect(svg).toContain("#26282F");
    expect(svg).toContain("#F7F7FA");
    expect(svg).not.toContain("#D8D7EE");
  });
  it("two scenes on one page don't share ids", () => {
    const a = sceneSvg({ sky: "night", lit: true, viewBox: "0 0 1 1" });
    const b = sceneSvg({ sky: "night", lit: true, viewBox: "0 0 1 1" });
    const id = (s: string) => s.match(/clipPath id="([^"]+)"/)![1];
    expect(id(a)).not.toBe(id(b));
  });
});

describe("letterTile", () => {
  it("is an svg with the site's first letter", () => {
    const url = letterTile("reddit.com");
    expect(url.startsWith("data:image/svg+xml,")).toBe(true);
    expect(decodeURIComponent(url.slice("data:image/svg+xml,".length))).toContain(">R<");
  });
});

describe("phoneIcon", () => {
  it("an outlined phone in the given colour and size", () => {
    const svg = phoneIcon("#1B1D23", 12);
    expect(svg).toContain('width="12"');
    expect(svg).toContain('stroke="#1B1D23"');
    expect(svg).toContain('fill="none"');
  });
});
