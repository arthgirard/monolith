import { SELF } from "cloudflare:test";
import { describe, expect, it } from "vitest";

const get = (ua: string) => SELF.fetch("https://leaderboard.test/get", { headers: { "user-agent": ua }, redirect: "manual" });

describe("GET /get", () => {
  it("sends Firefox to Firefox Add-ons", async () => {
    const res = await get("Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0");
    expect(res.status).toBe(302);
    expect(res.headers.get("location")).toBe("https://addons.example/monolith");
  });

  it("sends Chrome and Chromium browsers to the Chrome Web Store", async () => {
    const edge = "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36 Edg/131.0";
    const res = await get(edge);
    expect(res.status).toBe(302);
    expect(res.headers.get("location")).toBe("https://chrome.example/monolith");
  });

  it("anything else gets a page with both links", async () => {
    const res = await get("curl/8.0");
    expect(res.status).toBe(200);
    const html = await res.text();
    expect(html).toContain("https://addons.example/monolith");
    expect(html).toContain("https://chrome.example/monolith");
  });
});
