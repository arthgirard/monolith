import { env } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { call } from "./helpers";

// REVIEW_CODE is "REVW2345" in vitest.config: store reviewers have no phone to make a code.
const link = (code = "REVW2345") => call("POST", "/link", { code, browser: "Chrome", os: "Windows", forced: false });
const state = (token: string) => call("GET", "/computer/state", undefined, token);

describe("the reviewer code", () => {
  it("links to a demo account that is locked in with a few sites", async () => {
    const res = await link();
    expect(res.status).toBe(201);
    const s = await state(res.body.token);
    expect(s.body.active).toBe(true);
    expect(s.body.bypassEndsAt).toBeNull();
    expect(s.body.sessionStartedAt).toBeLessThan(Date.now() - 60 * 60_000);
    expect(s.body.sites.map((x: { domain: string }) => x.domain)).toEqual(
      expect.arrayContaining(["instagram.com", "youtube.com", "tiktok.com"]),
    );
  });

  it("works more than once, past the computer limit, typed lowercase with a space", async () => {
    for (let i = 0; i < 7; i++) expect((await link(i % 2 ? "revw 2345" : "REVW2345")).status).toBe(201);
  });

  it("keeps the demo phone fresh, so the popup never says the phone went quiet", async () => {
    const { token } = (await link()).body;
    await env.monolith_leaderboard.prepare("UPDATE desktop SET synced_at = 0").run();
    expect((await state(token)).body.phoneSyncedAt).toBeGreaterThan(Date.now() - 60_000);
  });

  it("clears demo computers that have been silent for a week", async () => {
    const old = (await link()).body.token;
    expect((await state(old)).status).toBe(200);
    await env.monolith_leaderboard.prepare("UPDATE computers SET last_seen_at = ?1").bind(Date.now() - 8 * 24 * 60 * 60_000).run();
    await link();
    expect((await state(old)).status).toBe(401);
  });

  it("is not a way into the demo account from a phone", async () => {
    await link();
    const row = await env.monolith_leaderboard.prepare("SELECT COUNT(*) AS n FROM link_codes").first<{ n: number }>();
    expect(row!.n).toBe(0);
    expect((await link("REVW2346")).status).toBe(404);
  });
});
