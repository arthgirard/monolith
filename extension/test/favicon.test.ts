import { describe, expect, it } from "vitest";
import { iconFor, type IconEnv } from "../src/favicon";

function env(over: Partial<IconEnv> = {}) {
  const cache: Record<string, string> = {};
  const fetched: string[] = [];
  const e: IconEnv = {
    chromeFavicon: null,
    enforcing: false,
    getCached: async (d) => cache[d] ?? null,
    setCached: async (d, v) => void (cache[d] = v),
    fetchIcon: async (url) => {
      fetched.push(url);
      return url.endsWith("/favicon.ico") ? "data:image/x-icon;base64,AAA" : null;
    },
    ...over,
  };
  return { e, cache, fetched };
}

describe("iconFor", () => {
  it("uses the browser's own icon cache on Chrome", async () => {
    const { e, fetched } = env({ chromeFavicon: (d) => `chrome-extension://id/_favicon/?pageUrl=https%3A%2F%2F${d}&size=32` });
    expect(await iconFor("reddit.com", e)).toBe("chrome-extension://id/_favicon/?pageUrl=https%3A%2F%2Freddit.com&size=32");
    expect(fetched).toEqual([]);
  });

  it("fetches once from the site on Firefox and keeps it", async () => {
    const { e, cache, fetched } = env();
    expect(await iconFor("reddit.com", e)).toBe("data:image/x-icon;base64,AAA");
    expect(cache["reddit.com"]).toBe("data:image/x-icon;base64,AAA");
    await iconFor("reddit.com", e);
    expect(fetched).toEqual(["https://reddit.com/favicon.ico"]);
  });

  it("doesn't fetch while the sites are closed", async () => {
    const { e, fetched } = env({ enforcing: true });
    expect(await iconFor("reddit.com", e)).toBeNull();
    expect(fetched).toEqual([]);
  });

  it("returns the cached icon while the sites are closed", async () => {
    const { e, cache } = env({ enforcing: true });
    cache["reddit.com"] = "data:x";
    expect(await iconFor("reddit.com", e)).toBe("data:x");
  });
});
