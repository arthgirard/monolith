import { describe, expect, it } from "vitest";
import { letterTile, markSvg, phoneIcon, sceneSvg } from "../src/ui/scene";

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
  it("the light fades out in soft steps, and the rim is even", () => {
    const svg = sceneSvg({ sky: "night", lit: true, viewBox: "0 0 100 150" });
    const steps = [...svg.matchAll(/stroke-opacity="([\d.]+)" stroke-width="([\d.]+)"/g)].map((m) => [Number(m[1]), Number(m[2])]);
    expect(steps.length).toBeGreaterThanOrEqual(8);
    expect(steps.every(([alpha]) => alpha! <= 0.04)).toBe(true);
    expect(steps.every(([, width], i) => i === 0 || width! < steps[i - 1]![1]!)).toBe(true);
    expect(svg).toContain('<rect x="32" y="18" width="36" height="94"');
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

describe("markSvg", () => {
  it("is Cut in one colour, as tall as asked", () => {
    const svg = markSvg("#ECECF5", 10);
    expect(svg).toContain('d="M0 0H34V46H26V16H21V46H13V16H8V46H0Z"');
    expect(svg).toContain('height="10"');
    expect(svg).toContain('fill="#ECECF5"');
    expect(svg).toContain('viewBox="0 0 34 46"');
  });
});
