import { describe, expect, it } from "vitest";
import { buildRules, tabsToRedirect } from "../src/rules";

describe("buildRules", () => {
  it("one redirect rule per domain, page and frames, subdomains included", () => {
    const rules = buildRules(["instagram.com", "news.ycombinator.com"]);
    expect(rules.map((r) => r.id)).toEqual([1, 2]);
    expect(rules[0].condition.requestDomains).toEqual(["instagram.com"]);
    expect(rules[0].condition.resourceTypes).toEqual(["main_frame", "sub_frame"]);
    expect(rules[0].action).toEqual({ type: "redirect", redirect: { extensionPath: "/block/block.html?site=instagram.com" } });
  });
  it("no domains, no rules", () => expect(buildRules([])).toEqual([]));
});

describe("tabsToRedirect", () => {
  it("finds open tabs on a blocked site or its subdomains", () => {
    expect(
      tabsToRedirect(
        [
          { id: 1, url: "https://m.instagram.com/p/x" },
          { id: 2, url: "https://notinstagram.com" },
          { id: 3, url: "https://instagram.com/" },
          { id: 4 },
          { url: "https://instagram.com/" },
          { id: 5, url: "chrome://newtab" },
        ],
        ["instagram.com"],
      ),
    ).toEqual([
      { id: 1, domain: "instagram.com" },
      { id: 3, domain: "instagram.com" },
    ]);
  });
});
