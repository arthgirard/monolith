import { describe, expect, it } from "vitest";
import { normaliseDomain } from "../src/sites";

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

