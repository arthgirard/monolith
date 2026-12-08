import { describe, expect, it } from "vitest";
import { APP_SITES, normaliseDomain, sitesForApps } from "../src/sites";

describe("normaliseDomain", () => {
  it("keeps only the host, lowercased, without www", () => {
    expect(normaliseDomain("HTTPS://News.YCombinator.com/item?id=1")).toBe("news.ycombinator.com");
    expect(normaliseDomain("www.reddit.com/r/x")).toBe("reddit.com");
    expect(normaliseDomain("  instagram.com  ")).toBe("instagram.com");
  });

  it("punycodes international names", () => {
    expect(normaliseDomain("bücher.de")).toBe("xn--bcher-kva.de");
  });

  it("refuses what isn't a site", () => {
    expect(normaliseDomain("localhost")).toBeNull();
    expect(normaliseDomain("")).toBeNull();
    expect(normaliseDomain("a".repeat(254) + ".com")).toBeNull();
    expect(normaliseDomain("not a host")).toBeNull();
  });
});

describe("sitesForApps", () => {
  it("maps known apps once, in order, and skips the rest", () => {
    expect(sitesForApps(["com.instagram.android", "com.unknown.app", "com.instagram.android"])).toEqual([
      { name: "Instagram", domain: "instagram.com" },
    ]);
  });

  it("uses the web app's own domain where there is one", () => {
    expect(sitesForApps(["com.whatsapp"])).toEqual([{ name: "WhatsApp", domain: "web.whatsapp.com" }]);
  });

  it("every mapped domain is already normalised", () => {
    for (const { domains } of Object.values(APP_SITES)) {
      for (const d of domains) expect(normaliseDomain(d)).toBe(d);
    }
  });
});
