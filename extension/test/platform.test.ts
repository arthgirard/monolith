import { describe, expect, it } from "vitest";
import { detectBrowser, detectOs, linkOs } from "../src/platform";

const chromeUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

describe("platform", () => {
  it("names the browser", () => {
    expect(detectBrowser(chromeUa, false)).toBe("Chrome");
    expect(detectBrowser(chromeUa, true)).toBe("Brave");
    expect(detectBrowser(`${chromeUa} Edg/131.0`, false)).toBe("Edge");
    expect(detectBrowser(`${chromeUa} OPR/115.0`, false)).toBe("Opera");
    expect(detectBrowser(`${chromeUa} Vivaldi/7.0`, false)).toBe("Vivaldi");
    expect(detectBrowser("Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0", false)).toBe("Firefox");
  });
  it("names the system", () => {
    expect(detectOs("linux")).toBe("Linux");
    expect(detectOs("win")).toBe("Windows");
    expect(detectOs("mac")).toBe("macOS");
    expect(detectOs("cros")).toBe("ChromeOS");
    expect(detectOs("openbsd")).toBe("Linux");
  });
});

describe("linkOs", () => {
  it("names the system only when technical data may be shared", () => {
    expect(linkOs("win", true)).toBe("Windows");
    expect(linkOs("win", false)).toBe("");
  });
});
